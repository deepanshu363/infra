using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Build;

namespace RadarBackend.Mocks
{
    public class BuildNodeMocks
    {
        public static BuildNode GetNode(int id = 8201) => new BuildNode { Id = id, Name = $"test build node name {id}" };

        public static NodeModel GetModel(int id = 8201) =>
            new NodeModel
            {
                NodeId = id,
                BuildRecordID = 3401,
                NodeName = $"test build node name {id}",
            };
    }
}
