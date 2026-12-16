using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Bom
{
    /// <summary>
    /// Represents an Orbit build dependency
    /// </summary>
    public class OrbitDependencyModel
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
        /// The build record ID of the dependent build
        /// </summary>
        public required int DependencyBuildRecordId { get; set; }
    }
}
