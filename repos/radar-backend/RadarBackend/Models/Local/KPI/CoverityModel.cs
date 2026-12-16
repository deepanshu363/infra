using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.KPI
{
    /// <summary>
    /// Represents results from Coverity
    /// </summary>
    public class CoverityModel
    {
        /// <summary>
        /// The ID of the project in the Radar system
        /// </summary>
        public required int BuildRecordID { get; set; }

        /// <summary>
        /// The number of files that were analyzed
        /// </summary>
        public required int FilesAnalyzed { get; set; }

        /// <summary>
        /// The number of lines of code analyzed
        /// </summary>
        public required int TotalLOCAnalyzed { get; set; }

        /// <summary>
        /// The number of functions analyzed
        /// </summary>
        public required int FunctionsAnalyzed { get; set; }

        /// <summary>
        /// The number of paths analyzed
        /// </summary>
        public required int PathsAnalyzed { get; set; }

        /// <summary>
        /// The duration of the scan
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string Duration { get; set; }

        /// <summary>
        /// The URL of this report in Coverity
        /// </summary>
        [Required(AllowEmptyStrings = false)]
        public required string URL { get; set; }

        /// <summary>
        /// The number of new defects found
        /// </summary>
        public int NewDefectsFound { get; set; }

        /// <summary>
        /// Defects in Coverity with a status if 'new' or 'triaged'
        /// </summary>
        public required int OutstandingDefects { get; set; }

        /// <summary>
        /// The build target. E.g: "Release_x86", "64-bit", "noarch", etc...
        /// </summary>
        public string? BuildTarget { get; set; }

        /// <summary>
        /// A list of the defects in this scan
        /// </summary>
        public List<CoverityDefectModel>? DefectsList { get; set; }
    }
}
