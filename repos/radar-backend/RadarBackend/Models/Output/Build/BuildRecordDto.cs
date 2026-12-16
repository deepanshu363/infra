using RadarBackend.Configuration;
using RadarBackend.Models.Local.Build;

namespace RadarBackend.Models.Output.Build
{
    public class BuildRecordDto : Dto<int>
    {
        public int BuildRecordID { get; set; }
        public string BuildSystem { get; set; }
        public string BuildSystemVersion { get; set; }
        public int ProductID { get; set; }
        public int ComponentID { get; set; }
        public string ComponentName { get; set; }
        public string ComponentVersion { get; set; }
        public int BuildNumber { get; set; }
        public string Type { get; set; }
        public int? PackageNumber { get; set; }
        public string PackageType { get; set; }
        public int? BuildSystemNumber { get; set; }
        public string BuildMilestone { get; set; }
        public int? PromotionState { get; set; }
        public string Branch { get; set; }
        public string Timestamp { get; set; }
        public string RadarBuildURL { get; set; }
        public string? BuildURL { get; set; }
        public string ArtifactoryURL { get; set; }
        public string ArtifactoryBuildURL { get; set; }
        public string ArtifactoryServer { get; set; }
        public string ArtifactoryServerCredentialId { get; set; }
        public string ArtifactsRoot { get; set; }
        public BuildArtifactFileshareDto BuildArtifactFileshare { get; set; }
        public string BuildResult { get; set; }
        public string BuildComment { get; set; }
        public string BugTrackingProjectName { get; set; }
        public string BugTrackingProjectVersion { get; set; }
        public string BugTrackingComponents { get; set; }
        public int? OpenProjectDefects { get; set; }
        public IEnumerable<BuildStepDto> BuildSteps { get; set; }
        public string KickOffComment { get; set; }
        public string UserInfo { get; set; }
        public int? RetainPermanently { get; set; }
        public string WhitelistingStatus { get; set; }
        public string BuildSystemJobName { get; set; }
        public string AVScanStatus { get; set; }
        public string AvScanError { get; set; }
        public string AvScanDatVersion { get; set; }
        public bool isRetainable { get; set; }
        public bool S3Copied { get; set; }
        public string GUID { get; set; }

        public override int Identity() => BuildRecordID;

        public static BuildRecordDto Create(
            FlatBuildRecord record,
            IRadarConfiguration radarConfiguration,
            DateTime? serverProvisioningTime
        ) =>
            new BuildRecordDto
            {
                BuildRecordID = record.Record.BuildRecordId,
                BuildSystem = record.Bom.BuildSystem,
                BuildSystemVersion = record.Bom.BuildSystemVersion,
                ProductID = record.Record.ProductId,
                ComponentID = record.Record.ComponentId,
                ComponentName = record.Config.ShortName,
                ComponentVersion = record.Component.ComponentVersion,
                BuildNumber = record.Record.BuildNumber,
                Type = record.Record.Type,
                PackageNumber = record.Record.PackageNumber,
                PackageType = record.Record.PackageType,
                BuildSystemNumber = record.Record.BuildSystemNumber,
                BuildMilestone = record.Milestone.BuildMilestoneName,
                PromotionState = record.Milestone.PromotionState,
                Branch = record.Record.Branch,
                Timestamp = record.Record.TimeStamp,
                RadarBuildURL = TrellixUrl.ForRadar(
                    radarConfiguration.RadarClientUrl,
                    record.Product,
                    record.Config,
                    record.Component,
                    record.Record
                ),
                BuildURL =
                    serverProvisioningTime == null || serverProvisioningTime > record.Record.CreatedOn ? null : record.Record.BuildUrl,
                ArtifactoryURL = record.ArtifactArtifactory?.ArtifactoryUrl,
                ArtifactoryBuildURL = record.ArtifactArtifactory?.ArtifactoryBuildUrl,
                ArtifactoryServer = record.ArtifactoryInstance?.Url,
                ArtifactoryServerCredentialId = record.ArtifactoryInstance?.CredentialId,
                ArtifactsRoot = record.ArtifactArtifactory?.ArtifactsRoot,
                BuildArtifactFileshare = BuildArtifactFileshareDto.Create(record),
                BuildResult = record.Record.BuildResult,
                BuildComment = record.Record.BuildComment,
                BugTrackingProjectName = record.Record.BugTrackingProjectName,
                BugTrackingProjectVersion = record.Record.BugTrackingProjectVersion,
                BugTrackingComponents = record.Record.BugTrackingComponents,
                OpenProjectDefects = record.Record.OpenProjectDefects,
                BuildSteps = record.Steps.OrderBy(s => s.BuildStepId).Select(BuildStepDto.Create),
                KickOffComment = record.Record.KickOffComment == null ? string.Empty : record.Record.KickOffComment.Trim(),
                UserInfo = record.Record.UserInfo == null ? string.Empty : record.Record.UserInfo.Trim(),
                RetainPermanently = record.Record.RetainPermanently,
                WhitelistingStatus = record.WhitelistingStatus?.Name,
                BuildSystemJobName = record.Record.BuildSystemJobName,
                AVScanStatus = record.Record.AvScanStatus,
                AvScanError = record.Record.AvScanError,
                AvScanDatVersion = record.Record.AvScanDatVersion,
                isRetainable = radarConfiguration
                    .BuildSystemsListRetainPermanentlyFlag.Split(',')
                    .ToList()
                    .ConvertAll(b => b.ToLower())
                    .Contains(record.Bom.BuildSystem.ToLower()),
                S3Copied = record.Record.S3copied > 0,
                GUID = record.Record.Guid,
            };
    }
}
