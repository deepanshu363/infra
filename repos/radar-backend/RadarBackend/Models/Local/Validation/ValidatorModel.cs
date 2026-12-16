using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Local.Validation
{
    public class ValidatorModel
    {
        public required BuildRecord BuildRecord { get; set; }
        public int CurrentBuildMilestoneId { get; set; }
        public int NewBuildMilestoneId { get; set; }
    }
}
