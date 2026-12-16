using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.KPI;

namespace RadarBackend.Repositories
{
    public interface IProtexRepository
    {
        void SaveProtexResult(ProtexModel model);
        IEnumerable<ProtexResult> GetProtexResults(int buildRecordId);
        int GetProtexResultsCount(int buildRecordId);
    }
}
