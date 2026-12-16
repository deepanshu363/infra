using RadarBackend.Models.Entities;
using RadarBackend.Models.Output.Build;

namespace RadarBackend.Models.Output.Bom
{
    public class EcmDependencyDto : Dto<string>
    {
        public string BomType { get; set; }
        public string EcmMasterId { get; set; }
        public string EcmProjectName { get; set; }
        public int EcmBuildNumber { get; set; }
        public int? EcmPackageNumber { get; set; }
        public string EcmVersion { get; set; }
        public DateTime TimeStamp { get; set; }
        public string Link { get; set; }

        public override string Identity() => EcmMasterId;

        public static EcmDependencyDto Create(EcmDependency ed, string ecmUrl) =>
            new EcmDependencyDto
            {
                BomType = ed.BomType,
                EcmMasterId = ed.EcmMasterId,
                EcmProjectName = ed.EcmProjectName,
                EcmBuildNumber = ed.EcmBuildNumber,
                EcmPackageNumber = ed.EcmPackageNumber,
                EcmVersion = ed.EcmVersion,
                TimeStamp = ed.TimeStamp,
                Link = TrellixUrl.ForEcm(ed.EcmMasterId, ecmUrl),
            };
    }
}
