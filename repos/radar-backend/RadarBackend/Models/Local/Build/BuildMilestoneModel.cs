using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Build
{
    public class BuildMilestoneModel
    {
        [Required(AllowEmptyStrings = false)]
        public required string BuildMilestone { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string Comment { get; set; }
        public required DateTime Timestamp { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string Username { get; set; }
    }
}
