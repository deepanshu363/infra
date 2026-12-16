using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.KPI;

namespace RadarBackend.Repositories
{
    public interface IVerDirRepository
    {
        int? GetFailureCount(int buildRecordId);
        void SaveVerdirResult(VerDirResult dbRecord);
        IEnumerable<FlatVerdirFailure> GetVerdirResults(int buildRecordId);
        bool VerdirResultsExist(int buildRecordId);
    }
}
