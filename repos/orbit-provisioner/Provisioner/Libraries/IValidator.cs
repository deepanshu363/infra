using Provisioner.Models.Operations;

namespace Provisioner.Libraries
{
    public interface IValidator
    {
        void ValidateProvision(MachineProvisionRequest model);
        void ValidateConfigure(MachineConfigureRequest model);
        void ValidateOperation(MachineOperationRequest model);
    }
}
