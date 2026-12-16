using Provisioner.Config;
using Provisioner.Libraries;
using Provisioner.Models.Operations;

namespace Provisioner.Processors.impl
{
    public class ConfigureProcessor(IProvisioner provisioner) : IProcessor<MachineConfigureRequest>
    {
        public string QueueName => Queues.CONFIGURE;

        public async Task Action(MachineConfigureRequest payload) =>
            await provisioner.ConfigureVM(payload);
    }
}
