using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Local.Build
{
    public class FlatBuildMilestoneAction
    {
        public required BuildMilestonesAction Action { get; set; }
        public BuildRecord? BuildRecord { get; set; }
        public Product? Product { get; set; }
        public Component? Component { get; set; }
        public ComponentConfig? Config { get; set; }
    }
}
