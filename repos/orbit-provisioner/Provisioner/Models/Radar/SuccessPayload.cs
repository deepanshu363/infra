using System.Text.Json;

namespace Provisioner.Models.Radar
{
    public class SuccessPayload
    {
        public required int Id { get; set; }
        public required string Status { get; set; }
        public string? IP { get; set; }
        public required string Operation { get; set; }
    }
}
