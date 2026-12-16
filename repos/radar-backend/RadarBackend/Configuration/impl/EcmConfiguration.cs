namespace RadarBackend.Configuration.impl
{
    public class EcmConfiguration : IEcmConfiguration
    {
        public required string ApiPassword { get; set; }
        public required string ApiUrl { get; set; }
        public required string ApiUsername { get; set; }
        public required string Url { get; set; }
    }
}
