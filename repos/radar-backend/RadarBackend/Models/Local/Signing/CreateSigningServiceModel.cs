using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Signing
{
    public class CreateSigningServiceModel
    {
        [Required(AllowEmptyStrings = false)]
        public required string Name { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string Url { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string Description { get; set; }
        public required bool IsCloud { get; set; }
    }
}
