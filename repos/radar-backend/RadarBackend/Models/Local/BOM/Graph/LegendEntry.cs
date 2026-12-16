namespace RadarBackend.Models.Local.Bom.Graph
{
    /// <summary>
    /// An entry for the dependency graph legend
    /// </summary>
    public class LegendEntry
    {
        /// <summary>
        /// The name of the group
        /// </summary>
        public string group { get; set; }

        /// <summary>
        /// The CSS color of the group
        /// </summary>
        public string color { get; set; }
    }
}
