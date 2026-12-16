using RadarBackend.Models.Local.Bom.Graph;

namespace RadarBackend.Libraries.impl
{
    /// <summary>
    /// Generates the dependency graph for both orbit and ecm
    /// </summary>
    public class GraphHelper(IGraphHelper orbitGraphHelper, IGraphHelper ecmGraphHelper) : IGraphHelper
    {
        /// <summary>
        /// Generates the dependency graph for both orbit and ecm
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <param name="maxDepth">The maximum recursion depth</param>
        /// <returns>The dependency graph</returns>
        public DependencyGraph GetDependencyGraph(int buildRecordId, int maxDepth)
        {
            var orbitGraph = orbitGraphHelper.GetDependencyGraph(buildRecordId, maxDepth);
            var ecmGraph = ecmGraphHelper.GetDependencyGraph(buildRecordId, maxDepth);
            return orbitGraph.Merge(ecmGraph);
        }
    }
}
