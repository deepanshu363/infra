using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Taxonomy
{
    public class UpdateProductModel : CreateProductModel
    {
        public required int Id { get; set; }
        public bool User_warned { get; set; }
    }
}
