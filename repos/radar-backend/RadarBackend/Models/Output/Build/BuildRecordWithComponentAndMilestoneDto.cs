using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Output.Build
{
    public class BuildRecordWithComponentAndMilestoneDto : Dto<int>
    {
        public string ArtifactoryURL { get; set; }
        public string Branch { get; set; }
        public string BuildComment { get; set; }
        public int BuildMilestoneId { get; set; }
        public string BuildMilestoneName { get; set; }
        public int BuildNumber { get; set; }
        public int BuildRecordID { get; set; }
        public string BuildResult { get; set; }
        public int? BuildSystemNumber { get; set; }
        public string BuildURL { get; set; }
        public int ComponentID { get; set; }
        public string ComponentName { get; set; }
        public string ComponentVersion { get; set; }
        public string KickOffComment { get; set; }
        public object OpenProductDefects { get; set; }
        public int? OpenProjectDefects { get; set; }
        public int? PackageNumber { get; set; }
        public string PackageType { get; set; }
        public int ProductID { get; set; }
        public int PromotionState { get; set; }
        public int? RetainPermanently { get; set; }
        public byte S3Copied { get; set; }
        public int? S3PromotionState { get; set; }
        public string TimeStamp { get; set; }
        public string Type { get; set; }
        public string UserInfo { get; set; }
        public int? WhitelistingPromotionState { get; set; }
        public int? WhitelistingStatus { get; set; }

        public override int Identity() => BuildRecordID;

        public static BuildRecordWithComponentAndMilestoneDto Create(VBuildRecordWithComponentAndMilestoneInfo record) =>
            new BuildRecordWithComponentAndMilestoneDto
            {
                ArtifactoryURL = record.ArtifactoryUrl,
                Branch = record.Branch,
                BuildComment = record.BuildComment,
                BuildMilestoneId = record.BuildMilestoneId,
                BuildMilestoneName = record.BuildMilestoneName,
                BuildNumber = record.BuildNumber,
                BuildRecordID = record.BuildRecordId,
                BuildResult = record.BuildResult,
                BuildSystemNumber = record.BuildSystemNumber,
                BuildURL = record.BuildUrl,
                ComponentID = record.ComponentId,
                ComponentName = record.ComponentName,
                ComponentVersion = record.ComponentVersion,
                KickOffComment = record.KickOffComment,
                OpenProductDefects = null,
                OpenProjectDefects = record.OpenProjectDefects,
                PackageNumber = record.PackageNumber,
                PackageType = record.PackageType,
                ProductID = record.ProductId,
                PromotionState = record.PromotionState,
                RetainPermanently = record.RetainPermanently,
                S3Copied = record.S3copied,
                S3PromotionState = record.S3promotionState,
                TimeStamp = record.TimeStamp,
                Type = record.Type,
                UserInfo = record.UserInfo,
                WhitelistingPromotionState = record.WhitelistingPromotionState,
                WhitelistingStatus = record.WhitelistingStatus,
            };
    }
}
