using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Output.Docker
{
    public class DockerImageDto : Dto<int>
    {
        public int Id { get; set; }
        public string? ProductName { get; set; }
        public int? ProductId { get; set; }
        public required string Image { get; set; }
        public bool Is64Bit { get; set; }
        public required string Labels { get; set; }
        public required string NodeKey { get; set; }
        public required string NodeName { get; set; }

        public override int Identity() => Id;

        public static DockerImageDto Create(DockerImage d, DockerNode n, Product? p) =>
            new DockerImageDto
            {
                Id = d.Id,
                ProductName = p?.ProductShortName,
                ProductId = p?.ProductId,
                Image = d.Image,
                Is64Bit = d.Is64Bit,
                NodeKey = n.Key,
                NodeName = n.Name,
                Labels = string.Empty,
            };
    }
}
