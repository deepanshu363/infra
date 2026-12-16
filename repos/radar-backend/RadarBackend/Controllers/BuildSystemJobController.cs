using System.ComponentModel.DataAnnotations;
using System.Net;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using RadarBackend.Attributes;
using RadarBackend.Exceptions.impl;
using RadarBackend.Filters;
using RadarBackend.Libraries;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local;
using RadarBackend.Models.Local.Build;
using RadarBackend.Models.Local.Jenkins;
using RadarBackend.Models.Local.Job;
using RadarBackend.Models.Local.Security;
using RadarBackend.Models.Output;
using RadarBackend.Models.Output.Job;
using RadarBackend.Security;
using RadarBackend.Services;
using Swashbuckle.AspNetCore.Annotations;

namespace RadarBackend.Controllers
{
    /// <summary>
    /// Build system job controller.
    /// </summary>
    [ApiController]
    [Route("api/[controller]")]
    [Produces("application/json")]
    public class BuildSystemJobController(
        IBackendHelper backendHelper,
        IBuildSystemJobService buildSystemJobService,
        IClaimHandler claimHandler,
        IComponentService componentService,
        IGithubInstanceService githubInstanceService,
        IJenkinsService jenkinsService,
        IJobTriggerConfigService jobTriggerConfigService,
        IMembershipService membershipService,
        IProductService productService,
        TimeProvider timeProvider
    ) : BaseController
    {
        /// <summary>
        /// Get the list of jobs for a component by name.
        /// </summary>
        /// <returns>The list of jobs.</returns>
        [Authorize]
        [HttpGet("GetBuildSystemJobs")]
        [ProducesResponseType(typeof(IEnumerable<JobDto>), 200)]
        [SwaggerResponse(404, "Component not found.", typeof(ErrorResponse))]
        public IEnumerable<JobDto> GetBuildSystemJobs([Required] string product, [Required] string component)
        {
            var config = componentService.GetComponentConfig(product, component);
            if (config == null)
            {
                throw new NotFoundException("component", component);
            }
            return GetBuildSystemJobsByConfigId(config.Id);
        }

        /// <summary>
        /// Get the list of jobs for a component by id.
        /// </summary>
        /// <returns>The list of jobs.</returns>
        [Authorize]
        [HttpGet("GetBuildSystemJobsByConfigId")]
        [ProducesResponseType(typeof(IEnumerable<JobDto>), 200)]
        public IEnumerable<JobDto> GetBuildSystemJobsByConfigId([Required] int configId)
        {
            return buildSystemJobService.GetJobsForConfig(configId);
        }

        /// <summary>
        /// Get the list of jobs for a product by id.
        /// </summary>
        /// <returns>The list of jobs.</returns>
        [Authorize]
        [HttpGet("GetBuildSystemJobsByProductId")]
        [ProducesResponseType(typeof(IEnumerable<JobDto>), 200)]
        public IEnumerable<JobDto> GetBuildSystemJobsByProductId([Required] int productId)
        {
            return buildSystemJobService.GetJobsForProduct(productId);
        }

        /// <summary>
        /// Create a job.
        /// </summary>
        /// <param name="model">The job model.</param>
        [Authorize]
        [HttpPost("Create")]
        [ValidateModelFilter]
        [ProductAction(AuthorizationArgumentsType.ComponentConfigIdInModel, "ComponentConfigId")]
        [ProducesResponseType(typeof(JenkinsUrlDto), 200)]
        [SwaggerResponse(400, "Invalid server status.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Job already exists.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Bad repository.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Validation failed.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Github instance not found.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Component not found.", typeof(ErrorResponse))]
        public JenkinsUrlDto Create([Required] CreateJobModel model)
        {
            var githubInstance = githubInstanceService.Get(model.GithubInstanceId);
            if (githubInstance == null)
            {
                throw new NotFoundException("GitHub instance", model.GithubInstanceId);
            }

            //check component config exists
            var configExists = componentService.getComponentConfigById(model.ComponentConfigId);
            if (configExists == null)
            {
                throw new NotFoundException("component config", model.ComponentConfigId);
            }
            var status = productService.GetServerStatus(configExists.ProductId);
            if (status != "ready")
            {
                throw new InvalidServerStatusException(status);
            }

            //Check job name does not exist
            var job = buildSystemJobService.TryGetJob(model.ComponentConfigId, model.Name);
            if (job != null)
            {
                throw new AlreadyExistsException("job", model.Name);
            }
            //Validate
            buildSystemJobService.Validate(model);

            // Only for GitHub sourced jobs
            if (model.ScmProvider.ToLower().Equals("github"))
            {
                // The owner must have a repository with the given name
                var error = backendHelper.SearchForRepoForOwner(model.RepoOwner, model.RepoName, githubInstance);
                if (!string.IsNullOrEmpty(error))
                {
                    throw new BadRequestException(error);
                }
            }

            var product = productService.GetProductById(configExists.ProductId);

            //Create
            var newJob = new BuildSystemJob
            {
                Name = model.Name,
                ScmIncludes = model.ScmIncludes,
                ScmExcludes = model.ScmExcludes,
                ScmDiscovery = model.ScmDiscovery,
                ScmProvider = model.ScmProvider,
                ScmScriptPath = model.ScmScriptPath,
                Type = model.Type,
                ComponentConfigId = model.ComponentConfigId,
                CreatedBy = claimHandler.GetLoggedInUserId(),
                CreatedOn = timeProvider.GetUtcNow().UtcDateTime,
                Active = 1,
                BuildForkPrhead = model.BuildForkPRHead,
                BuildForkPrmerge = model.BuildForkPRMerge,
                BuildForkTrust = model.BuildForkTrust,
                BuildOriginPrhead = model.BuildOriginPRHead,
                BuildOriginPrmerge = model.BuildOriginPRMerge,
                RepoName = model.RepoName,
                RepoOwner = model.RepoOwner,
                BranchBuildStrategy = model.BranchBuildStrategy,
                NoScmTriggerBranch = model.NoScmTriggerBranch,
                GithubInstanceId = githubInstance.Id,
            };

            var path = new JenkinsPath
            {
                Type = newJob.Type,
                ScmProvider = newJob.ScmProvider,
                ScmScriptPath = newJob.ScmScriptPath,
                ScmIncludes = newJob.ScmIncludes,
                ScmExcludes = newJob.ScmExcludes,
                ScmDiscovery = newJob.ScmDiscovery,
                BuildForkTrust = newJob.BuildForkTrust,
                ProductName = product.ProductShortName.Replace(" ", "_"),
                ComponentName = configExists.ShortName.Replace(" ", "_"),
                JobName = newJob.Name,
                PreviousJobName = "",
                MovePrevious = false,
                BuildOriginPRHead = newJob.BuildOriginPrhead,
                BuildOriginPRMerge = newJob.BuildOriginPrmerge,
                BuildForkPRHead = newJob.BuildForkPrhead,
                BuildForkPRMerge = newJob.BuildForkPrmerge,
                RepoName = newJob.RepoName,
                RepoOwner = newJob.RepoOwner,
                Active = true,
                IsCreate = true,
                BranchBuildStrategy = newJob.BranchBuildStrategy,
                NoScmTriggerBranch = newJob.NoScmTriggerBranch,
            };
            // If Job is Git Pipeline:
            if (path.ScmProvider.ToLower().Equals("git") && path.Type.ToLower().Equals("pipeline"))
            {
                newJob.RemoteAuthToken = backendHelper.GetRandomString();
                path.RemoteAuthToken = newJob.RemoteAuthToken;
            }

            // create the folders if they don't exist, fail silently if the folders exists
            jenkinsService.CreateRootFolder(product.ProductShortName);
            jenkinsService.CreateFolder(product.ProductShortName, path.ProductName, path.ComponentName);

            //Call Build System
            var buildSystemUrl = jenkinsService.CreatePath(product.ProductShortName, path, githubInstance);

            // Update database
            var id = buildSystemJobService.CreateJob(newJob);

            return new JenkinsUrlDto { JenkinsUrl = buildSystemUrl, Id = id };
        }

        /// <summary>
        /// Update a job.
        /// </summary>
        /// <param name="model">The job model.</param>
        [Authorize]
        [HttpPost("Update")]
        [ValidateModelFilter]
        [ProductAction(AuthorizationArgumentsType.BuildSystemJobIdInModel, "Id")]
        [ProducesResponseType(typeof(JenkinsUrlDto), 200)]
        [SwaggerResponse(400, "Invalid server status.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Job already exists.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Bad repository.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Validation failed.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Job not found.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Github instance not found.", typeof(ErrorResponse))]
        public JenkinsUrlDto Update([Required] UpdateJobModel model)
        {
            try
            {
                //Check job id exists
                var job = buildSystemJobService.GetJob(model.Id);
                var githubInstance = githubInstanceService.Get(model.GithubInstanceId);
                if (githubInstance == null)
                {
                    throw new NotFoundException("github instance", model.GithubInstanceId);
                }
                var jobExists = buildSystemJobService.TryGetJob(job.ComponentConfigId, model.Name);
                if (jobExists != null && jobExists.Id != model.Id)
                {
                    throw new AlreadyExistsException("job", model.Name);
                }
                var status = productService.GetServerStatus(job.ProductId);
                if (status != "ready")
                {
                    throw new InvalidServerStatusException(status);
                }
                //Validate
                buildSystemJobService.Validate(model);

                // Only for GitHub sourced jobs
                if (model.ScmProvider.ToLower().Equals("github"))
                {
                    // The owner must have a repository with the given name
                    string error = backendHelper.SearchForRepoForOwner(model.RepoOwner, model.RepoName, githubInstance);
                    if (!string.IsNullOrEmpty(error))
                    {
                        throw new BadRequestException(error);
                    }
                }

                //Create
                var updatedJob = new BuildSystemJob
                {
                    Id = model.Id,
                    Name = model.Name,
                    ScmIncludes = model.ScmIncludes,
                    ScmExcludes = model.ScmExcludes,
                    ScmDiscovery = model.ScmDiscovery,
                    ScmProvider = model.ScmProvider,
                    ScmScriptPath = model.ScmScriptPath,
                    Type = model.Type,
                    ComponentConfigId = model.ComponentConfigId,
                    UpdatedBy = claimHandler.GetLoggedInUserId(),
                    UpdatedOn = timeProvider.GetUtcNow().UtcDateTime,
                    Active = model.Active ? 1 : 0,
                    BuildForkPrhead = model.BuildForkPRHead,
                    BuildForkPrmerge = model.BuildForkPRMerge,
                    BuildForkTrust = model.BuildForkTrust,
                    BuildOriginPrhead = model.BuildOriginPRHead,
                    BuildOriginPrmerge = model.BuildOriginPRMerge,
                    RepoName = model.RepoName,
                    RepoOwner = model.RepoOwner,
                    BranchBuildStrategy = model.BranchBuildStrategy,
                    NoScmTriggerBranch = model.NoScmTriggerBranch,
                    GithubInstanceId = githubInstance.Id,
                };

                // Check if name has changed
                bool moveRequired = job.Name != updatedJob.Name;

                var path = new JenkinsPath
                {
                    Type = updatedJob.Type,
                    ScmProvider = updatedJob.ScmProvider,
                    ScmScriptPath = updatedJob.ScmScriptPath,
                    ScmIncludes = updatedJob.ScmIncludes,
                    ScmExcludes = updatedJob.ScmExcludes,
                    ScmDiscovery = updatedJob.ScmDiscovery,
                    BuildForkTrust = updatedJob.BuildForkTrust,
                    ProductName = job.ProductShortName,
                    ComponentName = job.ComponentConfigShortName,
                    JobName = updatedJob.Name,
                    PreviousJobName = string.Format(
                        "{0}/{1}/{2}",
                        job.ProductShortName.Replace(" ", "_"),
                        job.ComponentConfigShortName,
                        job.Name
                    ),
                    MovePrevious = moveRequired,
                    BuildOriginPRHead = updatedJob.BuildOriginPrhead,
                    BuildOriginPRMerge = updatedJob.BuildOriginPrmerge,
                    BuildForkPRHead = updatedJob.BuildForkPrhead,
                    BuildForkPRMerge = updatedJob.BuildForkPrmerge,
                    Active = model.Active,
                    IsCreate = true,
                    RepoName = updatedJob.RepoName,
                    RepoOwner = updatedJob.RepoOwner,
                    BranchBuildStrategy = updatedJob.BranchBuildStrategy,
                    NoScmTriggerBranch = updatedJob.NoScmTriggerBranch,
                };
                // If Job is Git Pipeline:
                if (path.ScmProvider.ToLower().Equals("git") && path.Type.ToLower().Equals("pipeline"))
                {
                    //Assign remote auth token value if token doesn't already exist in db
                    if (string.IsNullOrEmpty(job.RemoteAuthToken))
                    {
                        updatedJob.RemoteAuthToken = backendHelper.GetRandomString();
                    }
                    else
                    {
                        updatedJob.RemoteAuthToken = job.RemoteAuthToken;
                    }
                    path.RemoteAuthToken = updatedJob.RemoteAuthToken;
                }

                // PDSBUIL-3749 if the type has changed, we need to delete the job before recreating it
                if (!string.Equals(job.Type, model.Type))
                {
                    var flatJob = buildSystemJobService.GetFlatJob(job.Id);
                    jenkinsService.DeleteJob(flatJob);
                    path.MovePrevious = false;
                }
                else
                {
                    // if moveRequired is true then rename the actual job in Jenkins
                    if (path.MovePrevious)
                    {
                        jenkinsService.RenameFolder(job.ProductShortName, path.PreviousJobName, path.JobName);
                    }
                    // To update job
                    path.MovePrevious = true;
                }

                //Call Build System
                string buildSystemUrl = jenkinsService.CreatePath(job.ProductShortName, path, githubInstance);

                // update the database
                buildSystemJobService.UpdateJob(updatedJob);

                return new JenkinsUrlDto { JenkinsUrl = buildSystemUrl };
            }
            catch (WebException we)
            {
                //In case Jenkins returned BadRequest return the error to the user
                if (we.Status == WebExceptionStatus.ProtocolError && we.Response != null)
                {
                    var response = (HttpWebResponse)we.Response;
                    if (response.StatusCode == HttpStatusCode.BadRequest)
                    {
                        throw new BadRequestException("Jenkins responded with: " + response.Headers["X-Error"]);
                    }
                }
                //Else rethrow
                throw;
            }
        }

        /// <summary>
        /// Delete a job.
        /// </summary>
        /// <param name="model">The job model.</param>
        [Authorize]
        [HttpPost("Delete")]
        [ValidateModelFilter]
        [ProductAction(AuthorizationArgumentsType.BuildSystemJobIdInModel, "Id")]
        [ProducesResponseType(typeof(SuccessResponse), 200)]
        [SwaggerResponse(400, "Invalid server status.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Job not found.", typeof(ErrorResponse))]
        public SuccessResponse Delete([Required] DeleteByIdModel model)
        {
            var job = buildSystemJobService.GetFlatJob(model.Id);
            if (job == null)
            {
                throw new NotFoundException("job", model.Id);
            }

            var status = productService.GetServerStatus(job.Product.ProductId);
            if (status != "ready")
            {
                throw new InvalidServerStatusException(status);
            }

            //Delete in Build system
            jenkinsService.DeleteJob(job);

            string deleteConfigMessage = string.Empty;
            if (jobTriggerConfigService.anyJobTriggerConfigByJobId(model.Id))
            {
                deleteConfigMessage = ". The relavant trigger job configuration has also been deleted.";
                jobTriggerConfigService.deleteJobtriggerConfigByJobId(model.Id);
            }

            //Delete in database
            buildSystemJobService.DeleteJob(model.Id);

            return new SuccessResponse { Message = "Success" + deleteConfigMessage };
        }

        /// <summary>
        /// Triggers a build.
        /// </summary>
        /// <param name="model">The trigger build model.</param>
        /// <returns>The job url.</returns>
        [Authorize]
        [AllowEveryone]
        [HttpPost("Trigger")]
        [ValidateModelFilter]
        [ProducesResponseType(typeof(TriggerBuildDto), 200)]
        [SwaggerResponse(400, "Invalid server status.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Missing branch.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Job not found.", typeof(ErrorResponse))]
        public TriggerBuildDto Trigger([Required] TriggerBuildModel model)
        {
            if (model.Parameters == null)
            {
                model.Parameters = new Dictionary<string, object>();
            }
            string guid = backendHelper.getGuid();
            model.Parameters["orbitGUID"] = guid;
            return TriggerBuild(model);
        }

        /// <summary>
        /// Get the id for a job.
        /// </summary>
        /// <param name="productName">The product short name.</param>
        /// <param name="componentName">The component short name.</param>
        /// <param name="jobName">The job name.</param>
        /// <returns>The job id.</returns>
        [Authorize]
        [HttpGet("GetBuildSystemJobIdByName")]
        [ProducesResponseType(typeof(JobIdDto), 200)]
        [SwaggerResponse(404, "Product not found.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Component not found.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Job not found.", typeof(ErrorResponse))]
        public JobIdDto GetBuildSystemJobIdByName([Required] string productName, [Required] string componentName, [Required] string jobName)
        {
            var productId = productService.GetProductId(productName);
            if (productId == -1)
            {
                throw new NotFoundException("product", productName);
            }
            var componentConfig = componentService.getComponentConfigByProductIdAndName(productId, componentName);
            if (componentConfig == null)
            {
                throw new NotFoundException("component", componentName);
            }
            var buildSystemJob = buildSystemJobService.GetJob(componentConfig.Id, jobName);
            if (buildSystemJob == null)
            {
                throw new NotFoundException("job", jobName);
            }
            return new JobIdDto { BuildSystemJobId = buildSystemJob.Id };
        }

        /// <summary>
        /// Get a job by id.
        /// </summary>
        /// <param name="id">The job id.</param>
        /// <returns>The build system job.</returns>
        [Authorize]
        [HttpGet("GetBuildSystemJobByJobId")]
        [ProducesResponseType(typeof(JobDto), 200)]
        public JobDto GetBuildSystemJobByJobId([Required] int id) => buildSystemJobService.GetJob(id);

        /// <summary>
        /// Trigger a build from a webhook. Accepts a number of parameters.
        /// </summary>
        /// <returns>The job url.</returns>
        [AllowEveryone]
        [HttpPost("WebhookJobTrigger")]
        [ProducesResponseType(typeof(TriggerBuildDto), 200)]
        [SwaggerResponse(400, "Invalid server status.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Missing job id.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Missing branch.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Job not found.", typeof(ErrorResponse))]
        public async Task<TriggerBuildDto> WebhookJobTrigger()
        {
            var model = await backendHelper.GetParameters();
            var guid = backendHelper.getGuid();
            model.Parameters.Add("orbitGUID", guid);
            if (model.Parameters.ContainsKey("jobId"))
            {
                model.Id = int.Parse(model.Parameters["jobId"].ToString());
                //Remove jobId fron parameters dictionary
                model.Parameters.Remove("jobId");
            }
            else
            {
                throw new BadRequestException("The job id was not passed in as a parameter.");
            }
            if (model.Parameters.ContainsKey("branch"))
            {
                model.Branch = model.Parameters["branch"].ToString();
                //Remove branch fron parameters dictionary
                model.Parameters.Remove("branch");
            }
            return TriggerBuild(model);
        }

        /// <summary>
        /// Trigger a build on Jenkins.
        /// </summary>
        /// <param name="model">The trigger build model.</param>
        /// <returns>
        /// The build system job url and the orbit GUID.
        /// </returns>
        private TriggerBuildDto TriggerBuild(TriggerBuildModel model)
        {
            string login;
            try
            {
                var username = claimHandler.GetLoggedInUsername();
                // In case a token is not passed in as it would be the case from Webhooks
                // The username is returned as an empty string
                if (string.IsNullOrEmpty(username))
                {
                    login = "upstream-process";
                }
                else
                {
                    var user = membershipService.GetUser(username);
                    // The user can be null if the BuildSystemLogin field is null
                    // as is the case with the accounts that Jenkins uses to trigger builds
                    if (user != null && user.BuildSystemLogin != null)
                    {
                        login = user.BuildSystemLogin;
                    }
                    else
                    {
                        login = username;
                    }
                }
            }
            catch (Exception)
            {
                login = "upstream-process";
            }
            // Get job
            var job = buildSystemJobService.GetJob(model.Id);
            if (job.Type == "mb pipeline" && string.IsNullOrEmpty(model.Branch))
            {
                throw new BranchMissingException(job.Name);
            }

            var status = productService.GetServerStatus(job.ProductId);
            if (status != "ready")
            {
                throw new InvalidServerStatusException(status);
            }

            string guid = "";
            if (model.Parameters.ContainsKey("orbitGUID"))
            {
                guid = model.Parameters["orbitGUID"].ToString();
            }
            jenkinsService.TriggerBuild(job.ProductShortName, login, job.GetDetails(model.Branch), model.Parameters);
            return new TriggerBuildDto { JobUrl = job.Url, orbitGUID = guid };
        }
    }
}
