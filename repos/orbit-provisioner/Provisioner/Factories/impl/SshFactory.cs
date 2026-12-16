using Provisioner.Libraries;
using Renci.SshNet;

namespace Provisioner.Factories.impl
{
    /// <summary>
    /// This factory handles the instanciation and connection of ssh and sftp clients.
    /// </summary>
    public class SshFactory(ISettings settings, IFileUtils file, ILogger<SshFactory> logger)
        : ISshFactory
    {
        /// <summary>
        /// Ensures the ssh private key is available.
        /// </summary>
        /// <returns>The path to the ssh private key.</returns>
        private string GetKey()
        {
            var keyPath = settings.SshKeyPath;
            if (string.IsNullOrEmpty(keyPath) || !file.Exists(keyPath))
            {
                logger.LogError("SSH Key file not found at '{Path}'.", settings.SshKeyPath);
                throw new FileNotFoundException("SSH Key file not found.", settings.SshKeyPath);
            }
            return keyPath;
        }

        /// <summary>
        /// Initialises a connection object to the specified ip address.
        /// </summary>
        /// <param name="ip">The ip address of the machine to connect to.</param>
        /// <returns>The connection information object.</returns>
        private Renci.SshNet.ConnectionInfo GetConnectionInfo(string ip) =>
            new Renci.SshNet.ConnectionInfo(
                ip,
                "root",
                new PrivateKeyAuthenticationMethod("root", new PrivateKeyFile(GetKey()))
            );

        /// <summary>
        /// Connects an ssh or sftp client to the target host with a retry mechanism.
        /// </summary>
        /// <param name="client">The client to connect.</param>
        private async Task ConnectAsync(IBaseClient client)
        {
            for (int attempt = 1; attempt <= settings.MaxRetries; attempt++)
            {
                try
                {
                    await client.ConnectAsync(new CancellationTokenSource().Token);
                    if (client.IsConnected)
                    {
                        return;
                    }
                }
                catch (Exception ex)
                {
                    logger.LogInformation(
                        ex,
                        "Connection not established ({Attempt}/{MaxRetries}).",
                        attempt,
                        settings.MaxRetries
                    );
                    if (attempt == settings.MaxRetries)
                    {
                        throw;
                    }
                    await Task.Delay(TimeSpan.FromSeconds(settings.SshDelaySeconds));
                }
            }
            throw new ApplicationException($"Failed to dial.");
        }

        /// <summary>
        /// Creates and connects an ssh client.
        /// </summary>
        /// <param name="ip">The ip address of the machine to connect to.</param>
        /// <returns>The connected ssh client</returns>
        public async Task<ISshClient> CreateSshClient(string ip)
        {
            var client = new SshClient(GetConnectionInfo(ip));
            await ConnectAsync(client);
            return client;
        }

        /// <summary>
        /// Creates and connects an sftp client.
        /// </summary>
        /// <param name="ip">The ip address of the machine to connect to.</param>
        /// <returns>The connected sfpt client</returns>
        public async Task<ISftpClient> CreateSfptClient(string ip)
        {
            var client = new SftpClient(GetConnectionInfo(ip));
            await ConnectAsync(client);
            return client;
        }

        /// <summary>
        /// Wraps an SshCommand. Allows command mocking in the unit tests.
        /// </summary>
        /// <param name="command">The command to wrap.</param>
        /// <returns>The wrapped command.</returns>
        public ISshCommand WrapSshCommand(Renci.SshNet.SshCommand command) =>
            new SshCommand(command);
    }
}
