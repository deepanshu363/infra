using RadarBackend.Models.Local.QwietAi;
using RadarBackend.Models.Output.QwietAi;

namespace RadarBackend.Services
{
    public interface IQwietAiService
    {
        QwietAiScanDto CreateScan(QwietAiScanModel qwietScan);
        IEnumerable<QwietAiScanDto> GetScans(int buildRecordId);
    }
}
