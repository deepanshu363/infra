using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Output.Navigation
{
    public class VersionNodeDto : Dto<string>
    {
        public string shortName { get; set; }
        public string longName { get; set; }

        public override string Identity() => $"{shortName}>>{longName}";

        public static VersionNodeDto Create(Component version) =>
            new VersionNodeDto { shortName = version.ComponentVersion, longName = version.ComponentVersion };
    }
}
