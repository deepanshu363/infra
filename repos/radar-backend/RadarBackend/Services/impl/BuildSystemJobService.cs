using RadarBackend.Exceptions.impl;
using RadarBackend.Libraries;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Job;
using RadarBackend.Models.Output.Job;
using RadarBackend.Repositories;

namespace RadarBackend.Services.impl
{
    public class BuildSystemJobService(
        IJenkinsService jenkinsService,
        IBackendHelper backendHelper,
        IBuildSystemJobRepository buildSystemJobRepository
    ) : IBuildSystemJobService
    {
        /// <summary>
        /// Get build system job by id
        /// </summary>
        /// <param name="id">The id</param>
        /// <returns>The job</returns>
        public JobDto? TryGetJob(int id)
        {
            var job = buildSystemJobRepository.GetJob(id);
            if (job == null)
            {
                return null;
            }
            var serverUrl = jenkinsService.GetServerUrl(job.Product.ProductShortName);
            return JobDto.Create(job, serverUrl);
        }

        /// <summary>
        /// Get build system job by id
        /// </summary>
        /// <param name="id">The id</param>
        /// <returns>The job</returns>
        public JobDto GetJob(int id)
        {
            var job = buildSystemJobRepository.GetJob(id);
            if (job == null)
            {
                throw new NotFoundException("job", id);
            }
            var serverUrl = jenkinsService.GetServerUrl(job.Product.ProductShortName);
            return JobDto.Create(job, serverUrl);
        }

        /// <summary>
        /// Get build system jobs by config id and name.
        /// </summary>
        /// <param name="configId">The config id</param>
        /// <param name="name">The job name</param>
        /// <returns>The job</returns>
        public JobDto? TryGetJob(int configId, string name)
        {
            var job = buildSystemJobRepository.GetJob(configId, name);
            if (job == null)
            {
                return null;
            }
            var serverUrl = jenkinsService.GetServerUrl(job.Product.ProductShortName);
            return JobDto.Create(job, serverUrl);
        }

        /// <summary>
        /// Get build system jobs by config id and name.
        /// </summary>
        /// <param name="configId">The config id</param>
        /// <param name="name">The job name</param>
        /// <returns>The job</returns>
        public JobDto GetJob(int configId, string name)
        {
            var job = buildSystemJobRepository.GetJob(configId, name);
            if (job == null)
            {
                throw new NotFoundException("job", name);
            }
            var serverUrl = jenkinsService.GetServerUrl(job.Product.ProductShortName);
            return JobDto.Create(job, serverUrl);
        }

        /// <summary>
        /// Get build system job by id
        /// </summary>
        /// <param name="id">The id</param>
        /// <returns>The job</returns>
        public FlatJob GetFlatJob(int id)
        {
            var job = buildSystemJobRepository.GetJob(id);
            if (job == null)
            {
                throw new NotFoundException("job", id);
            }
            return job;
        }

        /// <summary>
        /// Get the build system jobs for a config.
        /// </summary>
        /// <param name="configId">The config id</param>
        /// <returns>A list of Build system jobs</returns>
        public IEnumerable<JobDto> GetJobsForConfig(int configId)
        {
            return GetFlatJobs(configId).Select(job => JobDto.Create(job, jenkinsService.GetServerUrl(job.Product.ProductShortName)));
        }

        /// <summary>
        /// Get the build system jobs for a product.
        /// </summary>
        /// <param name="productId">The product id</param>
        /// <returns>A list of build system jobs</returns>
        public IEnumerable<JobDto> GetJobsForProduct(int productId)
        {
            return buildSystemJobRepository
                .GetJobs(job => job.Job.ComponentConfig.ProductId == productId)
                .Select(job => JobDto.Create(job, jenkinsService.GetServerUrl(job.Product.ProductShortName)));
        }

        /// <summary>
        /// Get the flat build system jobs for a config.
        /// </summary>
        /// <param name="configId">The config id</param>
        /// <returns>A list of Build system jobs</returns>
        public IEnumerable<FlatJob> GetFlatJobs(int configId)
        {
            return buildSystemJobRepository.GetJobs(job => job.Job.ComponentConfigId == configId);
        }

        /// <summary>
        /// Create a new build system job
        /// </summary>
        /// <param name="job">The new job to be created</param>
        /// <returns>The id of the created job</returns>
        public int CreateJob(BuildSystemJob job)
        {
            return buildSystemJobRepository.CreateJob(job);
        }

        /// <summary>
        /// Update a build system job
        /// </summary>
        /// <param name="job">The new job to be updated</param>
        public void UpdateJob(BuildSystemJob job)
        {
            buildSystemJobRepository.UpdateJob(job);
        }

        /// <summary>
        /// Delete build system job
        /// </summary>
        /// <param name="id">The job id</param>
        public void DeleteJob(int id)
        {
            buildSystemJobRepository.DeleteJob(id);
        }

        /// <summary>
        /// Validates job model.
        /// </summary>
        /// <param name="model">The job model to validate.</param>
        public void Validate(CreateJobModel model)
        {
            string error = backendHelper.validateAgainstTaxonomyJobNameRegEx(model.Name);
            if (!string.IsNullOrEmpty(error))
            {
                throw new BadRequestException("Invalid name. " + error);
            }
            if (model.Name.Contains(" "))
            {
                throw new BadRequestException("Invalid name. Please use _ instead of spaces.");
            }
            if (!new List<string> { "pipeline", "mb pipeline" }.Contains(model.Type.ToLower()))
            {
                throw new BadRequestException($"Invalid type '{model.Type}'.");
            }
            if (!new List<string> { "git", "github" }.Contains(model.ScmProvider.ToLower()))
            {
                throw new BadRequestException($"Invalid SCM provider '{model.ScmProvider}'.");
            }
            if (model.ScmProvider.ToLower().Equals("github"))
            {
                // GitHub mandatory field checks
                if (
                    !string.IsNullOrEmpty(model.BuildForkTrust)
                    && !new List<string> { "everyone", "nobody", "permission", "contributors" }.Contains(model.BuildForkTrust.ToLower())
                )
                {
                    throw new BadRequestException($"Invalid build fork trust '{model.BuildForkTrust}'.");
                }
                if (!model.Type.ToLower().Equals("mb pipeline"))
                {
                    throw new BadRequestException("Job type is invalid. GitHub only supports multi branch jobs.");
                }
            }
        }
    }
}
