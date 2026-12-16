using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Local.Membership
{
    public class FlatProductGroup
    {
        public ProductGroup Group { get; set; }
        public IEnumerable<string> Permissions { get; set; }
    }
}
