namespace RadarBackend.Models.Local.Bom.Graph
{
    /// <summary>
    /// The dependency graph
    /// </summary>
    public class DependencyGraph
    {
        /// <summary>
        /// The depth of recursion that was reached
        /// while traversing the dependencies
        /// </summary>
        public int depth { get; set; }

        /// <summary>
        /// The list of nodes
        /// </summary>
        public Node[] nodes { get; set; }

        /// <summary>
        /// The list of edges. For example: [[1, 2], [2, 3]]
        /// This means draw an arrow from node with id 1 to node with id 2 and
        /// another arrow from node with id 2 to node with id 3.
        /// </summary>
        public int[][] edges { get; set; }

        /// <summary>
        /// A unique list of groups used by the nodes.
        /// </summary>
        public string[] groups { get; set; }

        /// <summary>
        /// A dictionary of node id to tooltip string.
        /// The tooltip contains information about the build.
        /// </summary>
        public Dictionary<int, string> tooltips { get; set; }

        /// <summary>
        /// A dictionary of node id to URL.
        /// The URL will be opened in a browser when the node is clicked.
        /// </summary>
        public Dictionary<int, string> urls { get; set; }

        /// <summary>
        /// The legend contains the list of groups and their colors.
        /// </summary>
        public LegendEntry[] legend { get; set; }

        /// <summary>
        /// Merges another dependency graph with this one and returns the result
        /// </summary>
        /// <param name="other">The othe graph to merge with this</param>
        /// <returns>The merged graph</returns>
        public DependencyGraph Merge(DependencyGraph other) =>
            new DependencyGraph
            {
                depth = Math.Max(depth, other.depth),
                nodes = nodes.Concat(other.nodes).ToArray(),
                edges = edges.Concat(other.edges).ToArray(),
                groups = groups.Concat(other.groups).ToArray(),
                tooltips = tooltips.Concat(other.tooltips).ToDictionary(kvp => kvp.Key, kvp => kvp.Value),
                urls = urls.Concat(other.urls).ToDictionary(kvp => kvp.Key, kvp => kvp.Value),
                legend = legend.Concat(other.legend).ToArray(),
            };
    }
}
