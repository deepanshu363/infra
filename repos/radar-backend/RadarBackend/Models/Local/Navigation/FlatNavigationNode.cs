using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Local.Navigation
{
    /// <summary>
    /// A component that includes information about its parents
    /// </summary>
    public class FlatNavigationNode
    {
        public required Product Product { get; set; }
        public ComponentConfig? Component { get; set; }
        public Component? Version { get; set; }
        public bool Favorite { get; set; }
    }
}
