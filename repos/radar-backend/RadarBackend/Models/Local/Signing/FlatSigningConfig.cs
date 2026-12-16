using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Local.Signing
{
    public class FlatSigningConfig
    {
        public SigningTypeConfig Config { get; set; }
        public Certificate Certificate { get; set; }
        public SigningType Type { get; set; }
        public SigningService Service { get; set; }
    }
}
