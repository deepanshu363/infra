using Amazon.Runtime;

namespace RadarBackend.Aws
{
    public class AwsSecretServiceCredentials(IAwsConfiguration configuration)
        : BasicAWSCredentials(configuration.AccessKey, configuration.SecretKey) { }
}
