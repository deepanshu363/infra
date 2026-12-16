using System.Text.Json.Serialization;
using Provisioner.Models;

namespace Provisioner.Models
{
    public class CredentialsResponsePayload
    {
        [JsonPropertyName("userName")]
        public required string UserName { get; set; }

        [JsonPropertyName("userEmail")]
        public required string UserEmail { get; set; }

        [JsonPropertyName("domainName")]
        public required string DomainName { get; set; }

        [JsonPropertyName("isServiceAccount")]
        public bool IsServiceAccount { get; set; }

        [JsonPropertyName("token")]
        public required string Token { get; set; }
    }
}
