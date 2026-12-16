using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Build;
using RadarBackend.Models.Output.Build;

namespace RadarBackend.Mocks
{
    public class BuildMocks
    {
        public static IEnumerable<VBuildRecordWithComponentAndMilestoneInfo> GetBuildRecordWithMilestones() =>
            [
                new VBuildRecordWithComponentAndMilestoneInfo
                {
                    BuildRecordId = 3401,
                    ProductId = 1501,
                    ComponentId = 1701,
                    ComponentVersion = "1.0.0",
                    BuildNumber = 10,
                    PackageNumber = 2,
                },
            ];

        public static IEnumerable<BuildRecordWithComponentAndMilestoneDto> GetBuildRecordWithMilestoneDtos() =>
            [
                new BuildRecordWithComponentAndMilestoneDto
                {
                    BuildRecordID = 3401,
                    ProductID = 1501,
                    ComponentID = 1701,
                    ComponentVersion = "1.0.0",
                    BuildNumber = 10,
                    PackageNumber = 2,
                },
            ];

        public static BuildRecordModel GetBuildRecordModel(int component = 1701, string type = "Default") =>
            new BuildRecordModel
            {
                Branch = "test branch",
                BuildMilestone = "test milestone name 3601",
                BuildSystemJobName = "test job name",
                BuildSystemNumber = 100,
                Component = $"test component config short name 1601",
                ComponentVersion = $"test component version {component}",
                GUID = "aaaa-aaaa-aaaa-aaaa",
                PackageToLatestBuildMilestone = "test milestone name 3601",
                Product = "test product short name 1501",
                Type = type,
                URL = "test build url",
                KickOffComment = "test kick off comment",
                UserInfo = "test uiser info",
            };

        public static IEnumerable<BuildStepModel> GetStepModels() => [GetStepModel(3401), GetStepModel(3402)];

        public static BuildStepModel GetStepModel(int id = 3401) =>
            new BuildStepModel
            {
                BuildRecordID = id,
                StepName = $"test step name {id}",
                StepResult = $"test step result {id}",
            };

        public static IEnumerable<BuildStep> GetSteps() => [GetStep(5902), GetStep(5901)];

        public static BuildStep GetStep(int id = 5901) =>
            new BuildStep
            {
                BuildStepId = id,
                BuildRecordId = 3401,
                StepName = $"test step name {id}",
                StepResult = $"test step result {id}",
                TimeStamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
            };

        public static BuildStepDto GetStepDto(int id = 5901) =>
            new BuildStepDto
            {
                BuildStepId = id,
                StepName = $"test step name {id}",
                StepResult = $"test step result {id}",
                TimeStamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
            };

        public static IEnumerable<BuildStepDto> GetStepDtos() => [GetStepDto(5901), GetStepDto(5902)];

        public static BuildRecord GetLatestBuildRecord() =>
            new BuildRecord
            {
                BuildRecordId = 3402,
                BuildMilestone = 3601,
                BuildNumber = 200,
                BuildMilestoneNavigation = BuildMilestoneMocks.GetMilestone(),
                BuildArtifactArtifactory = new BuildArtifactArtifactory { ArtifactoryUrl = "test artifactory url 2" },
            };

        public static BuildRecord GetLatestBuildRecordWithPromotionState() =>
            new BuildRecord
            {
                BuildRecordId = 3403,
                BuildMilestone = 3602,
                BuildNumber = 300,
                BuildMilestoneNavigation = BuildMilestoneMocks.GetMilestone(3602),
                BuildArtifactArtifactory = new BuildArtifactArtifactory { ArtifactoryUrl = "test artifactory url 3" },
            };

        public static IEnumerable<BuildRecord> GetBuildRecords() =>
            [
                new BuildRecord
                {
                    BuildRecordId = 3401,
                    BuildMilestone = 3601,
                    BuildNumber = 100,
                    BuildMilestoneNavigation = BuildMilestoneMocks.GetMilestone(),
                    BuildArtifactArtifactory = new BuildArtifactArtifactory { ArtifactoryUrl = "test artifactory url 1" },
                },
                new BuildRecord
                {
                    BuildRecordId = 3402,
                    BuildMilestone = 3601,
                    BuildNumber = 200,
                    BuildMilestoneNavigation = BuildMilestoneMocks.GetMilestone(),
                    BuildArtifactArtifactory = new BuildArtifactArtifactory { ArtifactoryUrl = "test artifactory url 2" },
                },
                new BuildRecord
                {
                    BuildRecordId = 3403,
                    BuildMilestone = 3602,
                    BuildNumber = 300,
                    BuildMilestoneNavigation = BuildMilestoneMocks.GetMilestone(3602),
                    BuildArtifactArtifactory = new BuildArtifactArtifactory { ArtifactoryUrl = "test artifactory url 3" },
                },
            ];

