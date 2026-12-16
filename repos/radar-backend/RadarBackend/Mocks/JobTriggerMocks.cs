using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Trigger;
using RadarBackend.Models.Output.Trigger;

namespace RadarBackend.Mocks
{
    public class JobTriggerMocks
    {
        public static EditTriggerModel GetModel(int id = 3901, string? target_branch = null, string? name = null) =>
            new EditTriggerModel
            {
                Id = id,
                TargetBranch = target_branch,
                TargetJobId = 2601,
                SourceMilestoneId = 3601,
                SourceConfigId = 1601,
                Name = name != null ? name : $"test trigger name {id}",
                Parameters = new List<KeyValuePair<string, string>> { new KeyValuePair<string, string>("test parameter", "test value") },
            };

        public static IEnumerable<JobTriggerParameterConfig> GetMockConfigs() =>
            [
                new JobTriggerParameterConfig { Name = "test parameter name 1", ColumnName = "test parameter column" },
                new JobTriggerParameterConfig { Name = "test parameter name 2" },
            ];

        public static ICollection<JobTriggerParameter> GetMockParsedParameters() => [new JobTriggerParameter { Id = 4001 }];

        public static EditTriggerModel GetMockModel(int id = 3901) =>
            new EditTriggerModel
            {
                Id = id,
                Name = $"test trigger name {id}",
                SourceComponentId = 1701,
                SourceConfigId = 1601,
                SourceMilestoneId = 3601,
                TargetJobId = 2601,
                TargetBranch = $"test trigger branch {id}",
                Parameters = GetMockParamaters(),
            };

        public static IEnumerable<TriggerDto> GetMockTriggersDto() => [GetMockTriggerDto()];

        public static TriggerDto GetMockTriggerDto(int id = 3901) =>
            new TriggerDto
            {
                Id = id,
                Name = "test trigger name",
                SourceProductId = 1501,
                SourceProductName = "test product long name 1501",
                SourceConfigId = 1601,
                SourceConfigName = "test component config long name 1601",
                SourceComponentId = 1701,
                SourceComponentName = "test component version 1701",
                SourceMilestoneId = 3601,
                SourceMilestoneName = "test milestone name 3601",
                TargetConfigId = 1601,
                TargetConfigName = "test component config long name 1601",
                TargetJobId = 2601,
                TargetJobName = "test_job_name_2601",
                TargetBranch = "master",
                Parameters = new List<KeyValuePair<string, string>>(),
            };

        public static IEnumerable<JobTriggerConfig> GetConfigs() => [GetConfig(3901)];

        public static JobTriggerConfig GetConfig(int id = 3901) =>
            new JobTriggerConfig
            {
                Id = id,
                Name = "test trigger name",
                ComponentId = 1701,
                BuildMilestoneId = 3601,
                BuildSystemJobId = 2601,
                Branch = "master",
                JobTriggerParameters = GetMockParsedParameters(),
            };

        public static IEnumerable<KeyValuePair<string, string>> GetMockParamaters() => [new KeyValuePair<string, string>("key", "value")];

        public static IEnumerable<FlatTrigger> GetMockFlatTriggers(int productId = 1501) => [GetMockFlatTrigger(productId)];

        public static FlatTrigger GetMockFlatTrigger(int productId = 1501) =>
            new FlatTrigger
            {
                Trigger = GetConfig(),
                SourceProduct = ProductMocks.GetProduct(),
                SourceConfig = ComponentMocks.GetComponentConfig(),
                SourceComponent = ComponentMocks.GetComponent(1701, 1601, productId),
                SourceMilestone = BuildMilestoneMocks.GetMilestone(),
                TargetConfig = ComponentMocks.GetComponentConfig(),
                TargetJob = BuildSystemJobMocks.GetJob(),
            };

        public static IEnumerable<string> GetMockParamaterConfigs() => ["test parameter config"];

        public static IEnumerable<TriggerDto> GetTriggerDtos() => [GetMockTriggerDto()];
    }
}
