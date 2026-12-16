using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Output.Build
{
    public class BuildMilestoneDto : Dto<int>
    {
        public int BuildMileStoneId { get; set; }
        public string BuildMilestoneName { get; set; }
        public int BuildMileStoneLevel { get; set; }
        public int PromotionState { get; set; }
        public IEnumerable<BuildMilestoneActionConfigDto> Actions { get; set; }

        public override int Identity() => BuildMileStoneId;

        public static BuildMilestoneDto Create(BuildMilestone milestone) =>
            new BuildMilestoneDto
            {
                BuildMileStoneId = milestone.BuildMilestoneId,
                BuildMilestoneName = milestone.BuildMilestoneName,
                BuildMileStoneLevel = milestone.BuildMilestoneLevel,
                PromotionState = milestone.PromotionState,
            };

        public static BuildMilestoneDto Create(VBuildMilestonesWithComponentIdInfo milestone) =>
            new BuildMilestoneDto { BuildMileStoneId = milestone.BuildMilestoneId, BuildMilestoneName = milestone.BuildMilestoneName };
    }
}
