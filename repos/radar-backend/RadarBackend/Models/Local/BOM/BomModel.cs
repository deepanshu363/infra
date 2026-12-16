using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Bom
{
    /// <summary>
    /// Represents a Bill of Material for a build
    /// </summary>
    public class BomModel
    {
        /// <summary>
        /// The build record id to associate this record with
        /// </summary>
        public required int BuildRecordId { get; set; }

        /// <summary>
        /// The Bom Type
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string BomType { get; set; }

        /// <summary>
        /// The build system that built this record
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string BuildSystem { get; set; }

        /// <summary>
        /// The version of the build system
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string BuildSystemVersion { get; set; }
    }
}
