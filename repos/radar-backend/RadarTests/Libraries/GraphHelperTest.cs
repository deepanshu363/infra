using NSubstitute;
using RadarBackend.Libraries;
using RadarBackend.Libraries.impl;
using RadarBackend.Models.Local.Bom.Graph;

namespace RadarTests.Libraries
{
    public class GraphHelperTest
    {
        [Test]
        public void GetDependencyGraphTest()
        {
            var orbitGraphHelper = Substitute.For<IGraphHelper>();
            orbitGraphHelper
                .GetDependencyGraph(123, 5)
                .Returns(
                    new DependencyGraph
                    {
                        depth = 5,
                        edges = new[] { new int[] { 1, 2 } },
                        groups = new[] { "orbit build" },
                        legend = new[]
                        {
                            new LegendEntry { group = "orbit build", color = "red" },
                        },
                        nodes = new[]
                        {
                            new Node
                            {
                                color = "red",
                                group = "orbit build",
                                id = 1,
                                name = "build 1",
                            },
                            new Node
                            {
                                color = "red",
                                group = "orbit build",
                                id = 2,
                                name = "build 2",
                            },
                        },
                        tooltips = new Dictionary<int, string> { { 1, "tooltip 1" }, { 2, "tooltip 2" } },
                        urls = new Dictionary<int, string> { { 1, "url 1" }, { 2, "url 2" } },
                    }
                );
            var ecmGraphHelper = Substitute.For<IGraphHelper>();
            ecmGraphHelper
                .GetDependencyGraph(123, 5)
                .Returns(
                    new DependencyGraph
                    {
                        depth = 0,
                        edges = new[] { new int[] { 1, 3 } },
                        groups = new[] { "ecm build" },
                        legend = new[]
                        {
                            new LegendEntry { group = "ecm build", color = "blue" },
                        },
                        nodes = new[]
                        {
                            new Node
                            {
                                color = "blue",
                                group = "ecm build",
                                id = 3,
                                name = "build 3",
                            },
                        },
                        tooltips = new Dictionary<int, string> { { 3, "tooltip 3" } },
                        urls = new Dictionary<int, string> { { 3, "url 3" } },
                    }
                );
            var helper = new GraphHelper(orbitGraphHelper, ecmGraphHelper);
            var actual = helper.GetDependencyGraph(123, 5);
            var expected = new DependencyGraph
            {
                depth = 5,
                edges = new[] { new int[] { 1, 2 }, new int[] { 1, 3 } },
                groups = new[] { "orbit build", "ecm build" },
                legend = new[]
                {
                    new LegendEntry { group = "orbit build", color = "red" },
                    new LegendEntry { group = "ecm build", color = "blue" },
                },
                nodes = new[]
                {
                    new Node
                    {
                        color = "red",
                        group = "orbit build",
                        id = 1,
                        name = "build 1",
                    },
                    new Node
                    {
                        color = "red",
                        group = "orbit build",
                        id = 2,
                        name = "build 2",
                    },
                    new Node
                    {
                        color = "blue",
                        group = "ecm build",
                        id = 3,
                        name = "build 3",
                    },
                },
                tooltips = new Dictionary<int, string>
                {
                    { 1, "tooltip 1" },
                    { 2, "tooltip 2" },
                    { 3, "tooltip 3" },
                },
                urls = new Dictionary<int, string>
                {
                    { 1, "url 1" },
                    { 2, "url 2" },
                    { 3, "url 3" },
                },
            };
            JsonAssert.AreEqual(expected, actual);
        }
    }
}
