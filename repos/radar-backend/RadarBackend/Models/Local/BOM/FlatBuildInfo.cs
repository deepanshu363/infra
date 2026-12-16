using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.BOM.Graph.Groups;

namespace RadarBackend.Models.Local.Bom
{
    public class FlatBuildInfo
    {
        public required BuildRecord BuildRecord { get; set; }
        public required BuildMilestone BuildMilestone { get; set; }
        public required Product Product { get; set; }
        public required ComponentConfig Config { get; set; }
        public required Component Component { get; set; }
        public GraphGroup Group { get; set; }
    }
}
