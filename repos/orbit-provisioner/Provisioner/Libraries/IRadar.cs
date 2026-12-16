using System.Text.Json;

namespace Provisioner.Libraries
{
    public interface IRadar
    {
        Task<string> GetConfigValueAsync(string key);
        Task ReportErrorAsync(int id, string message, string operation);
        Task ReportSuccessAsync(int id, string status, string? ip, string operation);
    }
}
