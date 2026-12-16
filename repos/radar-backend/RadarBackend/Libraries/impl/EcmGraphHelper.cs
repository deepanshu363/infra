using System.Net;
using RadarBackend.Configuration;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Bom.Graph;
using RadarBackend.Models.Local.BOM.Graph.Groups;
using RadarBackend.Models.Output.Build;
using RadarBackend.Repositories;

namespace RadarBackend.Libraries.impl
{
    /// <summary>
    /// Generates the dependency graph for ecm
    /// </summary>
    public class EcmGraphHelper(IBomRepository repo, IEcmConfiguration configuration) : BaseGraphHelper
    {
        /// <summary>
        /// Generates the dependency graph for ecm
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <param name="maxDepth">The maximum recursion depth</param>
        /// <returns>The dependency graph</returns>
        public override DependencyGraph GetDependencyGraph(int buildRecordId, int maxDepth)
        {
            var dependencies = repo.GetEcmDependenciesByBuildId(buildRecordId);
            var groups = GetGroups(dependencies);
            return new DependencyGraph
            {
                depth = 1,
                edges = GetEdges(buildRecordId, dependencies),
                groups = groups.Select(group => group.GetName()).ToArray(),
                nodes = GetNodes(dependencies),
                tooltips = GetTooltips(dependencies),
                urls = GetUrls(dependencies),
                legend = GetLegend(groups),
            };
        }

        /// <summary>
        /// Get the id of a graph group for a dependency
        /// </summary>
        /// <param name="dependency">The ecm dependency</param>
        /// <returns>The id of the group</returns>
        private GraphGroup GetGroup(EcmDependency dependency) =>
            dependency.EcmPackageNumber.HasValue ? GraphGroup.ECM_PACKAGE : GraphGroup.ECM_BUILD;

        /// <summary>
        /// Get the list of groups from the list of dependencies
        /// </summary>
        /// <param name="dependencies">The eCM dependencies</param>
        /// <returns>The list of groups</returns>
        private IEnumerable<GraphGroup> GetGroups(IEnumerable<EcmDependency> dependencies) =>
            dependencies.Select(GetGroup).Distinct().ToList();

        /// <summary>
        /// Get the list of edges from the list of dependencies
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <param name="dependencies">The eCM dependencies</param>
        /// <returns>The list of graph edges</returns>
        private int[][] GetEdges(int buildRecordId, IEnumerable<EcmDependency> dependencies) =>
            dependencies.Select(dependency => new int[] { buildRecordId, -dependency.EcmDependencyId }).ToArray();

        /// <summary>
        /// Get the list of graph node from the list of dependencies
        /// </summary>
        /// <param name="dependencies">The list of dependencies</param>
        /// <returns>The list of graph nodes</returns>
        private Node[] GetNodes(IEnumerable<EcmDependency> dependencies) =>
            dependencies
                .Select(dependency => new Node
                {
                    id = -dependency.EcmDependencyId,
                    name = dependency.EcmProjectName + " " + dependency.EcmVersion,
                    group = GetGroup(dependency).GetName(),
                    color = GetGroup(dependency).GetColor(),
                })
                .ToArray();

        /// <summary>
        /// Get the tooltips from the list of dependencies
        /// </summary>
        /// <param name="dependencies">The list of dependencies</param>
        /// <returns>The tooltips</returns>
        private Dictionary<int, string> GetTooltips(IEnumerable<EcmDependency> dependencies) =>
            dependencies.ToDictionary(
                dependency => -dependency.EcmDependencyId,
                dependency =>
                {
                    return string.Join(
                        "<br />",
                        new List<string>
                        {
                            $"<b>Project:</b> {WebUtility.HtmlEncode(dependency.EcmProjectName)}",
                            $"<b>Version:</b> {WebUtility.HtmlEncode(dependency.EcmVersion)}",
                            $"<b>Build number:</b> {dependency.EcmBuildNumber}",
                            $"<b>Package number:</b> {dependency.EcmPackageNumber?.ToString() ?? "N/A"}",
                        }
                    );
                }
            );

        /// <summary>
        /// Get the urls from the list of dependencies
        /// </summary>
        /// <param name="dependencies">The list of dependencies</param>
        /// <returns>The urls</returns>
        private Dictionary<int, string> GetUrls(IEnumerable<EcmDependency> dependencies) =>
            dependencies.ToDictionary(
                dependency => -dependency.EcmDependencyId,
                dependency => TrellixUrl.ForEcm(dependency.EcmMasterId, configuration.Url)
            );
    }
}
