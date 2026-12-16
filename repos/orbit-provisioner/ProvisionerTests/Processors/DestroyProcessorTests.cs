using System.Threading.Tasks;
using Provisioner;
using Provisioner.Libraries;
using Provisioner.Models;
using Provisioner.Models.Operations;
using Provisioner.Processors.impl;

namespace ProvisionerTests.Processors.impl
{
    public class DestroyProcessorTests
    {
        [Test]
        public void QueueName_ShouldReturnDestroyQueue()
        {
            var mocker = new AutoSubstitute();
            var processor = mocker.CreateInstance<DestroyProcessor>();
            Assert.AreEqual("destroy", processor.QueueName);
        }

        [Test]
        public async Task Action_ShouldCallProvisionerDestroyVM()
        {
            var mocker = new AutoSubstitute();
            var processor = mocker.CreateInstance<DestroyProcessor>();
            var validator = mocker
                .GetSubstituteFor<IProvisioner>()
                .DestroyVM(Arg.Any<MachineOperationRequest>())
                .Returns(Task.CompletedTask);
            var payload = Mocks.GetOperation();
            await processor.Action(payload);
            await mocker.GetSubstituteFor<IProvisioner>().Received(1).DestroyVM(payload);
        }
    }
}
