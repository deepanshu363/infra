namespace RadarBackend.Configuration
{
    public interface IEcmConfiguration
    {
        string ApiPassword { get; }
        string ApiUrl { get; }
        string ApiUsername { get; }
        string Url { get; }
    }
}
