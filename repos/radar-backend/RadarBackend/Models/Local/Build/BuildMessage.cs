using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Build
{
    public class BuildMessage
    {
        [Required(AllowEmptyStrings = false)]
        [MaxLength(50, ErrorMessage = "Level is too long - 50 characters max.")]
        public required string Level { get; set; }

        [Required(AllowEmptyStrings = false)]
        [MaxLength(50, ErrorMessage = "Stage is too long - 50 characters max.")]
        public required string Stage { get; set; }

        [Required(AllowEmptyStrings = false)]
        [MaxLength(50, ErrorMessage = "Type is too long - 50 characters max.")]
        public required string Type { get; set; }

        [Required(AllowEmptyStrings = false)]
        [MaxLength(200, ErrorMessage = "Service is too long - 200 characters max.")]
        public required string Service { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string Message { get; set; }
    }
}
