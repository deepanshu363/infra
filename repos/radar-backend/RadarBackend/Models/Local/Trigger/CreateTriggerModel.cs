using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Trigger
{
    public class CreateTriggerModel
    {
        [Required(AllowEmptyStrings = false)]
        public required string Name { get; set; }
        public required int SourceMilestoneId { get; set; }
        public required int SourceConfigId { get; set; }
        public int? SourceComponentId { get; set; }
        public required int TargetJobId { get; set; }
        public string? TargetBranch { get; set; }
        public required IEnumerable<KeyValuePair<string, string>> Parameters { get; set; }
    }
}
