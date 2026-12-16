using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Provision;
using RadarBackend.Models.Output.Servers;

namespace RadarBackend.Services
{
    public interface IProvisioningService
    {
        Task Activate(int serverId, int productId, string username);
        DateTime? GetServerCreationTime(int buildRecordId);
        Server GetServer(int id);
        string GetServerStatus(int id);
        void UpdateServerStatus(ProvisioningStatusModel? Data);
        IEnumerable<VMTemplate> GetVmTemplates();
        int CreateServer(Server server);
        IEnumerable<string> GetActiveVMs();
        void LogInfo(string operation, int? serverId, string message);
        void LogWarn(string operation, int? serverId, string message);
        void LogError(string operation, int? serverId, string message);
        Task<ServerDto> ProvisionServer(ProvisionProductModel model, string username);
        Task ReconfigureServer(int id, string username);
        Task RebootServer(int id, string username);
        Task DestroyServer(int id, string username);
    }
}
