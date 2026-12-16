﻿namespace RadarBackend.Configuration
{
    public interface IIntegrationConfiguration
    {
        string CdaUsername { get; }
        string CdaPassword { get; }
        string JenkinsReverseProxy { get; }
        string JenkinsReverseProxyAuth { get; }
        string TagGithubStatus { get; }
        string ProvisionerApiToken { get; }
        string ProvisionerApiUrl { get; }
        string ProvisionerMessageQueueHostname { get; }
        string ProvisionerMessageQueueUsername { get; }
        string ProvisionerMessageQueuePassword { get; }
    }
}
