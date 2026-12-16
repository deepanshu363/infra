namespace RadarBackend.Aws
{
    public interface IAwsConfiguration
    {
        string RadarEnvironment { get; }
        string AccessKey { get; }
        string SecretKey { get; }
        string BatchJobAccessKey { get; }
        string BatchJobSecretKey { get; }
        string AvScanJobDefinition { get; }
        string AvScanJobQueue { get; }
    }
}
