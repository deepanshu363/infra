using System.Text.Json.Serialization;

namespace Provisioner.Models
{
    public class OrbitTemplate
    {
        [JsonPropertyName("Name")]
        public required string Name { get; set; }

        [JsonPropertyName("Snapshots")]
        public required IEnumerable<string> Snapshots { get; set; }

        [JsonPropertyName("Released")]
        public required IEnumerable<string> Released { get; set; }
    }
}
