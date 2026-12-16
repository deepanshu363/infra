using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Output.Taxonomy
{
    public class ComponentNameDto : Dto<string>
    {
        public required string ComponentName { get; set; }
        public required string ComponentLongName { get; set; }

        public override string Identity() => ComponentName;

        public static ComponentNameDto Create(ComponentConfig config) =>
            new ComponentNameDto { ComponentName = config.ShortName, ComponentLongName = config.LongName };
    }
}
