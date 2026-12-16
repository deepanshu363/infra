using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Taxonomy
{
    public class UpdateComponentVersionModel
    {
        public required int id { get; set; }
        public required bool active { get; set; }
        public int? NextBuildNumber { get; set; }
    }
}
