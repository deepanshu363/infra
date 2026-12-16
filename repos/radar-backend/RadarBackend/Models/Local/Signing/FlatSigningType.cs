using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Local.Signing
{
    public class FlatSigningType
    {
        public SigningType Type { get; set; }
        public SigningService Service { get; set; }
    }
}
