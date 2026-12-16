using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Provision
{
    public class ProvisioningLogModel
    {
        public required int Id { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string Operation { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string Message { get; set; }
    }
}
