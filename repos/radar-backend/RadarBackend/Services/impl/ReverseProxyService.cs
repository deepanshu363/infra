using RadarBackend.Configuration;
using RadarBackend.Libraries;

namespace RadarBackend.Services.impl
{
    public class ReverseProxyService(IApiUtils apiUtils, IIntegrationConfiguration configuration) : IReverseProxyService
    {
        /// <summary>
        /// Evicts a single product from the reverse proxy server's cache
        /// </summary>
        /// <param name="productShortName">The name of the product to evict</param>
        public void EvictProductFromCache(string productShortName)
        {
            string url = string.Format(
                "{0}:9999/product/{1}/",
                "https://" + configuration.JenkinsReverseProxy,
                productShortName.ToLowerInvariant()
            );
            var status = apiUtils.GenericGetRequestWithAuth(url, configuration.JenkinsReverseProxyAuth);
            if (status != 200)
            {
                throw new HttpRequestException($"Reverse proxy responded with HTTP status code {status}.");
            }
        }
    }
}
