using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Output.Docker
{
    public class DockerNodeDto : Dto<int>
    {
        public int DockerNodeId { get; set; }
        public required string Key { get; set; }
        public required string Name { get; set; }
        public required string Description { get; set; }

        public override int Identity() => DockerNodeId;

        public static DockerNodeDto Create(DockerNode d)
        {
            return new DockerNodeDto
            {
                DockerNodeId = d.Id,
                Key = d.Key,
                Name = d.Name,
                Description = d.Description,
            };
        }
    }
}
