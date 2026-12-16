namespace RadarBackend.Models.Local.KPI
{
    public class CoverityDefectModel
    {
        /// <summary>
        /// Unique ID of this result in Coverity
        /// </summary>
        public required int Cid { get; set; }

        /// <summary>
        /// The Severity of the issue as classified by Coverity
        /// </summary>
        public required string Severity { get; set; }

        /// <summary>
        /// The Classification of the issue in Coverity
        /// </summary>
        public required string Classification { get; set; }

        /// <summary>
        /// Coverity Impact for this issue
        /// </summary>
        public required string Impact { get; set; }

        /// <summary>
        /// The File in which the issue resides
        /// </summary>
        public required string File { get; set; }

        /// <summary>
        /// Issue Category
        /// </summary>
        public required string Category { get; set; }

        /// <summary>
        /// Issue Type
        /// </summary>
        public required string Type { get; set; }
    }
}
