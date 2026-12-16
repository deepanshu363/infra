using System.ComponentModel.DataAnnotations;
using RadarBackend.Models.Local.Artifact;

namespace RadarBackend.Models.Local.Build
{
    public class CreateBuildRecordModel
    {
        [Required(AllowEmptyStrings = false)]
        public required string ProductName { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string ComponentName { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string ComponentVersion { get; set; }
        public required int BuildNumber { get; set; }
        public int? PackageNumber { get; set; }
        public string? Branch { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string BuildMilestone { get; set; }
        public IEnumerable<BuildMilestoneModel>? BuildMilestoneHistory { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string BuildUrl { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string BuildResult { get; set; }
        public string? Type { get; set; }
        public string? BuildSystemJobName { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string BuildSystemName { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string BuildSystemVersion { get; set; }
        public bool BOMLocked { get; set; }
        public required int OriginalIdentifier { get; set; }
        public BuildArtifactArtifactoryModel? BuildArtifactArtifactory { get; set; }
        public BuildArtifactFileshareModel? BuildArtifactFileshare { get; set; }
    }
}
