namespace Provisioner.Libraries
{
    public interface ISettings
    {
        string AmqpUrl { get; }
        string ApiToken { get; }
        string AwsAccessKey { get; }
        string AwsSecretKey { get; }
        string BmpmServiceAccPassword { get; }
        string BmpmServiceAccUsername { get; }
        string CdaPassword { get; }
        string CdaUsername { get; }
        string EcmLocalCred { get; }
        string FastsignPassword { get; }
        string FastsignUsername { get; }
        string GcpProjectId { get; }
        string GcpRegion { get; }
        string GcpZone { get; }
        string JcascReloadToken { get; }
        string KubernetesToken { get; }
        string LdapBindPassword { get; }
        string LdapBindUsername { get; }
        int MaxRetries { get; }
        string OrbitEnvironment { get; }
        string PypelineArtifactoryToken { get; }
        string PypelineArtifactoryUsername { get; }
        string RadarToken { get; }
        string RadarUrl { get; }
        string ServiceAccountEmail { get; }
        string SigningServiceSecret { get; }
        int SshDelaySeconds { get; }
        int SshTimeout { get; }
        string SshKeyPath { get; }
    }
}
