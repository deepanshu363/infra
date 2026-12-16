using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Local.Membership
{
    public class FlatGroupCount
    {
        public required Group Group { get; set; }
        public int Users { get; set; }
        public int Permissions { get; set; }
    }
}
