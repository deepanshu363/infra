using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Build;
using RadarBackend.Models.Output.Build;

namespace RadarBackend.Mocks
{
    public class BuildMilestoneMocks
    {
        public static BuildMilestoneData GetMilestoneData(int id = 3601, int build_record_id = 3401) =>
            new BuildMilestoneData()
            {
                BuildMilestone = $"test milestone name {id}",
                Comment = $"test milestone comment {id}",
                BuildRecordID = build_record_id,
            };

        public static BuildMilestoneModel GetModel(int id = 3601, int hour = 0) =>
            new BuildMilestoneModel
            {
                BuildMilestone = $"test milestone name {id}",
                Comment = $"test milestone comment {id}",
                Timestamp = new DateTime(2000, 1, 1, hour, 0, 0, DateTimeKind.Utc),
                Username = $"test milestone user {id}",
            };

        public static IEnumerable<BuildMilestoneModel> GetModels(int id = 3601) => [GetModel(id, 0), GetModel(id + 1, 1)];

        public static BuildMilestonesRecord GetRecord(int id = 3601) =>
            new BuildMilestonesRecord
            {
                BuildRecordId = 3401,
                NewBuildMilestoneId = id,
                PreviousBuildMilestoneId = id - 1,
                Username = "test username",
                Comment = "test comment",
                CreatedOn = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
            };

        public static IEnumerable<BuildMilestonesRecord> GetRecords() => [GetRecord()];

        public static IEnumerable<FlatBuildMilestoneRecord> GetFlatRecords() =>
            [
                new FlatBuildMilestoneRecord
                {
                    Action = GetAction(6001),
                    Product = ProductMocks.GetProduct(),
                    Component = ComponentMocks.GetComponent(),
                    MilestoneRecord = GetRecord(),
                    PreviousMilestone = GetMilestone(3603),
                    NewMilestone = GetMilestone(3604),
                },
                new FlatBuildMilestoneRecord
                {
                    Action = GetAction(6002),
                    Product = ProductMocks.GetProduct(),
                    Component = ComponentMocks.GetComponent(),
                    MilestoneRecord = GetRecord(),
                    PreviousMilestone = GetMilestone(3603),
                    NewMilestone = GetMilestone(3604),
                },
            ];

        public static BuildMilestone GetMilestone(int id = 3601) =>
            new BuildMilestone
            {
                BuildMilestoneId = id,
                BuildMilestoneName = $"test milestone name {id}",
                BuildMilestoneLevel = id - 3600,
                PromotionState = 100 + id,
                Searchable = 1,
                Active = 1,
            };

        public static BuildMilestoneDto GetMilestoneDto(int id = 3601, bool actions = false) =>
            new BuildMilestoneDto
            {
                BuildMileStoneId = id,
                BuildMilestoneName = $"test milestone name {id}",
                BuildMileStoneLevel = id - 3600,
                PromotionState = 100 + id,
                Actions = !actions
                    ? null
                    :
                    [
                        new BuildMilestoneActionConfigDto
                        {
                            Id = 1,
                            MinPromotionState = 10,
                            Name = "test action config name",
                            Description = "test action config description",
                        },
                    ],
            };

        public static IEnumerable<BuildMilestoneDto> GetMilestoneDtos() =>
            [GetMilestoneDto(3601), GetMilestoneDto(3602), GetMilestoneDto(3603)];

        public static IEnumerable<BuildMilestone> GetMilestones() =>
            new List<BuildMilestone> { GetMilestone(3601), GetMilestone(3602), GetMilestone(3603) };

        public static IEnumerable<BuildMilestoneRecordDto> GetRecordDtos() =>
            [
                new BuildMilestoneRecordDto
                {
                    Actions = new List<BuildMilestoneActionDto>
                    {
                        new BuildMilestoneActionDto
                        {
                            Id = 6001,
                            Name = "test action name 6001",
                            Type = "Info",
                            Message = "test action message 6001",
                            Timestamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                        },
                        new BuildMilestoneActionDto
                        {
                            Id = 6002,
                            Name = "test action name 6002",
                            Type = "Info",
                            Message = "test action message 6002",
                            Timestamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                        },
                    },
                    BuildRecordId = 3401,
                    Username = "test username",
                    Comment = "test comment",
                    Timestamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                    PreviousBuildMilestone = "test milestone name 3603",
                    NewBuildMilestone = "test milestone name 3604",
                },
            ];

        public static IEnumerable<FlatBuildMilestone> GetFlatMilestones() =>
            [
                new FlatBuildMilestone
                {
                    BuildMilestone = GetMilestone(),
                    MilestoneActionConfig = new MilestoneActionConfig
                    {
                        Id = 1,
                        MinPromotionState = 10,
                        Name = "test action config name",
                        Description = "test action config description",
                    },
                },
            ];

        public static BuildMilestonesAction GetAction(int id = 6001, string type = "Info") =>
            new BuildMilestonesAction
            {
                Id = id,
                Name = $"test action name {id}",
                Type = type,
                Message = $"test action message {id}",
                Timestamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
            };

        public static IEnumerable<BuildMilestonesAction> GetActions() => [GetAction()];

        public static FlatBuildMilestoneAction GetFlatAction(int id = 6001, string type = "Info") =>
            new FlatBuildMilestoneAction
            {
                Action = new BuildMilestonesAction
                {
                    Id = id,
                    Name = $"test action name {id}",
                    Type = type,
                    Message = $"test action message {id}",
                    Timestamp = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                },
            };

        public static IEnumerable<FlatBuildMilestoneAction> GetFlatActions(string type = "Info") => [GetFlatAction(6001, type)];

        public static IEnumerable<MilestoneActionConfig> GetBuildMilestoneActionConfigs() => [];

        public static IEnumerable<VBuildMilestonesWithComponentIdInfo> GetMilestoneInfos() =>
            [new VBuildMilestonesWithComponentIdInfo { BuildMilestoneId = 3601, BuildMilestoneName = "test milestone name 3601" }];
    }
}
