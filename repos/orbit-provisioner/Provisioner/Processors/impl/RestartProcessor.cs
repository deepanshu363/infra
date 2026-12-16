using Provisioner.Config;
using Provisioner.Libraries;
using Provisioner.Models.Operations;

namespace Provisioner.Processors.impl
{
    public class RestartProcessor(IProvisioner provisioner) : IProcessor<MachineOperationRequest>
    {
        public string QueueName => Queues.RESTART;

        public async Task Action(MachineOperationRequest payload) =>
            await provisioner.RebootVM(payload);
    }
}
