using RadarBackend.Models.Local.Validation;
using RadarBackend.Services;

namespace RadarBackend.Validators.impl
{
    public class MilestoneProgressionValidator(IBuildService buildService) : IValidator
    {
        public string Validate(ValidatorModel model)
        {
            if (!buildService.CheckBuildMilestoneProgressionIsValid(model.CurrentBuildMilestoneId, model.NewBuildMilestoneId))
            {
                var current = buildService.GetBuildMilestoneName(model.CurrentBuildMilestoneId);
                var next = buildService.GetBuildMilestoneName(model.NewBuildMilestoneId);
                return $"You cannot progress from milestone '{current}' to milestone '{next}'.";
            }
            return string.Empty;
        }
    }
}
