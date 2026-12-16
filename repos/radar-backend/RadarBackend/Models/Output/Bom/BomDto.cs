using RadarBackend.Configuration;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Bom;

namespace RadarBackend.Models.Output.Bom
{
    public class BomDto : Dto<int>
    {
        public int BuildRecordID { get; set; }
        public string BomType { get; set; }
        public string BuildSystem { get; set; }
        public string BuildSystemVersion { get; set; }
        public string AntiVirusDatVer { get; set; }
        public int? EcmMockMasterRecordId { get; set; }
        public IEnumerable<string> WhitelistingExclusions { get; set; }
        public IEnumerable<CodeExportDto> CodeExports { get; set; }
        public IEnumerable<EcmDependencyDto> EcmDependencies { get; set; }
        public IEnumerable<OrbitDependencyDto> OrbitDependencies { get; set; }
        public IEnumerable<SymbolTransactionDto> SymbolTransactions { get; set; }

        public override int Identity() => BuildRecordID;

        public static BomDto Create(
            Entities.Bom bom,
            IEnumerable<FlatCodeExport> exports,
            IEnumerable<EcmDependency> ecm,
            IEnumerable<FlatOrbitDependency> orbit,
            IEnumerable<SymbolTransaction> symbolTransactions,
            IRadarConfiguration radarConfiguration,
            IEcmConfiguration ecmConfiguration,
            IEnumerable<string> whitelistExclusions
        ) =>
            new BomDto
            {
                BuildRecordID = bom.BuildRecordId,
                BomType = bom.BomType,
                BuildSystem = bom.BuildSystem,
                BuildSystemVersion = bom.BuildSystemVersion,
                AntiVirusDatVer = bom.AntiVirusDatVer,
                EcmMockMasterRecordId = bom.EcmMockMasterRecordId,
                WhitelistingExclusions = whitelistExclusions,
                EcmDependencies = ecm.Select(d => EcmDependencyDto.Create(d, ecmConfiguration.Url)),
                OrbitDependencies = orbit.Select(d => OrbitDependencyDto.Create(d, radarConfiguration.RadarClientUrl)),
                CodeExports = exports.Select(e =>
                    CodeExportDto.Create(e.CodeExport, e.GithubInstance, e.SourceCode, e.ArtifactoryInstance)
                ),
                SymbolTransactions = symbolTransactions.Select(SymbolTransactionDto.Create),
            };
    }
}
