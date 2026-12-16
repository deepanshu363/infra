using System.Threading.Tasks;
using Provisioner;
using Provisioner.Libraries;
using Provisioner.Models;
using Provisioner.Models.Operations;
using Provisioner.Processors.impl;

namespace ProvisionerTests.Processors.impl
{
    public class ProvisionProcessorTests
    {
        [Test]
        public void QueueName_ShouldReturnProvisionQueue()
        {
            var mocker = new AutoSubstitute();
            var processor = mocker.CreateInstance<ProvisionProcessor>();
            Assert.AreEqual("provision", processor.QueueName);
        }

        [Test]
        public async Task Action_ShouldCallProvisionerProvisionVM()
        {
            var mocker = new AutoSubstitute();
            var processor = mocker.CreateInstance<ProvisionProcessor>();
            var validator = mocker
                .GetSubstituteFor<IProvisioner>()
                .ProvisionVM(Arg.Any<MachineProvisionRequest>())
                .Returns(Task.CompletedTask);
            var payload = Mocks.GetProvision();
            await processor.Action(payload);
            await mocker.GetSubstituteFor<IProvisioner>().Received(1).ProvisionVM(payload);
        }
    }
}
