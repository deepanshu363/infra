using System.Text.Json.Serialization;

namespace Provisioner.Models.Operations
{
    public class WithTrace
    {
        [JsonPropertyName("RequestId")]
        public required string RequestId { get; set; }
    }
}
