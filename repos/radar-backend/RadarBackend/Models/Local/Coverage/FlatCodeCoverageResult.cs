using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Local.Coverage
{
    public class FlatCodeCoverageResult
    {
        public CodeCoverageResult Result { get; set; }
        public CodeCoverageTool Tool { get; set; }
    }
}
