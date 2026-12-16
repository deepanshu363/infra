using Provisioner.Models.Operations;
using Renci.SshNet;

namespace Provisioner.Libraries
{
    public interface ISsh
    {
        Task<string> ExecuteAsync(string ip, string command);
        Task UploadAsync(string ip, MachineConfigureRequest model);
    }
}
