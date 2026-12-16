using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Output.Navigation
{
    public class ComponentNodeDto : Dto<string>
    {
        public string shortName { get; set; }
        public string longName { get; set; }
        public IEnumerable<VersionNodeDto> children { get; set; }

        public override string Identity() => $"{shortName}>>{longName}";

        public static ComponentNodeDto Create(ComponentConfig component) =>
            new ComponentNodeDto { shortName = component.ShortName, longName = component.LongName };
    }
}
