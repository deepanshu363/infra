using System.Net;
using RadarBackend.Configuration;
using RadarBackend.Models.Local.Bom;
using RadarBackend.Models.Local.Bom.Graph;
using RadarBackend.Models.Local.BOM.Graph.Groups;
using RadarBackend.Models.Output.Build;
using RadarBackend.Repositories;

namespace RadarBackend.Libraries.impl
{
    /// <summary>
    /// Generates the dependency graph for orbit
    /// </summary>
    public class OrbitGraphHelper(IBomRepository repo, IRadarConfiguration radarConfiguration) : BaseGraphHelper
    {
        private int depth;

        /// <summary>
        /// Generates the dependency graph for orbit
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <param name="maxDepth">The maximum recursion depth</param>
        /// <returns>The dependency graph</returns>
        public override DependencyGraph GetDependencyGraph(int buildRecordId, int maxDepth)
        {
            var edges = GetEdges(buildRecordId, maxDepth);
            var ids = edges.SelectMany(edge => edge).Append(buildRecordId).Distinct().ToList();
            var builds = repo.GetBuildInfo(buildRecordId, ids).ToList();
            var groups = GetGroups(builds);
            return new DependencyGraph
            {
                depth = depth,
                edges = edges,
                groups = groups.Select(group => group.GetName()).ToArray(),
                nodes = GetNodes(builds),
                tooltips = GetTooltips(builds),
                urls = GetUrls(builds),
                legend = GetLegend(groups),
            };
        }

        /// <summary>
        /// Get the list of groups from the list of builds
        /// </summary>
        /// <param name="builds">The list of builds</param>
        /// <returns>The list of groups</returns>
        private IEnumerable<GraphGroup> GetGroups(IEnumerable<FlatBuildInfo> builds) =>
            builds.Select(build => build.Group).Distinct().ToList();

        /// <summary>
        /// Get the list of edges from the database
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <param name="maxDepth">The maximum recursion depth</param>
        /// <returns>The list of graph edges</returns>
        private int[][] GetEdges(int buildRecordId, int maxDepth)
        {
            var edges = new HashSet<Tuple<int, int>>();
            CollectEdges(edges, buildRecordId, maxDepth, 1);
            return edges.Select(x => new int[2] { x.Item1, x.Item2 }).ToArray();
        }

        /// <summary>
        /// Recursively collect edges from the database.
        /// </summary>
        /// <param name="edges">The list of edges</param>
        /// <param name="parent">The id of the parent node</param>
        /// <param name="maxDepth">The maximum recursion depth</param>
        /// <param name="currentDepth">The current recursion depth</param>
        private void CollectEdges(HashSet<Tuple<int, int>> edges, int parent, int maxDepth, int currentDepth)
        {
            if (currentDepth <= maxDepth)
            {
                var children = repo.GetDependencyIds(parent);
                foreach (var child in children)
                {
                    var dependency = new Tuple<int, int>(parent, child);
                    if (!edges.Contains(dependency))
                    {
                        if (currentDepth > depth)
                        {
                            depth = currentDepth;
                        }
                        edges.Add(dependency);
                        CollectEdges(edges, child, maxDepth, currentDepth + 1);
                    }
                }
            }
        }

        /// <summary>
        /// Get the list of graph node from the list of builds
        /// </summary>
        /// <param name="builds">The list of builds</param>
        /// <returns>The list of graph nodes</returns>
        private Node[] GetNodes(IEnumerable<FlatBuildInfo> builds) =>
            builds
                .Select(build => new Node
                {
                    id = build.BuildRecord.BuildRecordId,
                    name = build.Config.LongName + " " + build.Component.ComponentVersion,
                    group = build.Group.GetName(),
                    color = build.Group.GetColor(),
                })
                .ToArray();

        /// <summary>
        /// Get the tooltips from the list of builds
        /// </summary>
        /// <param name="builds">The list of builds</param>
        /// <returns>The tooltips</returns>
        private Dictionary<int, string> GetTooltips(IEnumerable<FlatBuildInfo> builds) =>
            builds.ToDictionary(
                build => build.BuildRecord.BuildRecordId,
                build =>
                    string.Join(
                        "<br />",
                        new List<string>
                        {
                            $"<b>Product:</b> {WebUtility.HtmlEncode(build.Product.ProductLongName)}",
                            $"<b>Component:</b> {WebUtility.HtmlEncode(build.Config.LongName)}",
                            $"<b>Version:</b> {WebUtility.HtmlEncode(build.Component.ComponentVersion)}",
                            $"<b>Build number:</b> {build.BuildRecord.BuildNumber}",
                            $"<b>Package number:</b> {build.BuildRecord.PackageNumber?.ToString() ?? "N/A"}",
                            $"<b>Build milestone:</b> {WebUtility.HtmlEncode(build.BuildMilestone.BuildMilestoneName)}",
                        }
                    )
            );

        /// <summary>
        /// Get the urls from the list of builds
        /// </summary>
        /// <param name="builds">The list of builds</param>
        /// <returns>The urls</returns>
        private Dictionary<int, string> GetUrls(IEnumerable<FlatBuildInfo> builds) =>
            builds.ToDictionary(
                build => build.BuildRecord.BuildRecordId,
                build =>
                    TrellixUrl.ForRadar(radarConfiguration.RadarClientUrl, build.Product, build.Config, build.Component, build.BuildRecord)
            );
    }
}
