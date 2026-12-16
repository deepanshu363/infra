using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Local.Membership
{
    public class FlatGroup
    {
        public Group Group { get; set; }
        public IEnumerable<User> Users { get; set; }
        public IEnumerable<string> Permissions { get; set; }
    }
}
