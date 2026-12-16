using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Taxonomy
{
    public class CreateProductModel
    {
        [Required(AllowEmptyStrings = false)]
        public required string ShortName { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string LongName { get; set; }
    }
}
