using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Signing
{
    public class CreateCertificateModel
    {
        [Required(AllowEmptyStrings = false)]
        public required string Name { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string PublicCert { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string KeyContainer { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string Hash { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string Description { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string DescriptionUrl { get; set; }
        public required DateOnly ExpirationDate { get; set; }
        public required bool SelfSigned { get; set; }
    }
}
