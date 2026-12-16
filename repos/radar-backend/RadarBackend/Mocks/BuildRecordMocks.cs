using Microsoft.AspNetCore.Components;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Artifact;
using RadarBackend.Models.Local.Build;

namespace RadarBackend.Mocks
{
    public class BuildRecordMocks
    {
        public static BuildRecord GetBuildRecord(
            int id = 3401,
            int milestone_id = 3601,
            int product_id = 1501,
            int component_id = 1701,
            int user_id = 1401,
            string type = "Default"
        ) =>
            new BuildRecord
            {
                Branch = "test branch",
                BuildResult = "test result",
                BuildRecordId = id,
                ProductId = product_id,
                ComponentId = component_id,
                BuildNumber = id - 3301,
                BuildMilestone = milestone_id,
                BuildUrl = $"https://jenkins.example.com/product/{product_id}/build/{id}",
                TimeStamp = "2000-01-01 12:00:00 AM",
                CreatedOn = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                UpdatedOn = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                CreatedBy = user_id,
                UpdatedBy = user_id,
                OpenProjectDefects = 10,
                S3copied = 0,
                Type = type,
            };

        public static IEnumerable<BuildRecord> GetBuildRecords() =>
            new List<BuildRecord> { GetBuildRecord(3401), GetBuildRecord(3402), GetBuildRecord(3403) };

        public static CreateBuildRecordModel GetCreateBuildRecordModel(
            string component_name = "test component config short name 1601",
            string component_version = "test component version 1701",
            string product_name = "test product short name 1501",
            int build_number = 100,
            int? package_number = null,
            string type = "Default",
            BuildArtifactArtifactoryModel? artifact_artifactory = null,
            BuildArtifactFileshareModel? artifact_fileshare = null
        ) =>
            new CreateBuildRecordModel
            {
                ComponentName = component_name,
                ComponentVersion = component_version,
                ProductName = product_name,
                BuildNumber = build_number,
                PackageNumber = package_number,
                BuildMilestone = "test milestone name 3601",
                BuildMilestoneHistory = BuildMilestoneMocks.GetModels(),
                BuildUrl = "MockUrl",
                BuildResult = "SUCCESS",
                Type = type,
                BuildSystemJobName = "TEST_JOB_NAME",
                BuildSystemName = "Orbit",
                BuildSystemVersion = "Test",
                BOMLocked = false,
                OriginalIdentifier = 1,
                BuildArtifactArtifactory = artifact_artifactory,
                BuildArtifactFileshare = artifact_fileshare,
            };
    }
}
