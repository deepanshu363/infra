using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Job
{
    public class CreateJobModel
    {
        public required int ComponentConfigId { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string Name { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string Type { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string ScmProvider { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string ScmScriptPath { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string ScmDiscovery { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string ScmIncludes { get; set; }
        public string? ScmExcludes { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string RepoName { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string RepoOwner { get; set; }
        public string? BuildForkTrust { get; set; }
        public bool BuildOriginPRHead { get; set; }
        public bool BuildOriginPRMerge { get; set; }
        public bool BuildForkPRHead { get; set; }
        public bool BuildForkPRMerge { get; set; }
        public required bool Active { get; set; }

        [AllowedValues("Default", "SkipInitialBuildOnFirstBranchIndexing", "SkipInitialBuildWhenGithubChecksAreSuccessful")]
        public required string BranchBuildStrategy { get; set; }
        public string? NoScmTriggerBranch { get; set; }
        public required int GithubInstanceId { get; set; }
    }
}
