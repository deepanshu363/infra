using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Build
{
    public class BuildSigningModel
    {
        public required int BuildRecordID { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string CertificateIdentity { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string Tool { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string Status { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string FileName { get; set; }
        public required int BuildNode { get; set; }
        public string? Message { get; set; }
        public string? TimestampServer { get; set; }
    }
}
