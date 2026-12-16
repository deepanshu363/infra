using System.Threading.Tasks;
using Provisioner;
using Provisioner.Libraries;
using Provisioner.Models;
using Provisioner.Models.Operations;
using Provisioner.Processors.impl;

namespace ProvisionerTests.Processors.impl
{
    public class RestartProcessorTests
    {
        [Test]
        public void QueueName_ShouldReturnRestartQueue()
        {
            var mocker = new AutoSubstitute();
            var processor = mocker.CreateInstance<RestartProcessor>();
            Assert.AreEqual("restart", processor.QueueName);
        }

        [Test]
        public async Task Action_ShouldCallProvisionerRebootVM()
        {
            var mocker = new AutoSubstitute();
            var processor = mocker.CreateInstance<RestartProcessor>();
            var validator = mocker
                .GetSubstituteFor<IProvisioner>()
                .RebootVM(Arg.Any<MachineOperationRequest>())
                .Returns(Task.CompletedTask);
            var payload = Mocks.GetOperation();
            await processor.Action(payload);
            await mocker.GetSubstituteFor<IProvisioner>().Received(1).RebootVM(payload);
        }
    }
}
