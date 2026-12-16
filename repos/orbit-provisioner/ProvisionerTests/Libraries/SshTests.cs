using Provisioner.Factories;
using Provisioner.Libraries;
using Provisioner.Libraries.impl;
using Provisioner.Models;
using Renci.SshNet;

namespace ProvisionerTests.Libraries
{
    public class SshTest
    {
        [Test]
        public async Task ExecuteAsync_Success()
        {
            var mocker = new AutoSubstitute();
            var client = mocker.GetSubstituteFor<ISshClient>();
            var command = mocker.GetSubstituteFor<ISshCommand>();
            mocker.GetSubstituteFor<ISshFactory>().CreateSshClient("10.10.10.10").Returns(client);
            mocker
                .GetSubstituteFor<ISshFactory>()
                .WrapSshCommand(Arg.Any<SshCommand>())
                .Returns(command);
            command.ExitStatus.Returns(0);
            command.Result.Returns("root");
            var result = await mocker.CreateInstance<Ssh>().ExecuteAsync("10.10.10.10", "whoami");
            Assert.AreEqual("root", result);
        }

        [Test]
        public void ExecuteAsync_Failure()
        {
            var mocker = new AutoSubstitute();
            var client = mocker.GetSubstituteFor<ISshClient>();
            var command = mocker.GetSubstituteFor<ISshCommand>();
            mocker.GetSubstituteFor<ISshFactory>().CreateSshClient("10.10.10.10").Returns(client);
            mocker
                .GetSubstituteFor<ISshFactory>()
                .WrapSshCommand(Arg.Any<SshCommand>())
                .Returns(command);
            command.ExitStatus.Returns(1);
            command.Result.Returns("result");
            command.Error.Returns("oops");
            var ex = Assert.ThrowsAsync<ApplicationException>(() =>
                mocker.CreateInstance<Ssh>().ExecuteAsync("10.10.10.10", "whoami")
            );
            Assert.AreEqual(
                "Command failed with exit code 1. STDOUT: result. STDERR: oops.",
                ex.Message
            );
        }

        [Test]
        public async Task UploadAsync_Success()
        {
            var mocker = new AutoSubstitute();
            var sftp = mocker.GetSubstituteFor<ISftpClient>();
            mocker.GetSubstituteFor<ISshFactory>().CreateSfptClient("10.10.10.10").Returns(sftp);
            mocker
                .GetSubstituteFor<ICda>()
                .GetTokenAsync(123, "test-product-name")
                .Returns(new Credential { Token = "test-token", User = "test-user" });
            mocker
                .GetSubstituteFor<ISigning>()
                .GetSigningServerCredential(123, "test-product-name")
                .Returns(new Credential { Token = "test-token", User = "test-user" });
            await mocker.CreateInstance<Ssh>().UploadAsync("10.10.10.10", Mocks.GetConfigure());
            await sftp.Received(1).UploadFileAsync(Arg.Any<Stream>(), "/home/orbit/payload.json");
        }
    }
}
