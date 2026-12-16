using System.Text.Json.Serialization;

namespace Provisioner.Models.Signing
{
    public class CredentialsResponse
    {
        [JsonPropertyName("username")]
        public required string Username { get; set; }

        [JsonPropertyName("password")]
        public required string Password { get; set; }
    }
}
