using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Local.Build
{
    public class FlatBuildMilestone
    {
        public BuildMilestone BuildMilestone { get; set; }
        public MilestoneActionConfig MilestoneActionConfig { get; set; }
    }
}
