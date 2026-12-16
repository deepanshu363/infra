using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Output.Signing
{
    public class SigningConfigDto : Dto<int>
    {
        public int Id { get; set; }
        public string Name { get; set; }
        public string CustomCert { get; set; }
        public CertificateDto Certificate { get; set; }

        public SigningTypeDto SigningType { get; set; }

        public override int Identity() => Id;

        public static SigningConfigDto Create(
            SigningTypeConfig signingTypeConfig,
            Certificate certificate,
            SigningType type,
            SigningService service
        ) =>
            new SigningConfigDto
            {
                Id = signingTypeConfig.Id,
                Name = signingTypeConfig.Name,
                CustomCert = signingTypeConfig.CustomCert,
                Certificate = CertificateDto.Create(certificate),
                SigningType = SigningTypeDto.Create(type, service),
            };
    }
}
