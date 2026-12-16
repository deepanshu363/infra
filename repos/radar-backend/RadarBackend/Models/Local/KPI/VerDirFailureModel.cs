namespace RadarBackend.Models.Local.KPI
{
    /// <summary>
    /// Represents a failure within a VerDir result
    /// </summary>
    public class VerDirFailureModel
    {
        /// <summary>
        /// The file path/name
        /// </summary>
        public required string File { get; set; }

        /// <summary>
        /// A list of the errors relating to this file
        /// </summary>
        public required string[] Errors { get; set; }
    }
}
