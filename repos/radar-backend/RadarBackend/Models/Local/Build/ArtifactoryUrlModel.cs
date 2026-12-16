using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Build
{
    public class ArtifactoryUrlModel
    {
        /// <summary>
        /// The ID of the build to which this URL relates
        /// </summary>
        public required int BuildRecordID { get; set; }

        /// <summary>
        /// The artifacts URL to set for this build
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string ArtifactoryURL { get; set; }

        /// <summary>
        /// The artifacts root
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string ArtifactsRoot { get; set; }

        /// <summary>
        /// The Artifactory Build URL to set for this build
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string ArtifactoryBuildURL { get; set; }

        /// <summary>
        /// The name of the Artifactory instance
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string ArtifactoryInstanceName { get; set; }
    }
}
