using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Bom;
using RadarBackend.Models.Output.Build;

namespace RadarBackend.Models.Output.Bom.External
{
    public class ExternalBomDependencyDto : Dto<int>
    {
        public int Id { get; set; }
        public string Source { get; set; }
        public int? DependencyBuildRecordId { get; set; }
        public string Name { get; set; }
        public string Version { get; set; }
        public string BuildNumber { get; set; }
        public string BuildMilestone { get; set; }
        public string Link { get; set; }

        public override int Identity() => Id;

        public static ExternalBomDependencyDto CreateEcmDependency(EcmDependency dependency, string ecmUrl) =>
            new ExternalBomDependencyDto
            {
                Id = dependency.EcmDependencyId,
                Source = "Ecm",
                Name = dependency.EcmProjectName,
                Version = dependency.EcmVersion,
                BuildNumber = dependency.EcmBuildNumber.ToString(),
                Link = TrellixUrl.ForEcm(dependency.EcmMasterId, ecmUrl),
            };

        public static ExternalBomDependencyDto CreateOrbitDependency(FlatOrbitDependency dependency, string radarClientUrl) =>
            new ExternalBomDependencyDto
            {
                Id = dependency.OrbitDependency.OrbitDependencyId,
                Source = dependency.Bom.BuildSystem,
                DependencyBuildRecordId = dependency.OrbitDependency.DependencyBuildRecordId,
                Name = dependency.Config.LongName,
                Version = dependency.Component.ComponentVersion,
                BuildNumber =
                    dependency.BuildRecord.BuildNumber
                    + (dependency.BuildRecord.PackageNumber != null ? "." + dependency.BuildRecord.PackageNumber : ""),
                BuildMilestone = dependency.BuildMilestone.BuildMilestoneName,
                Link = TrellixUrl.ForRadar(
                    radarClientUrl,
                    dependency.Product,
                    dependency.Config,
                    dependency.Component,
                    dependency.BuildRecord
                ),
            };
    }
}
