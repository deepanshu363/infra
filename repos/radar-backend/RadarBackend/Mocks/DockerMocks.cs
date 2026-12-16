using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Docker;
using RadarBackend.Models.Output.Docker;

namespace RadarBackend.Mocks
{
    public class DockerMocks
    {
        public static UpdateDockerImageModel GetRequest(int id = 2901, string? product_name = null) =>
            new UpdateDockerImageModel
            {
                Id = id,
                ProductName = product_name,
                Image = "test image",
                Labels = "test_label_1 test_label_2",
                NodeKey = "test node key",
                Is64Bit = true,
            };

        public static DockerNode GetNode(int id = 3001) =>
            new DockerNode
            {
                Id = id,
                Key = $"docker image node key {id}",
                Name = $"docker image node name {id}",
                Description = $"docker image node description {id}",
            };

        public static IEnumerable<DockerNode> GetNodes() => [GetNode(3001), GetNode(3002)];

        public static IEnumerable<DockerNodeDto> GetNodeDtos() =>
            [DockerNodeDto.Create(GetNode(3001)), DockerNodeDto.Create(GetNode(3002))];

        public static DockerImage GetImage(int id = 2901) =>
            new DockerImage
            {
                Id = id,
                ProductId = null,
                Image = $"test docker image {id}",
                Is64Bit = true,
                CreatedBy = 1401,
                UpdatedBy = 1401,
                NodeNavigation = GetNode(),
            };

        public static FlatDockerImage GetFlatImage(int id = 2901, string label = "test_label_1") =>
            new FlatDockerImage
            {
                DockerImage = GetImage(id),
                DockerNode = GetNode(id),
                DockerLabel = label,
                Product = null,
            };

        public static IEnumerable<FlatDockerImage> GetFlatImages() =>
            [GetFlatImage(2901, "test_label_1"), GetFlatImage(2901, "test_label_2")];

        public static DockerImageDto GetImageDto(int id = 2901, string labels = "test_label_1 test_label_2", int? product_id = null)
        {
            var image = GetFlatImage(id, labels);
            var dto = DockerImageDto.Create(image.DockerImage, image.DockerNode, null);
            dto.ProductId = product_id;
            dto.Labels = labels;
            return dto;
        }

        public static IEnumerable<DockerImageDto> GetImageDtos() => [GetImageDto(2901, "test_label_1 test_label_2")];

        public static string GetLongString() =>
            string.Concat(Enumerable.Repeat("This is very long string with more than 255 characters.", 6));
    }
}
