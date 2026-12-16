using RadarBackend.Models.Local.KPI;
using RadarBackend.Models.Output.Protex;

namespace RadarBackend.Services
{
    public interface IProtexService
    {
        void SaveProtexResult(ProtexModel dbRecord);
        IEnumerable<ProtexResultDto> GetProtexResults(int buildRecordId);
    }
}
