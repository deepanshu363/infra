using System.Text.Json.Serialization;

namespace Provisioner.Models
{
    public class ConfigurationSecretsPayload
    {
        [JsonPropertyName("AWS_ACCESS_KEY")]
        public required string AwsAccessKey { get; set; }

        [JsonPropertyName("AWS_SECRET_KEY")]
        public required string AwsSecretKey { get; set; }

        [JsonPropertyName("CDA_PASSWORD")]
        public required string CdaPassword { get; set; }

        [JsonPropertyName("CDA_USERNAME")]
        public required string CdaUsername { get; set; }

        [JsonPropertyName("ECM_LOCAL_CRED")]
        public required string EcmLocalCred { get; set; }

        [JsonPropertyName("JCASC_RELOAD_TOKEN")]
        public required string JcascReloadToken { get; set; }

        [JsonPropertyName("KUBERNETES_SERVER_CERTIFICATE")]
        public required string KubernetesCertificate { get; set; }

        [JsonPropertyName("KUBERNETES_TOKEN")]
        public required string KubernetesToken { get; set; }

        [JsonPropertyName("LDAP_BIND_PASSWORD")]
        public required string LdapBindPassword { get; set; }

        [JsonPropertyName("LDAP_BIND_USERNAME")]
        public required string LdapBindUsername { get; set; }

        [JsonPropertyName("ORBIT_BMPM_SERVICE_ACC_PASSWORD")]
        public required string OrbitBmpmServiceAccPassword { get; set; }

        [JsonPropertyName("ORBIT_BMPM_SERVICE_ACC_USERNAME")]
        public required string OrbitBmpmServiceAccUsername { get; set; }

        [JsonPropertyName("PYPELINE_ARTIFACTORY_TOKEN")]
        public required string PypelineArtifactoryToken { get; set; }

        [JsonPropertyName("PYPELINE_ARTIFACTORY_USERNAME")]
        public required string PypelineArtifactoryUsername { get; set; }

        [JsonPropertyName("RADAR_TOKEN")]
        public required string RadarToken { get; set; }

        [JsonPropertyName("SIGNING_SERVICE_PASSWORD")]
        public required string SigningServicePassword { get; set; }

        [JsonPropertyName("SIGNING_SERVICE_USERNAME")]
        public required string SigningServiceUsername { get; set; }

        [JsonPropertyName("TRELLIX_SIGNING_SERVER_PASSWORD")]
        public required string TrellixSigningServerPassword { get; set; }

        [JsonPropertyName("TRELLIX_SIGNING_SERVER_USERNAME")]
        public required string TrellixSigningServerUsername { get; set; }
    }
}
