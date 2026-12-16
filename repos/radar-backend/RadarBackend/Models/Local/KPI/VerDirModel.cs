using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.KPI
{
    /// <summary>
    /// Represents a VerDir result
    /// </summary>
    public class VerDirModel
    {
        /// <summary>
        /// The build record id
        /// </summary>
        public required int BuildRecordID { get; set; }

        /// <summary>
        /// The build number this result relates to
        /// </summary>
        public required int BuildNumber { get; set; }

        /// <summary>
        /// The number of files that were analyzed
        /// </summary>
        public required int FilesAnalyzed { get; set; }

        /// <summary>
        /// The number failures
        /// </summary>
        public required int FailureCount { get; set; }

        /// <summary>
        /// The overall status of the VerDir scan, i.e. Pass or Fail
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string Status { get; set; }

        /// <summary>
        /// A list of the failed files and the actual errors
        /// </summary>
        public required VerDirFailureModel[] FailureList { get; set; }
    }
}
