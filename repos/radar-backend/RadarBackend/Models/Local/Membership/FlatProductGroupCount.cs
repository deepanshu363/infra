using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Local.Membership
{
    public class FlatProductGroupCount
    {
        public required ProductGroup Group { get; set; }
        public int Permissions { get; set; }
    }
}
