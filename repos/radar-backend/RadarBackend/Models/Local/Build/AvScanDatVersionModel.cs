using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Build
{
    public class AvScanDatVersionModel
    {
        public required int BuildRecordId { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string Version { get; set; }
    }
}
