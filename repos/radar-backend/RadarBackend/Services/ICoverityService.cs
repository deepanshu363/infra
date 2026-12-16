using RadarBackend.Models.Entities;
using RadarBackend.Models.Output.Coverity;

namespace RadarBackend.Services
{
    public interface ICoverityService
    {
        bool CoverityResultsExist(int buildRecordId, string buildTarget);
        void SaveCoverityResult(CoverityResult result);
        IEnumerable<CoverityResultDto> GetCoverityResults(int buildRecordId);
    }
}
