using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Local.Docker
{
    public class FlatDockerImage
    {
        public required DockerImage DockerImage { get; set; }
        public required DockerNode DockerNode { get; set; }
        public required string DockerLabel { get; set; }
        public Product? Product { get; set; }
    }
}
