namespace RadarBackend.Models.Local.Build
{
    public class ActionModel
    {
        public int BuildRecordId { get; set; }
        public string BuildNumber { get; set; }
        public string ArtifactoryURL { get; set; }
        public string ProductName { get; set; }
        public string ComponentName { get; set; }
        public string ComponentVersion { get; set; }
        public string BuildMilestone { get; set; }
        public string NewBuildMilestone { get; set; }
        public string Username { get; set; }
        public int BuildMilestoneId { get; set; }
        public int? WhitelistingStatus { get; set; }
        public int ComponentId { get; set; }
        public int ProductId { get; set; }
        public bool TagGithub { get; set; }
        public string CustomTag { get; set; }
        public string AvScanStatus { get; set; }
    }
}
