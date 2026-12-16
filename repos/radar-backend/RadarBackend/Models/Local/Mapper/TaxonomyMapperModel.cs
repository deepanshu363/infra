using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Mapper
{
    public class TaxonomyMapperModel
    {
        [Required(AllowEmptyStrings = false)]
        public required string Product { get; set; }

        [Required(AllowEmptyStrings = false)]
        public required string Component { get; set; }
    }
}
