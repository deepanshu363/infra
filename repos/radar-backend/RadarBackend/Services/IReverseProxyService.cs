namespace RadarBackend.Services
{
    public interface IReverseProxyService
    {
        void EvictProductFromCache(string productShortName);
    }
}
