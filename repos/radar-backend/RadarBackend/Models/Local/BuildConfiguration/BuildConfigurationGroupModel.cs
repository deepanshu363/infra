using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.BuildConfiguration
{
    public class BuildConfigurationGroupModel
    {
        [Required(AllowEmptyStrings = false)]
        public required string Name { get; set; }
        public string? NewName { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string Description { get; set; }
    }
}
