using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Coverage;
using RadarBackend.Models.Local.KPI;

namespace RadarBackend.Repositories
{
    public interface ICodeCoverageRepository
    {
        void SaveCodeCoverageResult(CodeCoverageModel results, int toolId);
        IEnumerable<FlatCodeCoverageResult> GetCodeCoverageResults(int buildRecordId);
        CodeCoverageTool? GetCodeCoverageTool(string name);
    }
}
