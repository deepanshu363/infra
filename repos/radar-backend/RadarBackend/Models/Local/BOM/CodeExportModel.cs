using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Bom
{
    /// <summary>
    /// Represents a Code Export
    /// </summary>
    public class CodeExportModel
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
        /// The source control type, e.g. SVN, GIT
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string ScmType { get; set; }

        /// <summary>
        /// The source control version
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string ScmVersion { get; set; }

        /// <summary>
        /// The source control commit ID
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string ScmCommit { get; set; }

        /// <summary>
        /// The source control branch name
        /// </summary>
        public string? ScmBranch { get; set; }

        /// <summary>
        /// The source control credential used
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string Credential { get; set; }

        /// <summary>
        /// The name of the Artifactory Instance used for LFS
        /// </summary>
        public string? LfsArtifactoryInstance { get; set; }

        /// <summary>
        /// The LFS repository name
        /// </summary>
        public string? LfsRepository { get; set; }

        /// <summary>
        /// The source control URL
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string ScmUrl { get; set; }
    }
}
