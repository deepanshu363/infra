using Provisioner.Config;
using Provisioner.Libraries;
using Provisioner.Models.Operations;

namespace Provisioner.Processors.impl
{
    public class ProvisionProcessor(IProvisioner provisioner) : IProcessor<MachineProvisionRequest>
    {
        public string QueueName => Queues.PROVISION;

        public async Task Action(MachineProvisionRequest payload) =>
            await provisioner.ProvisionVM(payload);
    }
}
