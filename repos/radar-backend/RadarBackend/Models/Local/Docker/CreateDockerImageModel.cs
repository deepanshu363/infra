using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Docker
{
    public class CreateDockerImageModel
    {
        public string? ProductName { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string Image { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string Labels { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string NodeKey { get; set; }
        public required bool Is64Bit { get; set; }
    }
}
