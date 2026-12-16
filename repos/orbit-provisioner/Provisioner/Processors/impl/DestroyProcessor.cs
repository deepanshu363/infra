using Provisioner.Config;
using Provisioner.Libraries;
using Provisioner.Models.Operations;

namespace Provisioner.Processors.impl
{
    public class DestroyProcessor(IProvisioner provisioner) : IProcessor<MachineOperationRequest>
    {
        public string QueueName => Queues.DESTROY;

        public async Task Action(MachineOperationRequest payload) =>
            await provisioner.DestroyVM(payload);
    }
}
