using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Taxonomy
{
    public class UpdateComponentModel : CreateComponentModel
    {
        public required int id { get; set; }
    }
}
