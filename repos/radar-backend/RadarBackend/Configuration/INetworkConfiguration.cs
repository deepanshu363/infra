namespace RadarBackend.Configuration
{
    public interface INetworkConfiguration
    {
        string ProxyHost { get; }
        int ProxyPort { get; }
    }
}
