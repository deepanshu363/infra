using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Local.Membership
{
    public class FlatProductUser
    {
        public ProductGroup Group { get; set; }
        public User User { get; set; }
    }
}
