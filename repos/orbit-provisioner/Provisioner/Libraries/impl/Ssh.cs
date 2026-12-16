using Provisioner.Factories;
using Provisioner.Models;
using Provisioner.Models.Operations;
using System.Text;
using System.Text.Json;

namespace Provisioner.Libraries.impl
{
    public class Ssh(
        ICda cda,
        IKubernetes kubernetes,
        ISigning signing,
        ISettings settings,
        ISshFactory factory
    ) : ISsh
    {
        public async Task<string> ExecuteAsync(string ip, string command)
        {
            using var client = await factory.CreateSshClient(ip);
            var cmd = factory.WrapSshCommand(client.CreateCommand(command));
            cmd.CommandTimeout = TimeSpan.FromSeconds(settings.SshTimeout);
            await cmd.ExecuteAsync();
            if (cmd.ExitStatus != 0)
            {
                throw new ApplicationException(
                    $"Command failed with exit code {cmd.ExitStatus}. STDOUT: {cmd.Result}. STDERR: {cmd.Error}."
                );
            }
            return cmd.Result;
        }

        public async Task UploadAsync(string ip, MachineConfigureRequest data)
        {
            var signingServiceToken = signing.GenerateSigningServiceToken(data.ProductName);
            var kubernetesCertificate = kubernetes.GetCertificate(data.Id, data.ProductName);
            var signingServerCredential = await signing.GetSigningServerCredential(
                data.Id,
                data.ProductName
            );
            var cdaCredential = await cda.GetTokenAsync(data.Id, data.ProductName);
            var payload = new ConfigurationSshPayload
            {
                Action = data.Action,
                OrbitEnvironment = settings.OrbitEnvironment,
                ProductId = data.ProductId,
                ProductName = data.ProductName,
                IpAddress = ip,
                VmSize = data.VMSize,
                Secrets = new ConfigurationSecretsPayload
                {
                    AwsAccessKey = settings.AwsAccessKey,
                    AwsSecretKey = settings.AwsSecretKey,
                    CdaPassword = cdaCredential.Token,
                    CdaUsername = cdaCredential.User,
                    EcmLocalCred = settings.EcmLocalCred,
                    JcascReloadToken = settings.JcascReloadToken,
                    KubernetesCertificate = kubernetesCertificate,
                    KubernetesToken = settings.KubernetesToken,
                    LdapBindPassword = settings.LdapBindPassword,
                    LdapBindUsername = settings.LdapBindUsername,
                    OrbitBmpmServiceAccPassword = settings.BmpmServiceAccPassword,
                    OrbitBmpmServiceAccUsername = settings.BmpmServiceAccUsername,
                    PypelineArtifactoryToken = settings.PypelineArtifactoryToken,
                    PypelineArtifactoryUsername = settings.PypelineArtifactoryUsername,
                    RadarToken = data.Token,
                    SigningServicePassword = signingServiceToken,
                    SigningServiceUsername = data.ProductName,
                    TrellixSigningServerPassword = signingServerCredential.Token,
                    TrellixSigningServerUsername = signingServerCredential.User,
                },
            };
            var json = JsonSerializer.Serialize(
                payload,
                new JsonSerializerOptions { WriteIndented = true }
            );
            using var ms = new MemoryStream(Encoding.UTF8.GetBytes(json));
            using var sftp = await factory.CreateSfptClient(ip);
            sftp.OperationTimeout = TimeSpan.FromSeconds(settings.SshTimeout);
            await sftp.UploadFileAsync(ms, "/home/orbit/payload.json");
        }
    }
}
