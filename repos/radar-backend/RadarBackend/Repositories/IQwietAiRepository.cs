using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.QwietAi;

namespace RadarBackend.Repositories
{
    public interface IQwietAiRepository
    {
        QwietAiScan Create(QwietAiScan qwietScan);

        IEnumerable<FlatQwietAiScan> GetScans(int buildRecordId);
        int? GetScanCount(int buildRecordId);
    }
}
