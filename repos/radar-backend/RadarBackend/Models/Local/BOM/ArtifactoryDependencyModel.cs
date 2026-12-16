using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Bom
{
    public class ArtifactoryDependencyModel
    {
        /// <summary>
        /// The build record ID
        /// </summary>
        public required int BuildRecordId { get; set; }

        /// <summary>
        /// The Artifactory instance name
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string ArtifactoryInstanceName { get; set; }

        /// <summary>
        /// The Artifactory root
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string Root { get; set; }

        /// <summary>
        /// A list of files
        /// </summary>
        [MinLength(1, ErrorMessage = "At least one file is required.")]
        public required List<string> Files { get; set; }
    }
}
