using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Build;
using RadarBackend.Models.Output.Build;

namespace RadarBackend.Services
{
    public interface IBuildService
    {
        void AssertBuildRecordExists(int buildRecordID);
        void SetArtifactoryUrl(ArtifactoryUrlModel model, int artifactoryInstanceId, int createdBy);
        void UpdateBuildStep(BuildStepModel model);
        int AddNewBuildRecord(BuildRecordModel Build, bool generateBuildNumber, bool generatePackageNumber);
        int GetBuildMilestoneId(string buildMilestoneName);
        string GetBuildMilestoneName(int buildMilestoneId);
        int GetBuildMilestonePromotionState(int buildMilestoneId);
        bool CheckBuildMilestoneProgressionIsValid(int currentBuildMilestoneId, int newBuildMileStoneId);
        HighLevelBuildReportDto GetHighLevelBuildReport(
            string productName,
            string componentName,
            string componentVersion,
            string buildNumber,
            string branch
        );
        BuildSearchResponseDto SearchLatestBuild(
            string productName,
            string componentName,
            string componentVersion,
            string milestone,
            bool useExactMilestone = false
        );
        IEnumerable<int> GetEcmMockMasterRecordId(int buildRecordId);
        void UpdateEcmBuildMilestone(string ecmMasterRecordId, string milestone, string comment);
        string GenerateBuildInfoAsString(BuildRecordModel Build);
        BuildRecord? GetBuildRecordByBuildRecordId(int buildRecordId);
        int CreateBuildMilestone(BuildMilestonesRecord newBuildMilestone, int updatedBy);
        void UpdateBuildWithResult(int buildRecordId, string buildResult, int updatedBy);
        BuildRecordDto GetBuildRecord(int buildRecordId);
        BuildRecordDto GetBuildRecord(string componentName, string componentVersion, int? BuildNumber, int? PackageNumber, string type);
        int GetNextBuildNumber(int componentId);
        void CreateBuildLog(BuildLogModel buildLog);
        IEnumerable<BuildLogDto> GetBuildLogs(int buildRecordId);
        BugTrackingInfoDto GetBugTrackingBuildInfo(int buildRecordId);
        IEnumerable<BuildRecordWithComponentAndMilestoneDto> GetBuildRecords(
            string componentName,
            string componentVersion,
            string type,
            string branch,
            int? buildNumber,
            int? packageNumber,
            bool onlyMaxPackage,
            int milestoneId,
            bool milestoneHistory,
            int? promotionState,
            bool exactPromotionState,
            int? limit
        );
        IEnumerable<BuildRecordWithComponentAndMilestoneDto> GetLatestPromotedBuilds(int promotionState, int minutes, string type);
        IEnumerable<BuildRecordWithComponentAndMilestoneDto> GetLatestBuildMilestones(int minutes, string type);
        IEnumerable<BuildMilestoneDto> GetBuildMilestones(string componentName, string componentVersion);
        string DoesBuildRecordExistForPackaging(BuildRecordModel Data);
        BuildRecordDto SearchBuildRecord(
            string productName,
            string componentName,
            string componentVersion,
            string milestone,
            int? buildNumber,
            string type,
            string packageType,
            int? packageNumber,
            bool useExactMilestone
        );
        int? GetBuildNumberByLatestBuildMilestone(BuildRecordModel data);
        int? GeneratePackageNumber(int componentId, int buildNumber, string type);
        bool IsBuildTypeValid(string value);
        List<string> GetJobTypeByBuildType(string type);
        IEnumerable<BuildMilestoneDto> GetActiveBuildMilestones(int? minPromotionState);
        IEnumerable<BuildMilestoneRecordDto> GetBuildMilestoneHistory(int buildRecordId);
        IEnumerable<BuildMilestoneDto> GetBuildMilestoneProgression(int buildRecordId);
        IEnumerable<string> GetBuildNumbersWithVersionForComponent(string componentName, string type, int promotionState);
        void MoveBuildsToNewProductByComponentId(int componentId, int productId);
        void UpdateWhitelistingStatus(int buildRecordId, int status, int updatedBy);
        WhitelistingStatus GetWhitelistingStatusByName(string name);
        WhitelistingStatus GetWhitelistingStatus(int buildRecordId);
        IEnumerable<FlatBuildMilestoneAction> SetRetainPermanentlyFlag(int buildRecordId, bool isDependency);
        int CreateBuildNode(NodeModel node, int userId);
        BuildNode GetBuildNodeById(int nodeId);
        void UpdateAvScanStatus(int buildRecordId, string status, int promotionState, string error);
        void UpdateAvDatVersion(int buildRecordId, string antivirusDatVer);
        IEnumerable<BuildIdAndVersionDto> GetBuildsWithIDsForComponents(string componentName, string type, int promotionState);
        IEnumerable<BuildParameterDto> GetBuildParameters(int buildRecordId);
        BuildsForComponentDto GetBuildsForComponent(int componentConfigId, GetBuildsByComponentModel request);
        BuildsForComponentDto GetBuildsForComponentVersion(int componentId, GetBuildsByVersionModel request);
        BuildRecordDto GetBuildByGuid(string guid);
        void AddActionsToBuildMilestone(int recordId, IEnumerable<BuildMilestonesAction> responses);
        void CleanUp(int[] buildRecordIds, int updatedBy);
        BuildRecord GetBuildRecord(int productId, int componentId, int buildNumber, int? packageNumber);
        int SaveBuildData(
            BuildRecord buildRecord,
            Bom bom,
            IEnumerable<BuildMilestonesRecord> bmHistory,
            BuildArtifactArtifactory? buildArtifactArtifactory,
            BuildArtifactFileshare? buildArtifactFileshare
        );
        IEnumerable<BuildMilestonesRecord> GetBuildMilestonesHistoryFromModel(IEnumerable<BuildMilestoneModel> models);
        void SetS3Copied(int buildRecordId, int updatedBy);
        bool IsAvScanSuccessful(int buildRecordId);
        void SetAvScanJobId(int buildRecordId, string jobId);
        IEnumerable<MilestoneActionConfig> GetMilestoneActionConfigs(int minPromotionState);
        void SetComment(int buildRecordId, string comment);
        public IEnumerable<BuildRecord> CancelAllBuildsForProduct(Product p);
    }
}
