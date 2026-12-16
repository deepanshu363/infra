using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Docker
{
    public class UpdateDockerImageModel : CreateDockerImageModel
    {
        public required int Id { get; set; }
    }
}
