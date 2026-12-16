using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Provision
{
    public class ProvisionProductsModel
    {
        public required bool Active { get; set; }

        [MinLength(1)]
        public required int[] ProductIds { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string TemplateName { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string TemplateVersion { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string VMSize { get; set; }
    }
}
