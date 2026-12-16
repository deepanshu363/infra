using System.Text.Json.Serialization;

namespace Provisioner.Models.Operations
{
    public class MachineOperationRequest : WithTrace
    {
        [JsonPropertyName("Id")]
        public int Id { get; set; }

        [JsonPropertyName("VMName")]
        public required string VMName { get; set; }
    }
}
