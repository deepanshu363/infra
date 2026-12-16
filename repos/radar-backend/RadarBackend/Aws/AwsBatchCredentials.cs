using Amazon.Runtime;

namespace RadarBackend.Aws
{
    public class AwsBatchCredentials(IAwsConfiguration configuration)
        : BasicAWSCredentials(configuration.BatchJobAccessKey, configuration.BatchJobSecretKey) { }
}
