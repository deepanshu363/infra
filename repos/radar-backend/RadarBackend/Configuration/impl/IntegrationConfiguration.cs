namespace RadarBackend.Configuration.impl
{
    public class IntegrationConfiguration : IIntegrationConfiguration
    {
        public required string CdaUsername { get; set; }
        public required string CdaPassword { get; set; }
        public required string JenkinsReverseProxy { get; set; }
        public required string JenkinsReverseProxyAuth { get; set; }
        public required string TagGithubStatus { get; set; }
        public required string ProvisionerApiToken { get; set; }
        public required string ProvisionerApiUrl { get; set; }
        public required string ProvisionerMessageQueueHostname { get; set; }
        public required string ProvisionerMessageQueueUsername { get; set; }
        public required string ProvisionerMessageQueuePassword { get; set; }
    }
}
