using System.Text.Json;

namespace Provisioner.Models.Radar
{
    public class ErrorPayload
    {
        public required int Id { get; set; }
        public required string Message { get; set; }
        public required string Operation { get; set; }
    }
}
