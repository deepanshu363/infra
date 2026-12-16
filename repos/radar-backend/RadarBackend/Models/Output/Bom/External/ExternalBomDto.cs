using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Bom;

namespace RadarBackend.Models.Output.Bom.External
{
    public class ExternalBomDto : Dto<int>
    {
        public string Name { get; set; }
        public int BuildRecordID { get; set; }
        public string BuildNumber { get; set; }
        public string BuildMilestone { get; set; }
        public string BuildSystem { get; set; }
        public string BuildDate { get; set; }
        public string BuildScriptScmSHA { get; set; }
        public IEnumerable<string> SourceCodeScmSHA { get; set; }
        public List<ExternalBomDependencyDto> Dependencies { get; set; }

        public override int Identity() => BuildRecordID;

        public static ExternalBomDto Create(
            string product,
            BuildRecord build,
            string milestone,
            Entities.Bom bom,
            IEnumerable<FlatCodeExport> exports
        ) =>
            new ExternalBomDto
            {
                Name = product,
                BuildRecordID = build.BuildRecordId,
                BuildNumber = build.BuildNumber + (build.PackageNumber != null ? "." + build.PackageNumber : ""),
                BuildMilestone = milestone,
                BuildSystem = bom.BuildSystem,
                BuildDate = build.TimeStamp,
                BuildScriptScmSHA = exports
                    .SingleOrDefault(export => export.CodeExport.BomType.ToLower() == "build")
                    ?.SourceCode?.ScmCommit,
                SourceCodeScmSHA = exports
                    .Where(export => export.CodeExport.BomType.ToLower() == "scm")
                    .Select(export => export.SourceCode.ScmCommit),
                Dependencies = new List<ExternalBomDependencyDto>(),
            };
    }
}
