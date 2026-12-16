using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.BuildConfiguration;
using RadarBackend.Models.Output.BuildConfiguration;

namespace RadarBackend.Mocks
{
    public class BuildConfigurationMocks
    {
        public static BuildConfigurationGroupModel GetGroupModel(int id = 4101, string new_name = "") =>
            new BuildConfigurationGroupModel
            {
                Name = $"test group name {id}",
                NewName = string.IsNullOrEmpty(new_name) ? $"test_group_new_name_{id}" : new_name,
                Description = $"test group description {id}",
            };

        public static IEnumerable<BuildConfigurationGroupDto> GetGroupDtos() => [GetGroupDto(4101), GetGroupDto(4102)];

        public static BuildConfigurationGroupDto GetGroupDto(int id = 4101) =>
            new BuildConfigurationGroupDto { Name = $"test group name {id}", Description = $"test group description {id}" };

        public static IEnumerable<BuildConfigurationGroup> GetGroups() => [GetGroup(4101), GetGroup(4102)];

        public static BuildConfigurationGroup GetGroup(int id = 4101) =>
            new BuildConfigurationGroup
            {
                Id = id,
                CreatedAt = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                UpdatedAt = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                CreatedBy = 1401,
                UpdatedBy = 1401,
                Name = $"test group name {id}",
                Description = $"test group description {id}",
            };

        public static BuildConfigurationGroupValueModel GetGroupValueModel(int value = 4201, int group = 4101) =>
            new BuildConfigurationGroupValueModel { Key = $"test value key {value}", Group = $"test group name {group}" };

        public static BuildConfigurationValueModel GetValueModel(int id = 4201, string new_key = "") =>
            new BuildConfigurationValueModel
            {
                Key = $"test value key {id}",
                NewKey = string.IsNullOrEmpty(new_key) ? $"test value new key {id}" : new_key,
                Value = $"test value {id}",
                Description = $"test value description {id}",
            };

        public static BuildConfigurationValue GetValue(int id = 4201) =>
            new BuildConfigurationValue
            {
                Id = id,
                CreatedAt = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                UpdatedAt = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                CreatedBy = 1401,
                UpdatedBy = 1401,
                Key = $"test value key {id}",
                Value = $"test value {id}",
                Description = $"test value description {id}",
            };

        public static Dictionary<string, string?> GetValuesDictionary() =>
            new Dictionary<string, string?> { { "test value key 4201", "test value 4201" }, { "test value key 4202", "test value 4201" } };

        public static IEnumerable<FlatBuildConfigurationValue> GetFlatValues() =>
            [
                new FlatBuildConfigurationValue { Group = GetGroup(4101), Value = GetValue(4201) },
                new FlatBuildConfigurationValue { Group = GetGroup(4102), Value = GetValue(4201) },
                new FlatBuildConfigurationValue { Group = GetGroup(4101), Value = GetValue(4202) },
            ];

        public static IEnumerable<BuildConfigurationValueDto> GetValueDtos() =>
            [
                new BuildConfigurationValueDto
                {
                    Key = "test value key 4201",
                    Value = "test value 4201",
                    Groups = new List<string> { "test group name 4101", "test group name 4102" },
                    Description = "test value description 4201",
                },
                new BuildConfigurationValueDto
                {
                    Key = "test value key 4202",
                    Value = "test value 4202",
                    Groups = new List<string> { "test group name 4101" },
                    Description = "test value description 4202",
                },
            ];
    }
}
