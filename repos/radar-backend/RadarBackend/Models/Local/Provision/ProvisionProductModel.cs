using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Provision
{
    public class ProvisionProductModel
    {
        public required bool Active { get; set; }
        public required int ProductId { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string TemplateName { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string TemplateVersion { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string VMSize { get; set; }
    }
}
