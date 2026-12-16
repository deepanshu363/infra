using System.Text.Json.Serialization;

namespace Provisioner.Models
{
    public class ConfigurationSshPayload
    {
        [JsonPropertyName("action")]
        public required string Action { get; set; }

        [JsonPropertyName("orbit_environment")]
        public required string OrbitEnvironment { get; set; }

        [JsonPropertyName("ip_address")]
        public required string IpAddress { get; set; }

        [JsonPropertyName("product_id")]
        public int ProductId { get; set; }

        [JsonPropertyName("product_name")]
        public required string ProductName { get; set; }

        [JsonPropertyName("secrets")]
        public required ConfigurationSecretsPayload Secrets { get; set; }

        [JsonPropertyName("vm_size")]
        public required string VmSize { get; set; }
    }
}
