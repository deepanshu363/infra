using RadarBackend.Models.Local.KPI;
using RadarBackend.Models.Output.Coverage;

namespace RadarBackend.Services
{
    public interface ICodeCoverageService
    {
        IEnumerable<CodeCoverageResultDto> GetCodeCoverageResults(int buildRecordId);
        void SaveCodeCoverageResult(CodeCoverageModel model);
    }
}
