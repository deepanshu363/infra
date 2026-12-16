using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Output.Build
{
    public class BuildMilestoneActionConfigDto : Dto<int>
    {
        public int Id { get; set; }
        public string Name { get; set; }
        public string Description { get; set; }
        public int MinPromotionState { get; set; }

        public override int Identity() => Id;

        public static BuildMilestoneActionConfigDto Create(MilestoneActionConfig actionConfig) =>
            new BuildMilestoneActionConfigDto
            {
                Id = actionConfig.Id,
                Name = actionConfig.Name,
                Description = actionConfig.Description,
                MinPromotionState = actionConfig.MinPromotionState,
            };
    }
}
