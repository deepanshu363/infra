using System.Linq.Expressions;
using Microsoft.EntityFrameworkCore;
using RadarBackend.Data;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Job;

namespace RadarBackend.Repositories.impl
{
    public class BuildSystemJobRepository(BaseContext context) : IBuildSystemJobRepository
    {
        /// <summary>
        /// Get build system jobs by id.
        /// </summary>
        /// <param name="id">The id</param>
        /// <returns>The job</returns>
        public FlatJob? GetJob(int id)
        {
            return GetJobs(j => j.Job.Id == id).SingleOrDefault();
        }

        /// <summary>
        /// Get build system jobs by config id and name.
        /// </summary>
        /// <param name="configId">The config id</param>
        /// <param name="name">The job name</param>
        /// <returns>The job</returns>
        public FlatJob? GetJob(int configId, string name)
        {
            return GetJobs(j => j.Job.ComponentConfigId == configId && j.Job.Name == name).SingleOrDefault();
        }

        /// <summary>
        /// Get build system jobs that belong to a config.
        /// </summary>
        /// <param name="predicate">The expression to filter the jobs by</param>
        /// <returns>A list of build system jobs</returns>
        public IEnumerable<FlatJob> GetJobs(Expression<Func<FlatJob, bool>> predicate)
        {
            return (
                from BuildSystemJob in context.BuildSystemJobs.AsNoTracking()
                join ComponentConfig in context.ComponentConfigs.AsNoTracking()
                    on BuildSystemJob.ComponentConfigId equals ComponentConfig.Id
                join Product in context.Products.AsNoTracking() on ComponentConfig.ProductId equals Product.ProductId
                join GithubInstance in context.GithubInstances.AsNoTracking() on BuildSystemJob.GithubInstanceId equals GithubInstance.Id
                where GithubInstance.Active && Product.Active == 1 && ComponentConfig.Active == true
                select new FlatJob
                {
                    Job = BuildSystemJob,
                    Config = ComponentConfig,
                    Product = Product,
                    Instance = GithubInstance,
                }
            )
                .Where(predicate)
                .ToList();
        }

        /// <summary>
        /// Create a new build system job.
        /// </summary>
        /// <param name="job">The new job to be created</param>
        /// <returns>The id of the created job</returns>
        public int CreateJob(BuildSystemJob job)
        {
            context.BuildSystemJobs.Add(job);
            context.SaveChanges();
            return job.Id;
        }

        /// <summary>
        /// Update a build system job.
        /// </summary>
        /// <param name="job">The new job to be updated</param>
        public void UpdateJob(BuildSystemJob job)
        {
            var updateJob = context.BuildSystemJobs.Single(j => j.Id == job.Id);
            updateJob.Active = job.Active;
            updateJob.Name = job.Name;
            updateJob.ScmDiscovery = job.ScmDiscovery;
            updateJob.ScmIncludes = job.ScmIncludes;
            updateJob.ScmExcludes = job.ScmExcludes;
            updateJob.ScmProvider = job.ScmProvider;
            updateJob.ScmScriptPath = job.ScmScriptPath;
            updateJob.Type = job.Type;
            updateJob.UpdatedBy = job.UpdatedBy;
            updateJob.UpdatedOn = job.UpdatedOn;
            updateJob.BuildForkPrhead = job.BuildForkPrhead;
            updateJob.BuildForkPrmerge = job.BuildForkPrmerge;
            updateJob.BuildOriginPrhead = job.BuildOriginPrhead;
            updateJob.BuildOriginPrmerge = job.BuildOriginPrmerge;
            updateJob.BuildForkTrust = job.BuildForkTrust;
            updateJob.RepoName = job.RepoName;
            updateJob.RepoOwner = job.RepoOwner;
            updateJob.RemoteAuthToken = job.RemoteAuthToken;
            updateJob.BranchBuildStrategy = job.BranchBuildStrategy;
            updateJob.NoScmTriggerBranch = job.NoScmTriggerBranch;
            updateJob.GithubInstanceId = job.GithubInstanceId;
            context.SaveChanges();
        }

        /// <summary>
        /// Delete a build system job.
        /// </summary>
        /// <param name="id">The job id.</param>
        public void DeleteJob(int id)
        {
            var job = context.BuildSystemJobs.Single(j => j.Id == id);
            context.BuildSystemJobs.Remove(job);
            context.SaveChanges();
        }
    }
}
