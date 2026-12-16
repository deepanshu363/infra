using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Signing
{
    public class CreateSigningConfigModel
    {
        [Required(AllowEmptyStrings = false)]
        public required string Name { get; set; }
        public string? CustomCert { get; set; }
        public required int TypeId { get; set; }
        public required int CertificateId { get; set; }
    }
}
