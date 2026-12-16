using System.Text.Json.Serialization;

namespace Provisioner.Models.Signing
{
    public class TokenResponse
    {
        [JsonPropertyName("access_token")]
        public required string AccessToken { get; set; }
    }
}
