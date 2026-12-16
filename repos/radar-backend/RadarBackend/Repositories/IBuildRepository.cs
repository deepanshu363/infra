using System.Linq.Expressions;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Build;

namespace RadarBackend.Repositories
{
    public interface IBuildRepository
    {
        void SetArtifactoryUrl(ArtifactoryUrlModel data, int artifactoryInstanceId, int createdBy);
        int GetBuildStepId(int buildRecordId, string name);
        void CreateBuildStep(BuildStepModel model);
        void UpdateBuildStep(int id, string result);
        int? GetBuildMilestoneId(string buildMilestoneName);
        string GetBuildMilestoneName(int buildMilestoneId);
        int? GetBuildMilestonePromotionState(int buildMilestoneId);
        BuildRecord GetBuildRecordByBuildRecordId(int buildRecordId);
        int CreateBuildMilestone(BuildMilestonesRecord newBuildMilestone, int updatedBy);
        void UpdateBuildWithResult(int buildRecordId, string buildResult, int updatedBy);
        IEnumerable<BuildMilestone> GetActiveBuildMilestones(int? minPromotionState);
        IEnumerable<FlatBuildMilestoneRecord> GetBuildMilestoneHistory(int buildRecordId);
        IEnumerable<FlatBuildMilestone> GetAllowedBuildMilestoneProgressions(Expression<Func<FlatBuildMilestone, bool>> predicate);
        BuildMilestone GetBuildMilestoneById(int id);
        FlatBuildRecord? GetBuildRecord(int buildRecordId);
        FlatBuildRecord? GetBuildRecord(int componentId, int? BuildNumber, int? PackageNumber, IEnumerable<string> types);
        BuildRecord GetBuildRecordByTaxonomyAndBuildNumber(int productId, int componentId, int? packageToBuildNumber);
        BuildMilestone GetBuildMilestoneByName(string name);
        FlatBuildRecord? SearchBuildRecord(
            int productId,
            int componentId,
            int? buildNumber,
            string type,
            string packageType,
            int? packageNumber,
            bool useExactMilestone,
            BuildMilestone milestone,
            IEnumerable<string> types
        );
        BuildRecord GetLatestBuildRecordByMilestone(int productId, int componentId, BuildMilestone milestone);
        BuildRecord GetLatestPackageByComponentAndBuildNumber(int componentId, int buildNumber);
        void CreateBuildLog(BuildLogModel model);
        IEnumerable<VBuildRecordWithComponentAndMilestoneInfo> GetBuildRecords(
            string componentName,
            string componentVersion,
            IEnumerable<string> jobTypes,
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
        IEnumerable<VBuildRecordWithComponentAndMilestoneInfo> GetLatestPromotedBuilds(
            int promotionState,
            int minutes,
            IEnumerable<string> types
        );
        IEnumerable<VBuildRecordWithComponentAndMilestoneInfo> GetLatestBuildMilestones(int minutes, IEnumerable<string> types);
        IEnumerable<BuildMilestone> GetBuildMilestones();
        IEnumerable<VBuildMilestonesWithComponentIdInfo> GetBuildMilestones(int componentId);
        int GetNextBuildNumber(int componentId);
        BuildRecord? GetBuildRecordByTaxonomyBuildNumberBranch(int productId, int componentId, string buildNumber, string branch);
        int SaveBuildRecord(BuildRecord newBuildRecord);
        BuildRecord GetLatestBuildRecordByComponentProduct(int productId, int componentId, int milestoneid);
        IEnumerable<VBuildRecordWithComponentAndMilestoneInfo> GetBuildRecordWithComponentAndMilestoneInfos(
            IEnumerable<Component> components,
            IEnumerable<string> types,
            int promotionState
        );
        void MoveBuildsToNewProductByComponentId(int componentId, int productId);
        void UpdateWhitelistingStatus(int buildRecordId, int status, int updatedBy);
        void UpdateBuildWithOpenProjectDefects(int buildRecordId, int openProjectDefects);
        FlatBuildMilestoneAction SetRetainPermanentlyFlag(int buildRecordId, bool isDependency);
        WhitelistingStatus GetWhitelistingStatusByName(string name);
        WhitelistingStatus GetWhitelistingStatus(int buildRecordId);
        int CreateBuildNode(NodeModel node, int userId);
        BuildNode GetBuildNodeById(int nodeId);
        IEnumerable<BuildNode> GetBuildNodesByBuildID(int buildRecordId);
        void UpdateAvScanStatus(int buildRecordId, string status, int promotionState, string error);
        void UpdateAvDatVersion(int buildRecordId, string version);
        void SaveBuildParameters(int buildRecordId, Dictionary<string, object> parameters);
        IEnumerable<BuildParameter> GetBuildParameters(int buildRecordId);
        IQueryable<VHighLevelBuildReportsForComponent> GetBuildsForComponent(int componentConfigId, GetBuildsByComponentModel request);
        IQueryable<VHighLevelBuildReportsForComponent> GetBuildsForComponentVersion(int componentId, GetBuildsByVersionModel request);
        FlatBuildRecord GetBuildByGuid(string guid);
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
        void SetS3Copied(int buildRecordId, int updatedBy);
        bool IsAvScanSuccessful(int buildRecordId);
        void SetAvScanJobId(int buildRecordId, string jobId);
        IEnumerable<MilestoneActionConfig> GetMilestoneActionConfigs(int minPromotionState);
        IEnumerable<BuildLog> GetBuildLogs(int buildRecordId);
        void SetComment(int buildRecordId, string comment);
        BuildRecord? GetNextBuild(int buildRecordId, int componentId);
        BuildRecord? GetPreviousBuild(int buildRecordId, int componentId);
        BuildRecord? GetHighestPromotionStateBuild(int productId, int componentId);
        public IEnumerable<BuildRecord> CancelAllBuildsForProduct(Product p);
    }
}
