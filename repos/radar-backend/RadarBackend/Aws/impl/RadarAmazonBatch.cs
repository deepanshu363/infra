using Amazon.Batch;
using RadarBackend.Configuration;

namespace RadarBackend.Aws.impl
{
    /// <summary>
    /// This class provides an implementation for IAmazonBatch, which can be requested via DI.
    /// </summary>
    public class RadarAmazonBatch(INetworkConfiguration configuration, AwsBatchCredentials credentials)
        : AmazonBatchClient(
            credentials,
            new AmazonBatchConfig
            {
                ProxyHost = configuration.ProxyHost,
                ProxyPort = configuration.ProxyPort,
                RegionEndpoint = Amazon.RegionEndpoint.USWest2,
            }
        ) { }
}
