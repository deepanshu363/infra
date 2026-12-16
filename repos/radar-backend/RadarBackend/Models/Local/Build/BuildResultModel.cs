using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Build
{
    /// <summary>
    /// Represents the final build result
    /// </summary>
    public class BuildResultModel
    {
        /// <summary>
        /// The ID of the build this result relates to
        /// </summary>
        public required int BuildRecordID { get; set; }

        /// <summary>
        /// The result of the build
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string BuildResult { get; set; }
    }
}
