using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.KPI
{
    public class CodeCoverageModel
    {
        /// <summary>
        /// The ID of the build
        /// </summary>
        public required int BuildRecordID { get; set; }

        /// <summary>
        /// Function Coverage
        /// </summary>
        public required decimal FunctionCoverage { get; set; }

        /// <summary>
        /// Uncovered Functions
        /// </summary>
        public required int UncoveredFunctions { get; set; }

        /// <summary>
        /// Decision Coverage
        /// </summary>
        public required decimal DecisionCoverage { get; set; }

        /// <summary>
        /// Uncovered Decisions
        /// </summary>
        public int UncoveredDecision { get; set; }

        /// <summary>
        /// Coverage Type
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        [StringLength(100)]
        [RegularExpression("^[A-Z].*", ErrorMessage = "Coverage type must begin with an upper case letter")]
        public required string CoverageType { get; set; }

        /// <summary>
        /// Coverage Tool
        /// </summary>
        [StringLength(20)]
        [Required(AllowEmptyStrings = false)]
        public required string CoverageTool { get; set; }

        /// <summary>
        /// Coverage Tool Version
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        [StringLength(20)]
        public required string CoverageToolVersion { get; set; }

        /// <summary>
        /// URL
        /// </summary>
        [StringLength(1000)]
        public string? URL { get; set; }
    }
}
