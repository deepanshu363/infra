using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Job;
using RadarBackend.Models.Output.Job;

namespace RadarBackend.Mocks
{
    public class BuildSystemJobMocks
    {
        public static UpdateJobModel GetCreateJobModel(
            int id = 2601,
            int githubInstanceId = 1101,
            int componentConfigId = 1601,
            string provider = "github"
        ) =>
            new UpdateJobModel
            {
                Active = true,
                Id = id,
                Name = $"test_job_name_{id}",
                Type = "test job type",
                ScmProvider = provider,
                ScmScriptPath = "test job script path",
                ScmIncludes = "test job scm includes",
                ScmDiscovery = "test job scm discovery",
                RepoName = $"test job repo name {id}",
                RepoOwner = $"test job repo owner {id}",
                BranchBuildStrategy = "SkipInitialBuildOnFirstBranchIndexing",
                GithubInstanceId = githubInstanceId,
                ComponentConfigId = componentConfigId,
            };

        public static BuildSystemJob GetJob(int id = 2601, string type = "mb pipeline") =>
            new BuildSystemJob
            {
                Id = id,
                Name = $"test_job_name_{id}",
                Type = type,
                ScmProvider = $"test job scm provider {id}",
                ScmScriptPath = $"test job script path {id}",
                ScmIncludes = $"test job scm includes {id}",
                ScmExcludes = $"test job scm excludes {id}",
                ScmDiscovery = $"test job scm discovery {id}",
                Active = 1,
                BuildForkTrust = $"test job build fork trust {id}",
                BuildOriginPrhead = true,
                BuildOriginPrmerge = false,
                BuildForkPrhead = true,
                BuildForkPrmerge = false,
                RepoName = $"test job repo name {id}",
                RepoOwner = $"test job repo owner {id}",
                RemoteAuthToken = $"test job remote auth token {id}",
                NoScmTriggerBranch = $"test job not scm trigger branch {id}",
                BranchBuildStrategy = "SkipInitialBuildOnFirstBranchIndexing",
            };

        public static FlatJob GetFlatJob(int id = 2601, int product_id = 1501, string type = "mb pipeline") =>
            new FlatJob
            {
                Product = ProductMocks.GetProduct(product_id),
                Config = ComponentMocks.GetComponentConfig(),
                Instance = GithubMocks.GetInstance(),
                Job = GetJob(id, type),
            };

        public static IEnumerable<FlatJob> GetFlatJobs() => new List<FlatJob> { GetFlatJob(2601), GetFlatJob(2602), GetFlatJob(2603) };

        public static JobDto GetJobDto(int id = 2601, int product_id = 1501, int config_id = 1601, string type = "mb pipeline") =>
            new JobDto
            {
                Id = id,
                Name = $"test_job_name_{id}",
                Type = type,
                ScmProvider = $"test job scm provider {id}",
                ScmScriptPath = $"test job script path {id}",
                ScmIncludes = $"test job scm includes {id}",
                ScmExcludes = $"test job scm excludes {id}",
                ScmDiscovery = $"test job scm discovery {id}",
                Active = true,
                BuildForkTrust = $"test job build fork trust {id}",
                BuildOriginPRHead = true,
                BuildOriginPRMerge = false,
                BuildForkPRHead = true,
                BuildForkPRMerge = false,
                RepoName = $"test job repo name {id}",
                RepoOwner = $"test job repo owner {id}",
                RemoteAuthToken = $"test job remote auth token {id}",
                NoScmTriggerBranch = $"test job not scm trigger branch {id}",
                BranchBuildStrategy = "SkipInitialBuildOnFirstBranchIndexing",
                GithubInstance = GithubMocks.GetGithubInstanceDto(),
                Url =
                    $"http://example.com/job/test_product_short_name_{product_id}/job/test_component_config_short_name_{config_id}/job/test_job_name_{id}/",
                ProductId = product_id,
                ProductLongName = $"test product long name {product_id}",
                ProductShortName = $"test product short name {product_id}",
                ComponentConfigId = config_id,
                ComponentConfigLongName = $"test component config long name {config_id}",
                ComponentConfigShortName = $"test component config short name {config_id}",
            };

        public static IEnumerable<JobDto> GetJobsDtos() => new List<JobDto> { GetJobDto(2601), GetJobDto(2602), GetJobDto(2603) };
    }
}
