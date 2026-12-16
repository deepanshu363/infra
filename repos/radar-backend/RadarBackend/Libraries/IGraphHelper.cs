using RadarBackend.Models.Local.Bom.Graph;

namespace RadarBackend.Libraries
{
    public interface IGraphHelper
    {
        DependencyGraph GetDependencyGraph(int buildRecordId, int maxDepth);
    }
}
