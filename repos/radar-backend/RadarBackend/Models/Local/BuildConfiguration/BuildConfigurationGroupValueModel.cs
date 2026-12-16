using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.BuildConfiguration
{
    public class BuildConfigurationGroupValueModel
    {
        [Required(AllowEmptyStrings = false)]
        public required string Key { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string Group { get; set; }
    }
}
