using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Build
{
    /// <summary>
    /// Represents a BuildMilestone
    /// </summary>
    public class BuildMilestoneData
    {
        /// <summary>
        /// The ID of the build to which this milestone relates
        /// </summary>
        public required int BuildRecordID { get; set; }

        /// <summary>
        /// The build miletones to set this build to
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string BuildMilestone { get; set; }

        /// <summary>
        /// The comment on the build milestone
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string Comment { get; set; }

        /// <summary>
        /// Whether to create a Github tag on the build milestone
        /// </summary>
        public bool TagGithub { get; set; }

        /// <summary>
        /// The custom tag
        /// </summary>
        public string? CustomTag { get; set; }
    }
}
