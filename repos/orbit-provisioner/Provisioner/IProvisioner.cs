using Provisioner.Models.Operations;

namespace Provisioner
{
    public interface IProvisioner
    {
        Task ProvisionVM(MachineProvisionRequest model);
        Task ConfigureVM(MachineConfigureRequest model);
        Task DestroyVM(MachineOperationRequest model);
        Task RebootVM(MachineOperationRequest model);
    }
}
