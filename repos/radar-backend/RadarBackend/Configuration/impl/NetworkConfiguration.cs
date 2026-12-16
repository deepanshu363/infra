namespace RadarBackend.Configuration.impl
{
    public class NetworkConfiguration : INetworkConfiguration
    {
        public required string ProxyHost { get; set; }
        public int ProxyPort { get; set; }
    }
}
