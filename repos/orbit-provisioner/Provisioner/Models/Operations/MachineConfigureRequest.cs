using System.Text.Json.Serialization;

namespace Provisioner.Models.Operations
{
    public class MachineConfigureRequest : MachineOperationRequest
    {
        [JsonPropertyName("ProductName")]
        public required string ProductName { get; set; }

        [JsonPropertyName("ProductId")]
        public int ProductId { get; set; }

        [JsonPropertyName("VMSize")]
        public required string VMSize { get; set; }

        [JsonPropertyName("Token")]
        public required string Token { get; set; }

        [JsonPropertyName("Action")]
        public required string Action { get; set; }
    }
}