        public static BuildRecordModel GetModel(
            string product = "test product short name 1501",
            string component = "test component config short name 1601",
            int? package = 10
        ) =>
            new BuildRecordModel
            {
                Branch = "test branch",
                BuildMilestone = "test milestone name 3601",
                Type = "Default",
                BuildSystemNumber = 1,
                BuildNumber = 100,
                Component = component,
                ComponentVersion = "test component version 1701",
                KickOffComment = "test",
                Product = product,
                URL = "test url",
                UserInfo = "test user",
                Parameters = new Dictionary<string, object> { { "Key1", "Val1" } },
                PackageToBuildNumber = package,
            };

        public static BuildRecord GetBuildRecord(
            int id = 3401,
            int build_number = 100,
            int created_by = 1401,
            int product_id = 1501,
            int? clean_up_complete = null
        ) =>
            new BuildRecord
            {
                AvScanStatus = "test enumerate value 8101",
                BuildRecordId = id,
                BuildNumber = build_number,
                PackageNumber = 10,
                Branch = "trunk",
                BuildMilestoneNavigation = BuildMilestoneMocks.GetMilestone(),
                BuildResult = "passed",
                BuildUrl = "http://jenkins.example.com",
                CleanUpComplete = clean_up_complete,
                ComponentId = 1701,
                CreatedBy = created_by,
                CreatedOn = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                TimeStamp = "test timestamp",
                OpenProjectDefects = 10,
                VerDirResults = new List<VerDirResult>(),
                Type = "Default",
                ProductId = product_id,
                Boms = [new Bom { BuildSystem = "orbit" }],
                BuildParameters = [new BuildParameter(), new BuildParameter()],
                BuildMilestonesRecords = [new BuildMilestonesRecord(), new BuildMilestonesRecord(), new BuildMilestonesRecord()],
                BugTrackingProjectName = "test bug tracking project name",
                BugTrackingProjectVersion = "test bug tracking project version",
                BugTrackingComponents = "test bug tracking components",
            };

        public static BuildRecord GetBuildRecordWithoutAvScan(
            int id = 3401,
            int build_number = 100,
            int created_by = 1401,
            int product_id = 1501,
            int? clean_up_complete = null
        ) =>
            new BuildRecord
            {
                BuildRecordId = id,
                BuildNumber = build_number,
                PackageNumber = 10,
                Branch = "trunk",
                BuildMilestoneNavigation = BuildMilestoneMocks.GetMilestone(),
                BuildResult = "passed",
                BuildUrl = "http://jenkins.example.com",
                CleanUpComplete = clean_up_complete,
                ComponentId = 1701,
                CreatedBy = created_by,
                CreatedOn = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                TimeStamp = "test timestamp",
                OpenProjectDefects = 10,
                VerDirResults = new List<VerDirResult>(),
                Type = "Default",
                ProductId = product_id,
                Boms = [new Bom { BuildSystem = "orbit" }],
                BuildParameters = [new BuildParameter(), new BuildParameter()],
                BuildMilestonesRecords = [new BuildMilestonesRecord(), new BuildMilestonesRecord(), new BuildMilestonesRecord()],
                BugTrackingProjectName = "test bug tracking project name",
                BugTrackingProjectVersion = "test bug tracking project version",
                BugTrackingComponents = "test bug tracking components",
            };

        public static FlatBuildRecord GetFlatBuildRecord() =>
            new FlatBuildRecord
            {
                Bom = new Bom { BuildSystem = "test build system name", BuildSystemVersion = "test build system version" },
                Steps = GetSteps(),
                Milestone = new BuildMilestone { BuildMilestoneName = "test milestone name", PromotionState = 420 },
                WhitelistingStatus = new WhitelistingStatus { Name = "test status" },
                Record = new BuildRecord
                {
                    BuildRecordId = 3401,
                    ProductId = 1501,
                    ComponentId = 1701,
                    BuildNumber = 104,
                    Type = "Build",
                    PackageNumber = 105,
                    PackageType = "Package",
                    BuildSystemNumber = 106,
                    Branch = "test branch name",
                    TimeStamp = "test timestamp",
                    BuildUrl = "test url",
                    BuildResult = "test result",
                    BuildComment = "test comment",
                    BugTrackingProjectName = "test bug project name",
                    BugTrackingProjectVersion = "test bug project version",
                    BugTrackingComponents = "test bug components",
                    OpenProjectDefects = 107,
                    KickOffComment = "test comment  ",
                    UserInfo = "test user  ",
                    RetainPermanently = 1,
                    BuildSystemJobName = "test job name",
                    AvScanStatus = "test av scan status",
                    AvScanDatVersion = "test av scan version",
                    CreatedOn = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                },
                Product = new Product { ProductShortName = "test product short name" },
                Component = new Component { ComponentVersion = "test component version" },
                Config = new ComponentConfig
                {
                    ShortName = "test component config short name",
                    LongName = "test comonent config long name",
                },
            };

