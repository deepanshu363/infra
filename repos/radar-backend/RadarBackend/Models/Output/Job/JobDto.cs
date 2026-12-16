using System.Web;
using RadarBackend.Models.Local.Job;
using RadarBackend.Models.Output.Github;

namespace RadarBackend.Models.Output.Job
{
    public class JobDto : Dto<int>
    {
        public int Id { get; set; }
        public string Name { get; set; }
        public string Type { get; set; }
        public string ScmProvider { get; set; }
        public string ScmScriptPath { get; set; }
        public string ScmIncludes { get; set; }
        public string ScmExcludes { get; set; }
        public string ScmDiscovery { get; set; }
        public bool Active { get; set; }
        public int ProductId { get; set; }
        public string ProductShortName { get; set; }
        public string ProductLongName { get; set; }
        public int ComponentConfigId { get; set; }
        public string ComponentConfigShortName { get; set; }
        public string ComponentConfigLongName { get; set; }
        public string BuildForkTrust { get; set; }
        public bool BuildOriginPRHead { get; set; }
        public bool BuildOriginPRMerge { get; set; }
        public bool BuildForkPRHead { get; set; }
        public bool BuildForkPRMerge { get; set; }
        public string RepoName { get; set; }
        public string RepoOwner { get; set; }
        public string RemoteAuthToken { get; set; }
        public string NoScmTriggerBranch { get; set; }
        public string BranchBuildStrategy { get; set; }
        public GithubInstanceDto GithubInstance { get; set; }
        public string Url { get; set; }

        public override int Identity() => Id;

        public static JobDto Create(FlatJob job, string serverUrl)
        {
            var jobDto = new JobDto
            {
                Id = job.Job.Id,
                Name = job.Job.Name,
                Type = job.Job.Type,
                ScmProvider = job.Job.ScmProvider,
                ScmScriptPath = job.Job.ScmScriptPath,
                ScmIncludes = job.Job.ScmIncludes,
                ScmExcludes = job.Job.ScmExcludes,
                ScmDiscovery = job.Job.ScmDiscovery,
                Active = job.Job.Active > 0,
                ProductId = job.Product.ProductId,
                ProductShortName = job.Product.ProductShortName,
                ProductLongName = job.Product.ProductLongName,
                ComponentConfigId = job.Config.Id,
                ComponentConfigShortName = job.Config.ShortName,
                ComponentConfigLongName = job.Config.LongName,
                BuildForkTrust = job.Job.BuildForkTrust,
                BuildOriginPRHead = job.Job.BuildOriginPrhead,
                BuildOriginPRMerge = job.Job.BuildOriginPrmerge,
                BuildForkPRHead = job.Job.BuildForkPrhead,
                BuildForkPRMerge = job.Job.BuildForkPrmerge,
                RepoName = job.Job.RepoName,
                RepoOwner = job.Job.RepoOwner,
                RemoteAuthToken = job.Job.RemoteAuthToken,
                NoScmTriggerBranch = job.Job.NoScmTriggerBranch,
                BranchBuildStrategy = job.Job.BranchBuildStrategy,
                GithubInstance = GithubInstanceDto.Create(job.Instance),
            };
            jobDto.Url = serverUrl + "/job/" + string.Join("/job/", GetDetails(jobDto).Select(HttpUtility.UrlEncode)) + "/";
            return jobDto;
        }

        /// <summary>
        /// Get the job details for creating the payload for triggering the job.
        /// </summary>
        /// <param name="branch">The optional branch</param>
        /// <returns>The job details</returns>
        public IEnumerable<string> GetDetails(string? branch = null) => GetDetails(this, branch);

        /// <summary>
        /// Get the job details for creating the URL.
        /// </summary>
        /// <param name="job">The job</param>
        /// <param name="branch">The optional branch</param>
        /// <returns>The job details</returns>
        public static IEnumerable<string> GetDetails(JobDto job, string? branch = null) =>
            new List<string>
            {
                job.ProductShortName.Replace(' ', '_'),
                job.ComponentConfigShortName.Replace(' ', '_'),
                job.Name,
                branch,
            }.Where(part => !string.IsNullOrWhiteSpace(part));
    }
}
