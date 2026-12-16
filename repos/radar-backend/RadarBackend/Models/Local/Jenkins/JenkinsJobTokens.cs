namespace RadarBackend.Models.Local.Jenkins
{
    /// <summary>
    /// Placeholders for the templates used to create
    /// Jenkins jobs via XML configuration.
    /// </summary>
    public class JenkinsJobTokens
    {
        public string AuthToken { get; set; }
        public string BranchDiscoveryTrait { get; set; }
        public string Disabled { get; set; }
        public string FolderScanTrigger { get; set; }
        public string ForkPullRequestDiscoveryTrait { get; set; }
        public string GithubApi { get; set; }
        public string NoScmTriggerBranch { get; set; }
        public string OriginPullRequestDiscoveryTrait { get; set; }
        public string RepositoryName { get; set; }
        public string RepositoryOwner { get; set; }
        public string RepositoryUrl { get; set; }
        public string ScmExcludes { get; set; }
        public string ScmIncludes { get; set; }
        public string ScriptPath { get; set; }
        public string BranchBuildStrategy { get; set; }
        public string SshCredentialId { get; set; }
        public string TagDiscoveryTrait { get; set; }
        public string TokenCredentialId { get; set; }
    }
}
