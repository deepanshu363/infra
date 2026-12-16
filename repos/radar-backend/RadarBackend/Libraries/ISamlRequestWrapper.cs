namespace RadarBackend.Libraries
{
    public interface ISamlRequestWrapper
    {
        string GetRedirectUrl(string url, string relayState);
    }
}
