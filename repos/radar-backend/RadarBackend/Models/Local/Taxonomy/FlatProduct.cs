using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Local.Taxonomy
{
    public class FlatProduct
    {
        public Product Product { get; set; }
        public Entities.Component Component { get; set; }
        public ComponentConfig ComponentConfig { get; set; }
        public string ServerIp { get; set; }
        public string ServerStatus { get; set; }
    }
}
