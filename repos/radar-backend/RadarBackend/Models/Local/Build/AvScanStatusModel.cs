using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Build
{
    public class AvScanStatusModel
    {
        public required int BuildRecordId { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string Status { get; set; }
        public string? Error { get; set; }
    }
}
