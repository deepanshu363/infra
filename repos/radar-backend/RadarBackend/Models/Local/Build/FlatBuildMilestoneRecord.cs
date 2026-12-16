using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Local.Build
{
    public class FlatBuildMilestoneRecord : FlatBuildMilestoneAction
    {
        public BuildMilestonesRecord MilestoneRecord { get; set; }
        public BuildMilestone PreviousMilestone { get; set; }
        public BuildMilestone NewMilestone { get; set; }
    }
}
