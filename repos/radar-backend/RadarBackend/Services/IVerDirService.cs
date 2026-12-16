using RadarBackend.Models.Entities;
using RadarBackend.Models.Output.Verdir;

namespace RadarBackend.Services
{
    public interface IVerDirService
    {
        bool VerdirResultsExist(int buildRecordId);
        void SaveVerdirResult(VerDirResult dbRecord);
        IEnumerable<VerdirResultDto> GetVerdirResults(int buildRecordId);
    }
}
