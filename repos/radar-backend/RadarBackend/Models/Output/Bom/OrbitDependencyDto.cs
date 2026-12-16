using RadarBackend.Models.Local.Bom;
using RadarBackend.Models.Output.Build;

namespace RadarBackend.Models.Output.Bom
{
    public class OrbitDependencyDto : Dto<int>
    {
        public string BomType { get; set; }
        public int DependencyBuildRecordId { get; set; }
        public string ComponentLongName { get; set; }
        public string ComponentVersion { get; set; }
        public string ProductLongName { get; set; }
        public string BuildNumber { get; set; }
        public string BuildMilestone { get; set; }
        public DateTime TimeStamp { get; set; }
        public string Link { get; set; }
        public string Type { get; set; }
        public IEnumerable<string> WhitelistExclusions { get; set; }

        public override int Identity() => DependencyBuildRecordId;

        public static OrbitDependencyDto Create(FlatOrbitDependency od, string radarClientUrl) =>
            new OrbitDependencyDto
            {
                BomType = od.Bom.BomType,
                DependencyBuildRecordId = od.BuildRecord.BuildRecordId,
                ComponentLongName = od.Config.LongName,
                ComponentVersion = od.Component.ComponentVersion,
                ProductLongName = od.Product.ProductLongName,
                BuildNumber = od.BuildRecord.BuildNumber + (od.BuildRecord.PackageNumber != null ? "." + od.BuildRecord.PackageNumber : ""),
                BuildMilestone = od.BuildMilestone.BuildMilestoneName,
                TimeStamp = od.OrbitDependency.TimeStamp,
                Link = TrellixUrl.ForRadar(radarClientUrl, od.Product, od.Config, od.Component, od.BuildRecord),
                Type = od.BuildRecord.Type,
                WhitelistExclusions = od.Config.WhitelistingExclusions.Select(c => c.Value),
            };
    }
}
