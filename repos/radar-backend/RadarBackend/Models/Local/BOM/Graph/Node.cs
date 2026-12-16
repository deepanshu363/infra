namespace RadarBackend.Models.Local.Bom.Graph
{
    /// <summary>
    /// A node in the dependency graph
    /// </summary>
    public class Node
    {
        /// <summary>
        /// The id of the node.
        /// Positive numbers for orbit: build record id.
        /// Negative nmbers for ecm: ecm master id * -1.
        /// </summary>
        public int id { get; set; }

        /// <summary>
        /// The name of the node
        /// </summary>
        public string name { get; set; }

        /// <summary>
        /// The group the node belongs to. E.g.: "Orbit build", "eCM package", etc.
        /// </summary>
        public string group { get; set; }

        /// <summary>
        /// The CSS color of the node.
        /// This is the same color as specified for the same group in the legend.
        /// </summary>
        public string color { get; set; }
    }
}
