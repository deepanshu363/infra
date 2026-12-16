using System.Text.Json.Serialization;

namespace Provisioner.Models.Operations
{
    public class MachineProvisionRequest : MachineConfigureRequest
    {
        [JsonPropertyName("Name")]
        public required string Name { get; set; }

        [JsonPropertyName("Version")]
        public required string Version { get; set; }

        [JsonPropertyName("Active")]
        public bool Active { get; set; }
    }
}
