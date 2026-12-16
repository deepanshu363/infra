using System.Linq.Expressions;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Docker;
using RadarBackend.Models.Output.Docker;

namespace RadarBackend.Services
{
    public interface IDockerImageService
    {
        IEnumerable<DockerImageDto> GetImages(Expression<Func<FlatDockerImage, bool>> predicate);
        DockerNode? GetNodeByKey(string nodeKey);
        DockerImageDto CreateImage(DockerImage dockerImage);
        DockerImageDto UpdateImage(DockerImage dockerImage);
        DockerImage? GetImage(int id);
        string GetLabels(int imageId);
        void DeleteImage(int id);
        IEnumerable<DockerNodeDto> GetNodes();
        string ValidateValues(CreateDockerImageModel image);
        void ValidateModel(CreateDockerImageModel image, DockerNode dockerNode, int productId);
        ICollection<DockerLabel> ParseLabels(CreateDockerImageModel image, int id);
        string NormalizeDockerImagePath(string image);
    }
}
