using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Local.Bom
{
    public class FlatCodeExport
    {
        public CodeExport CodeExport { get; set; }
        public GithubInstance GithubInstance { get; set; }
        public SourceCode SourceCode { get; set; }
        public ArtifactoryInstance ArtifactoryInstance { get; set; }
        public IEnumerable<QwietAiScan> QwietAiScans { get; set; }
    }
}
