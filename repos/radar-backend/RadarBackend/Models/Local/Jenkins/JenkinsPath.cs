namespace RadarBackend.Models.Local.Jenkins
{
    public class JenkinsPath
    {
        public int Id { get; set; }
        public string Type { get; set; }
        public string ScmProvider { get; set; }
        public string ScmScriptPath { get; set; }
        public string ScmDiscovery { get; set; }
        public string ScmIncludes { get; set; }
        public string ScmExcludes { get; set; }
        public string BuildForkTrust { get; set; }
        public string ProductName { get; set; }
        public string ComponentName { get; set; }
        public string JobName { get; set; }
        public string PreviousJobName { get; set; }
        public string RepoName { get; set; }
        public string RepoOwner { get; set; }
        public string RemoteAuthToken { get; set; }
        public bool MovePrevious { get; set; }
        public bool BuildOriginPRHead { get; set; }
        public bool BuildOriginPRMerge { get; set; }
        public bool BuildForkPRHead { get; set; }
        public bool BuildForkPRMerge { get; set; }
        public bool Active { get; set; }
        public bool IsCreate { get; set; }
        public string BranchBuildStrategy { get; set; }
        public string NoScmTriggerBranch { get; set; }
    }
}
