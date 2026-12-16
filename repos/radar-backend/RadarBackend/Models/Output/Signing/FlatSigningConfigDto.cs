using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Output.Signing
{
    public class FlatSigningConfigDto : Dto<int>
    {
        public int Id { get; set; }
        public string Name { get; set; }
        public string CustomCert { get; set; }
        public string CertificateName { get; set; }
        public int CertificateId { get; set; }
        public string TypeName { get; set; }
        public int TypeId { get; set; }

        public override int Identity() => Id;

        public static FlatSigningConfigDto Create(SigningTypeConfig signingTypeConfig, Certificate certificate, SigningType type) =>
            new FlatSigningConfigDto
            {
                Id = signingTypeConfig.Id,
                Name = signingTypeConfig.Name,
                CustomCert = signingTypeConfig.CustomCert,
                CertificateName = certificate.Name,
                CertificateId = certificate.Id,
                TypeName = type.Name,
                TypeId = type.Id,
            };
    }
}
