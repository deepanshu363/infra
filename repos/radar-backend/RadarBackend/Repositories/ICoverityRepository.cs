using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.KPI;

namespace RadarBackend.Repositories
{
    public interface ICoverityRepository
    {
        void SaveCoverityResult(CoverityResult dbRecord);
        IEnumerable<FlatCoverityFailure> GetCoverityResults(int buildRecordId);
        bool CoverityResultsExist(int buildRecordId, string buildTarget);
        int? GetFailureCount(int buildRecordId);
    }
}
