using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.KPI
{
    /// <summary>
    /// Represents results from Protex Scan
    /// </summary>
    public class ProtexModel
    {
        /// <summary>
        /// The ID of the project in the Radar system
        /// </summary>
        public required int BuildRecordId { get; set; }

        /// <summary>
        /// The number of files that were analyzed
        /// </summary>
        public required int FilesAnalyzed { get; set; }

        /// <summary>
        /// The number of files that were skipped
        /// </summary>
        public required int FilesSkipped { get; set; }

        /// <summary>
        /// The number of pendind ID
        /// </summary>
        public required int PendingID { get; set; }

        /// <summary>
        /// The number of no discoveries
        /// </summary>
        public required int NoDiscoveries { get; set; }

        /// <summary>
        /// The ID of the project in Protex Server
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string ProjectID { get; set; }

        /// <summary>
        /// The URL of this report in Protex
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string URL { get; set; }

        /// <summary>
        /// The name of the repository for which Protex Scan is done
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string RepoScanned { get; set; }

        /// <summary>
        /// Discovered Components of the repository for which Protex Scan is done
        /// </summary>
        public required int DiscoveredComponents { get; set; }

        /// <summary>
        /// Total components of the repository Protex Scan is done
        /// </summary>
        public required int TotalComponents { get; set; }

        /// <summary>
        /// Total Licenses of the repository for which Protex Scan is done
        /// </summary>
        public required int TotalLicenses { get; set; }

        /// <summary>
        /// Pending Review of the repository for which Protex Scan is done
        /// </summary>
        public required int PendingReview { get; set; }

        /// <summary>
        /// License Violations of the repository for which Protex Scan is done
        /// </summary>
        public required int LicenseViolations { get; set; }
    }
}