        public static BuildRecordDto GetBuildRecordDto() =>
            new BuildRecordDto
            {
                BuildRecordID = 3401,
                ProductID = 1501,
                ComponentID = 1701,
                ComponentName = "test component config short name",
                ComponentVersion = "test component version",
                BuildNumber = 104,
                Type = "Build",
                PackageNumber = 105,
                PackageType = "Package",
                BuildSystemNumber = 106,
                Branch = "test branch name",
                Timestamp = "test timestamp",
                BuildURL = "test url",
                BuildResult = "test result",
                BuildComment = "test comment",
                BugTrackingProjectName = "test bug project name",
                BugTrackingProjectVersion = "test bug project version",
                BugTrackingComponents = "test bug components",
                OpenProjectDefects = 107,
                RadarBuildURL =
                    "http://client.example.com/Product/test%20product%20short%20name/Builds/test%20component%20config%20short%20name/test%20component%20version/test%20branch%20name/104.105",
                KickOffComment = "test comment",
                UserInfo = "test user",
                RetainPermanently = 1,
                BuildSystemJobName = "test job name",
                AVScanStatus = "test av scan status",
                AvScanDatVersion = "test av scan version",
                BuildSystem = "test build system name",
                BuildSystemVersion = "test build system version",
                BuildMilestone = "test milestone name",
                PromotionState = 420,
                BuildSteps = GetStepDtos(),
                WhitelistingStatus = "test status",
            };

        public static IEnumerable<BuildParameter> GetParameters() =>
            [new BuildParameter { Name = "test parameter name", Value = "test parameter value" }];

        public static IEnumerable<BuildParameterDto> GetParameterDtos() =>
            [new BuildParameterDto { Name = "test parameter name", Value = "test parameter value" }];

        public static ActionByBuildRecordId GetActionByBuildRecordId(int id = 3401) => new ActionByBuildRecordId { BuildRecordId = id };

        public static BuildResultModel GetBuildResultModel() => new BuildResultModel { BuildRecordID = 3401, BuildResult = "test result" };

        public static HighLevelBuildReportDto GetBuildReportDto() =>
            new HighLevelBuildReportDto
            {
                Branch = "test branch",
                BuildStartTime = "test start time",
                Dependencies = new HighLevelBuildReportDependenciesDto { Upstream = 123, Downstream = 234 },
                BuildNumber = 345,
                BuildRecordID = 456,
                BuildResult = "test result",
                CodeCoverageScans = 567,
                CoverityOutstandingDefects = 678,
                InterTestOpResult = "test interop result",
                MileStone = "test milestone",
                OpenDefects = 789,
                Parameters = 890,
                ProductId = 901,
            };

        public static BuildSearchResponseDto GetSearchResult() =>
            new BuildSearchResponseDto
            {
                ArtifactoryUrl = "http://artifactory.example.com/",
                BuildNumber = 100,
                BuildRecordId = 3401,
            };

        public static IEnumerable<BuildLogDto> GetLogDtos() =>
            [
                new BuildLogDto
                {
                    BuildRecordId = 3401,
                    Message = "test message",
                    Level = "test level",
                },
            ];

        public static BugTrackingInfoDto GetBugTrackingInfoDto() =>
            new BugTrackingInfoDto
            {
                BugTrackingProjectName = "test bug tracking project name",
                BugTrackingProjectVersion = "test bug tracking project version",
                BugTrackingComponents = "test bug tracking components",
            };

        public static AvScanStatusModel GetAvScanStatusModel(
            int id = 3401,
            string status = "test enumerate value 8101",
            string error = ""
        ) =>
            new AvScanStatusModel
            {
                BuildRecordId = id,
                Status = status,
                Error = error,
            };

        public static IEnumerable<BuildIdAndVersionDto> GetBuildIdAndVersionDtos() =>
            [new BuildIdAndVersionDto { BuildRecordID = 3401, version = "test version" }];
    }
}
