using RadarBackend.Models.Local.Bom.Graph;
using RadarBackend.Models.Local.BOM.Graph.Groups;

namespace RadarBackend.Libraries.impl
{
    /// <summary>
    /// Base class with common function for generating the legend for other graph helpers
    /// </summary>
    public abstract class BaseGraphHelper : IGraphHelper
    {
        /// <summary>
        /// Generates the dependency graph
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <param name="maxDepth">The maximum recursion depth</param>
        /// <returns>The dependency graph</returns>
        public abstract DependencyGraph GetDependencyGraph(int buildRecordId, int maxDepth);

        /// <summary>
        /// Get the graph legend
        /// </summary>
        /// <param name="groups">The list of groups</param>
        /// <returns>The graph legend</returns>
        protected LegendEntry[] GetLegend(IEnumerable<GraphGroup> groups) =>
            groups.Select(group => new LegendEntry { group = group.GetName(), color = group.GetColor() }).ToArray();
    }
}
