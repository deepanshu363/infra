namespace RadarBackend.Configuration
{
    public interface IRadarConfiguration
    {
        string AVScanStatusDomain { get; }
        string BuildConfigurationRegEx { get; }
        string BuildSystemsListRetainPermanentlyFlag { get; }
        bool IsProd { get; }
        string MileStoneChangeAction { get; }
        string MileStoneChangeValidation { get; }
        string RadarClientUrl { get; }
        string Environment { get; }
        string SCMValuesRegEx { get; }
        int TokenExpirationTime { get; }
        string TotalNumberOfQuarters { get; }
        string UserPermissionGroups { get; }
        string ValidBuildTypeValuesDomain { get; }
        string ValidOSPlatformValuesDomain { get; }
        string ValidVmSizeValuesDomain { get; }
    }
}
