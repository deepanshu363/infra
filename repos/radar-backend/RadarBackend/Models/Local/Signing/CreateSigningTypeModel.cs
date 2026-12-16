using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Signing
{
    public class CreateSigningTypeModel
    {
        [Required(AllowEmptyStrings = false)]
        public required string Name { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string Description { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string HostedOn { get; set; }
        public required bool FileDifference { get; set; }
        public required int ServiceId { get; set; }
    }
}
