using System.Linq.Expressions;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Docker;

namespace RadarBackend.Repositories
{
    public interface IDockerImageRepository
    {
        IEnumerable<FlatDockerImage> GetImages(Expression<Func<FlatDockerImage, bool>> predicate);
        IEnumerable<FlatDockerImage> CreateImage(DockerImage image);
        IEnumerable<FlatDockerImage> UpdateImage(DockerImage image);
        DockerNode? GetNodeByKey(string nodeKey);
        DockerImage? GetImage(int id);
        string GetLabels(int imageId);
        int GetProductIdForImage(int id);
        void DeleteImage(int id);
        IEnumerable<DockerNode> GetNodes();
    }
}
