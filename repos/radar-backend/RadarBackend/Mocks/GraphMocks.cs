using RadarBackend.Models.Local.Bom.Graph;

namespace RadarBackend.Mocks
{
    public class GraphMocks
    {
        public static DependencyGraph GetGraph() => new DependencyGraph { depth = 999 };
    }
}
