namespace RadarBackend.Aws.impl
{
    public class AwsConfiguration(IConfiguration configuration) : IAwsConfiguration
    {
        public string RadarEnvironment => configuration.GetSection("Aws").GetValue<string>("RadarEnvironment");
        public string AccessKey => configuration.GetSection("Aws").GetValue<string>("AccessKey");
        public string SecretKey => configuration.GetSection("Aws").GetValue<string>("SecretKey");
        public string BatchJobAccessKey => configuration.GetSection("Aws").GetValue<string>("BatchJobAccessKey");
        public string BatchJobSecretKey => configuration.GetSection("Aws").GetValue<string>("BatchJobSecretKey");
        public string AvScanJobDefinition => configuration.GetSection("Aws").GetValue<string>("AvScanJobDefinition");
        public string AvScanJobQueue => configuration.GetSection("Aws").GetValue<string>("AvScanJobQueue");
    }
}
