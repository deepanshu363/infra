using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Output.Signing
{
    public class CertificateDto : Dto<int>
    {
        public int Id { get; set; }
        public string Name { get; set; }
        public string PublicCert { get; set; }
        public string KeyContainer { get; set; }
        public string Hash { get; set; }
        public string Description { get; set; }
        public string DescriptionUrl { get; set; }
        public string ExpirationDate { get; set; }
        public bool SelfSigned { get; set; }

        public override int Identity() => Id;

        public static CertificateDto Create(Certificate certificate) =>
            new CertificateDto
            {
                Id = certificate.Id,
                Name = certificate.Name,
                PublicCert = certificate.PublicCert,
                KeyContainer = certificate.KeyContainer,
                Hash = certificate.Hash,
                Description = certificate.Description,
                DescriptionUrl = certificate.DescriptionUrl,
                ExpirationDate = certificate.ExpirationDate.ToString("yyyy-MM-dd"),
                SelfSigned = certificate.SelfSigned,
            };
    }
}
