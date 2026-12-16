using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Build
{
    /// <summary>
    /// Used to create a build record
    /// </summary>
    public class BuildRecordModel
    {
        /// <summary>
        /// The name of the Product to which this build belongs
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string Product { get; set; }

        /// <summary>
        /// The name of the Component to which this build belongs
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string Component { get; set; }

        /// <summary>
        /// The version of the Component to which this build belongs
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string ComponentVersion { get; set; }

        /// <summary>
        /// The build number
        /// </summary>
        public int? BuildNumber { get; set; }

        /// <summary>
        /// The current milestone of the build
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string BuildMilestone { get; set; }

        /// <summary>
        /// The branch from which the pipeline was loaded
        /// </summary>
        public string? Branch { get; set; }

        /// <summary>
        /// The URL to the build in Jenkins
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string URL { get; set; }

        /// <summary>
        /// Information about the user who kicked off the build
        /// </summary>
        [StringLength(100)]
        public string? UserInfo { get; set; }

        /// <summary>
        /// The kick off comment
        /// </summary>
        [StringLength(250)]
        public string? KickOffComment { get; set; }

        /// <summary>
        /// The bugtracking project name
        /// </summary>
        [StringLength(500)]
        public string? BugTrackingProjectName { get; set; }

        /// <summary>
        /// The bugtracking project version
        /// </summary>
        [StringLength(500)]
        public string? BugTrackingProjectVersion { get; set; }

        /// <summary>
        /// The bugtracking components
        /// </summary>
        [StringLength(1500)]
        public string? BugTrackingComponents { get; set; }

        /// <summary>
        /// The build type eg. Build/Package/BuildAndPackage. Defaults to "Default"
        /// </summary>
        [StringLength(100)]
        public string? Type { get; set; }

        /// <summary>
        /// Package number if packaging
        /// </summary>
        public int? PackageNumber { get; set; }

        /// <summary>
        /// Optional in case the packaging is done for a specific build number
        /// </summary>
        public int? PackageToBuildNumber { get; set; }

        /// <summary>
        /// Optional in case the packaging is done for a specific latest build milestone
        /// </summary>
        [StringLength(500)]
        public string? PackageToLatestBuildMilestone { get; set; }

        /// <summary>
        /// Optional in case the job is packaging. Defaults to "N/A"
        /// </summary>
        [StringLength(500)]
        public string? PackageType { get; set; }

        /// <summary>
        /// The build system number (eg. Jenkins build number 539)
        /// </summary>
        public required int BuildSystemNumber { get; set; }

        /// <summary>
        /// The build system job name (eg. Jenkins job name Test_Job)
        /// </summary>
        [StringLength(255)]
        public string? BuildSystemJobName { get; set; }

        /// <summary>
        /// The UserID who created the build
        /// </summary>
        public int CreatedBy { get; set; }

        /// <summary>
        /// The UserID who last updated the build
        /// </summary>
        public int UpdatedBy { get; set; }

        /// <summary>
        /// The Build GUID
        /// </summary>
        [StringLength(36)]
        public string? GUID { get; set; }

        public Dictionary<string, object>? Parameters { get; set; }
    }
}
