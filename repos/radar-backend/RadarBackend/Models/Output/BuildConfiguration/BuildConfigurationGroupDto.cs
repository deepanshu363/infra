using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Output.BuildConfiguration
{
    public class BuildConfigurationGroupDto : Dto<string>
    {
        public required string Name { get; set; }
        public required string Description { get; set; }

        public override string Identity() => Name;

        public static BuildConfigurationGroupDto Create(BuildConfigurationGroup group) =>
            new BuildConfigurationGroupDto { Name = group.Name, Description = group.Description };
    }
}
