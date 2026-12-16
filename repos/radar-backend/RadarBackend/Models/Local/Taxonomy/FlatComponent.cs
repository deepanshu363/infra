using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Local.Taxonomy
{
    public class FlatComponent
    {
        public required Entities.Component Component { get; set; }
        public required ComponentConfig Config { get; set; }
    }
}
