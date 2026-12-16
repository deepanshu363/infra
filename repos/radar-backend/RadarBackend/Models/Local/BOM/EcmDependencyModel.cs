using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Bom
{
    /// <summary>
    /// Represents an ECM build dependency
    /// </summary>
    public class EcmDependencyModel
    {
        /// <summary>
        /// The build record ID to associate this record with
        /// </summary>
        public required int BuildRecordId { get; set; }

        /// <summary>
        /// The Bom Type
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string BomType { get; set; }

        /// <summary>
        /// The master record ID in ECM
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string EcmMasterId { get; set; }

        /// <summary>
        /// The project name in ECM
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string EcmProjectName { get; set; }

        /// <summary>
        /// The build number in ECM
        /// </summary>
        public required int EcmBuildNumber { get; set; }

        /// <summary>
        /// The package number (if relevant) in ECM.
        /// Can be empty
        /// </summary>
        public int EcmPackageNumber { get; set; }

        /// <summary>
        /// The version of ECM at build time
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string EcmVersion { get; set; }
    }
}
