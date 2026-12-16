using Amazon;
using Amazon.SecretsManager;
using RadarBackend.Configuration;

namespace RadarBackend.Aws.impl
{
    /// <summary>
    /// This class provides an implementation for IAmazonSecretsManager, which can be requested via DI.
    /// </summary>
    public class RadarAmazonSecretsManager(INetworkConfiguration configuration, AwsSecretServiceCredentials credentials)
        : AmazonSecretsManagerClient(
            credentials,
            new AmazonSecretsManagerConfig
            {
                ProxyHost = configuration.ProxyHost,
                ProxyPort = configuration.ProxyPort,
                RegionEndpoint = RegionEndpoint.USWest2,
            }
        ) { }
}
