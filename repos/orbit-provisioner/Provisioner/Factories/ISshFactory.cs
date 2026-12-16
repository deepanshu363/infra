using Renci.SshNet;

namespace Provisioner.Factories
{
    public interface ISshFactory
    {
        Task<ISshClient> CreateSshClient(string ip);
        Task<ISftpClient> CreateSfptClient(string ip);
        ISshCommand WrapSshCommand(SshCommand command);
    }
}
