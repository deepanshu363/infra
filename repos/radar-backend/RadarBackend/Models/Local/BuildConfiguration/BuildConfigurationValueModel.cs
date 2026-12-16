using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.BuildConfiguration
{
    public class BuildConfigurationValueModel
    {
        [Required(AllowEmptyStrings = false)]
        public required string Key { get; set; }
        public string? NewKey { get; set; }
        public string? Value { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string Description { get; set; }
    }
}
