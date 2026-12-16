namespace RadarBackend.Configuration.impl
{
    public class RadarConfiguration : IRadarConfiguration
    {
        public required string AVScanStatusDomain { get; set; }
        public required string BuildConfigurationRegEx { get; set; }
        public required string BuildSystemsListRetainPermanentlyFlag { get; set; }
        public required string Environment { get; set; }
        public bool IsProd => Environment.Equals("Prod", StringComparison.OrdinalIgnoreCase);
        public required string MileStoneChangeAction { get; set; }
        public required string MileStoneChangeValidation { get; set; }
        public required string RadarClientUrl { get; set; }
        public required string SCMValuesRegEx { get; set; }
        public int TokenExpirationTime { get; set; }
        public required string TotalNumberOfQuarters { get; set; }
        public required string UserPermissionGroups { get; set; }
        public required string ValidBuildTypeValuesDomain { get; set; }
        public required string ValidOSPlatformValuesDomain { get; set; }
        public required string ValidVmSizeValuesDomain { get; set; }
    }
}
