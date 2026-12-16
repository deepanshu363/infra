using System.Threading.Tasks;
using Provisioner;
using Provisioner.Libraries;
using Provisioner.Models.Operations;
using Provisioner.Processors.impl;

namespace ProvisionerTests.Processors.impl
{
    public class ConfigureProcessorTests
    {
        [Test]
        public void QueueName_ShouldReturnConfigureQueue()
        {
            var mocker = new AutoSubstitute();
            var processor = mocker.CreateInstance<ConfigureProcessor>();
            Assert.AreEqual("configure", processor.QueueName);
        }

        [Test]
        public async Task Action_ShouldCallProvisionerConfigureVM()
        {
            var mocker = new AutoSubstitute();
            var processor = mocker.CreateInstance<ConfigureProcessor>();
            var validator = mocker
                .GetSubstituteFor<IProvisioner>()
                .ConfigureVM(Arg.Any<MachineConfigureRequest>())
                .Returns(Task.CompletedTask);
            var payload = Mocks.GetConfigure();
            await processor.Action(payload);
            await mocker.GetSubstituteFor<IProvisioner>().Received(1).ConfigureVM(payload);
        }
    }
}
