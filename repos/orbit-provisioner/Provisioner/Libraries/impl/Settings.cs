namespace Provisioner.Libraries.impl
{
    public class Settings : ISettings
    {
        public required string AmqpUrl { get; set; }
        public required string ApiToken { get; set; }
        public required string AwsAccessKey { get; set; }
        public required string AwsSecretKey { get; set; }
        public required string BmpmServiceAccPassword { get; set; }
        public required string BmpmServiceAccUsername { get; set; }
        public required string CdaPassword { get; set; }
        public required string CdaUsername { get; set; }
        public required string EcmLocalCred { get; set; }
        public required string FastsignPassword { get; set; }
        public required string FastsignUsername { get; set; }
        public required string GcpProjectId { get; set; }
        public required string GcpRegion { get; set; }
        public required string GcpZone { get; set; }
        public required string JcascReloadToken { get; set; }
        public required string KubernetesToken { get; set; }
        public required string LdapBindPassword { get; set; }
        public required string LdapBindUsername { get; set; }
        public required int MaxRetries { get; set; }
        public required string OrbitEnvironment { get; set; }
        public required string PypelineArtifactoryToken { get; set; }
        public required string PypelineArtifactoryUsername { get; set; }
        public required string RadarToken { get; set; }
        public required string RadarUrl { get; set; }
        public required string ServiceAccountEmail { get; set; }
        public required string SigningServiceSecret { get; set; }
        public required int SshDelaySeconds { get; set; }
        public required int SshTimeout { get; set; }
        public required string SshKeyPath { get; set; }
    }
}
