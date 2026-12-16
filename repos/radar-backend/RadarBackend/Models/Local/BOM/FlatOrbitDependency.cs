using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Local.Bom
{
    public class FlatOrbitDependency
    {
        public required OrbitDependency OrbitDependency { get; set; }
        public required BuildRecord BuildRecord { get; set; }
        public required Component Component { get; set; }
        public required ComponentConfig Config { get; set; }
        public required Product Product { get; set; }
        public required BuildMilestone BuildMilestone { get; set; }
        public required Entities.Bom Bom { get; set; }
    }
}
