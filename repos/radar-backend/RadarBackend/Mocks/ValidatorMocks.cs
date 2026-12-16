using RadarBackend.Models.Local.Validation;

namespace RadarBackend.Mocks
{
    public class ValidatorMocks
    {
        public static ValidatorModel GetModel(
            int id = 3401,
            int milestone_id = 3601,
            int created_by = 1401,
            int? clean_up_complete = null
        ) =>
            new ValidatorModel
            {
                BuildRecord = BuildMocks.GetBuildRecord(id, created_by: created_by, clean_up_complete: clean_up_complete),
                CurrentBuildMilestoneId = milestone_id,
                NewBuildMilestoneId = milestone_id + 1,
            };
    }
}
