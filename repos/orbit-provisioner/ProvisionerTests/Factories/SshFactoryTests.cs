using Provisioner.Factories.impl;
using Provisioner.Libraries;

namespace ProvisionerTests.Factories
{
    public class SshFactoryTests
    {
        [Test]
        public void CreateSshClient_NoKeyFile()
        {
            var mocker = new AutoSubstitute();
            mocker.GetSubstituteFor<ISettings>().SshKeyPath.Returns("invalid.key");
            mocker.GetSubstituteFor<IFileUtils>().Exists("invalid.key").Returns(false);
            var factory = mocker.CreateInstance<SshFactory>();

            Assert.ThrowsAsync<FileNotFoundException>(() => factory.CreateSshClient("10.10.10.10"));
        }

        [Test]
        public void CreateSshClient_NoKeyPath()
        {
            var mocker = new AutoSubstitute();
            mocker.GetSubstituteFor<ISettings>().SshKeyPath.Returns("");
            var factory = mocker.CreateInstance<SshFactory>();
            Assert.ThrowsAsync<FileNotFoundException>(() => factory.CreateSshClient("10.10.10.10"));
        }
    }
}
