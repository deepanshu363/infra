using RadarBackend.Actions.impl;
using RadarBackend.Models.Local.Build;

namespace RadarBackend.Mocks
{
    public class ActionMocks
    {
        public static ActionModel GetModel(
            int build_record_id = 3401,
            int product_id = 1501,
            string artifactory_url = "test artifactory url",
            string av_scan_status = "test av scan status",
            bool tag_github = true
        ) =>
            new ActionModel
            {
                ArtifactoryURL = artifactory_url,
                AvScanStatus = av_scan_status,
                BuildRecordId = build_record_id,
                BuildNumber = "test build number",
                BuildMilestoneId = 3601,
                BuildMilestone = "test milestone name 3601",
                ComponentId = 1701,
                ComponentName = "test component config short name 1601",
                ComponentVersion = "test component version 1701",
                ProductId = product_id,
                ProductName = $"test product short name {product_id}",
                TagGithub = tag_github,
                WhitelistingStatus = 1,
            };
    }
}
