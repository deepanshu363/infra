using RadarBackend.Models.Entities;

namespace RadarBackend.Repositories
{
    public interface IProvisioningRepository
    {
        void Activate(int serverId);
        Server? GetServer(int id);
        string GetServerStatus(int id);
        void UpdateServerStatus(int id, string ip, string vmName, string status);
        void UpdateProvisioningLog(ServerLogging Data);
        void DeleteServer(int id);
        int CreateServer(Server server);
        IEnumerable<string> GetActiveVMs();
        DateTime? GetServerCreationTime(int buildRecordId);
    }
}
