namespace RadarBackend.Models.Output.Signing
{
    public class AllSigningDataDto : Dto<int>
    {
        public IEnumerable<CertificateDto> Certificates { get; set; }
        public IEnumerable<FlatSigningConfigDto> Configs { get; set; }
        public IEnumerable<SigningServiceDto> Services { get; set; }
        public IEnumerable<SigningTypeDto> Types { get; set; }

        public override int Identity() => 1;

        public static AllSigningDataDto Create(
            IEnumerable<CertificateDto> certificates,
            IEnumerable<FlatSigningConfigDto> configs,
            IEnumerable<SigningServiceDto> services,
            IEnumerable<SigningTypeDto> types
        ) =>
            new AllSigningDataDto
            {
                Certificates = certificates,
                Configs = configs,
                Services = services,
                Types = types,
            };
    }
}
