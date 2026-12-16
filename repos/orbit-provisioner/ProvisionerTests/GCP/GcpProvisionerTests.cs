using Google.Cloud.Compute.V1;
using Provisioner.Gcp;
using Provisioner.Libraries;
using Provisioner.Libraries.Gce;
using Provisioner.Models.Operations;
using Renci.SshNet;

namespace ProvisionerTests.Gcp
{
    public class GcpProvisionerTests
    {
        [Test]
        public async Task TestDestroyVM_Success()
        {
            var mocker = new AutoSubstitute();
            var provisioner = mocker.CreateInstance<GcpProvisioner>();
            var radar = mocker.GetSubstituteFor<IRadar>();
            var utils = mocker.GetSubstituteFor<IGceInstanceUtils>();
            await provisioner.DestroyVM(Mocks.GetOperation());
            await utils.Received(1).DeleteInstance("test-vm-name");
        }

        [Test]
        public async Task TestDestroyVM_Error()
        {
            var mocker = new AutoSubstitute();
            var provisioner = mocker.CreateInstance<GcpProvisioner>();
            var radar = mocker.GetSubstituteFor<IRadar>();
            var utils = mocker.GetSubstituteFor<IGceInstanceUtils>();
            utils.DeleteInstance("test-vm-name").Returns(x => throw new Exception("oops"));
            await provisioner.DestroyVM(Mocks.GetOperation());
            await utils.Received(1).DeleteInstance("test-vm-name");
            await radar
                .Received(1)
                .ReportErrorAsync(123, "Failed to destroy virtual machine.", "destroying");
        }

        [Test]
        public async Task TestConfigureVM_Success()
        {
            var mocker = new AutoSubstitute();
            var provisioner = mocker.CreateInstance<GcpProvisioner>();
            var utils = mocker.GetSubstituteFor<IGceInstanceUtils>();
            utils.GetIpAddress("test-vm-name").Returns("10.10.10.10");
            var radar = mocker.GetSubstituteFor<IRadar>();
            var client = mocker.GetSubstituteFor<ISshClient>();
            client.IsConnected.Returns(true);
            var ssh = mocker.GetSubstituteFor<ISsh>();
            await provisioner.ConfigureVM(Mocks.GetConfigure());
            await ssh.Received(1).UploadAsync("10.10.10.10", Arg.Any<MachineConfigureRequest>());
            await radar.Received(1).ReportSuccessAsync(123, "Configuring", null, "configuring");
            await radar.Received(1).ReportSuccessAsync(123, "Ready", null, "configuring");
        }

        [Test]
        public async Task TestRestartVM_Success()
        {
            var mocker = new AutoSubstitute();
            var provisioner = mocker.CreateInstance<GcpProvisioner>();
            var radar = mocker.GetSubstituteFor<IRadar>();
            var utils = mocker.GetSubstituteFor<IGceInstanceUtils>();
            await provisioner.RebootVM(Mocks.GetOperation());
            await utils.Received(1).StopInstance("test-vm-name");
            await utils.Received(1).StartInstance("test-vm-name");
            await radar.Received(1).ReportSuccessAsync(123, "Restarting", null, "restarting");
            await radar.Received(1).ReportSuccessAsync(123, "Ready", null, "restarting");
        }

        [Test]
        public async Task TestRestartVM_Error()
        {
            var mocker = new AutoSubstitute();
            var provisioner = mocker.CreateInstance<GcpProvisioner>();
            var radar = mocker.GetSubstituteFor<IRadar>();
            var utils = mocker.GetSubstituteFor<IGceInstanceUtils>();
            utils.StopInstance("test-vm-name").Returns(x => throw new Exception("oops"));
            await provisioner.RebootVM(Mocks.GetOperation());
            await utils.Received(1).StopInstance("test-vm-name");
            await radar.Received(1).ReportSuccessAsync(123, "Restarting", null, "restarting");
            await radar
                .Received(1)
                .ReportErrorAsync(123, "Failed to restart virtual machine.", "restarting");
        }

        [Test]
        public async Task TestProvisionVM_Success()
        {
            var mocker = new AutoSubstitute();
            var amqp = mocker.GetSubstituteFor<IAmqpWrapper>();
            var provisioner = mocker.CreateInstance<GcpProvisioner>();
            var radar = mocker.GetSubstituteFor<IRadar>();
            var instanceUtils = mocker.GetSubstituteFor<IGceInstanceUtils>();
            instanceUtils.GetIpAddress("test-vm-name").Returns("10.10.10.10");
            instanceUtils
                .GetInstance("test-vm-name")
                .Returns(
                    new Instance
                    {
                        Name = "my-test-instance",
                        Status = "RUNNING",
                        Id = 345,
                    }
                );
            await provisioner.ProvisionVM(Mocks.GetProvision());
            await radar.Received(1).ReportSuccessAsync(123, "Provisioning", null, "provisioning");
            await radar
                .Received(1)
                .ReportSuccessAsync(123, "Provisioning", "10.10.10.10", "provisioning");
            amqp.Received(1).SendMessage("configure", Arg.Any<byte[]>());
        }

        [Test]
        public async Task TestProvisionVM_GcpError()
        {
            var mocker = new AutoSubstitute();
            var provisioner = mocker.CreateInstance<GcpProvisioner>();
            var radar = mocker.GetSubstituteFor<IRadar>();
            var instanceUtils = mocker.GetSubstituteFor<IGceInstanceUtils>();
            instanceUtils
                .CreateInstanceFromTemplate(
                    Arg.Any<string>(),
                    Arg.Any<string>(),
                    Arg.Any<InstanceTemplate>()
                )
                .Returns(x => throw new Exception("oops"));
            await provisioner.ProvisionVM(Mocks.GetProvision());
            await radar.Received(1).ReportSuccessAsync(123, "Provisioning", null, "provisioning");
            await radar
                .Received(1)
                .ReportErrorAsync(123, "Failed to provision virtual machine.", "provisioning");
        }
    }
}
