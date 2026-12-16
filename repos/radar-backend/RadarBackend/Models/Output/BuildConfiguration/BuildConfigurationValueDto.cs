using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Output.BuildConfiguration
{
    public class BuildConfigurationValueDto : Dto<string>
    {
        public required string Key { get; set; }
        public string? Value { get; set; }
        public required string Description { get; set; }
        public IEnumerable<string> Groups { get; set; }

        public override string Identity() => Key;

        public static BuildConfigurationValueDto Create(BuildConfigurationValue value) =>
            new BuildConfigurationValueDto
            {
                Key = value.Key,
                Value = value.Value,
                Description = value.Description,
            };
    }
}
