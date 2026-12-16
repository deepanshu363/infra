using Provisioner.Exceptions.impl;
using Provisioner.Models.Operations;

namespace Provisioner.Libraries.impl
{
    public class Validator : IValidator
    {
        public static readonly string[] ValidActions = { "CONFIGURE", "RECONFIGURE", "RENAME" };

        public void ValidateProvision(MachineProvisionRequest model)
        {
            if (string.IsNullOrEmpty(model.RequestId))
                throw new ValidationException("The trace id was not provided");
            if (model.Id < 1)
                throw new ValidationException("Invalid server id");
            if (string.IsNullOrEmpty(model.Name))
                throw new ValidationException("Invalid template name.");
            if (string.IsNullOrEmpty(model.Version))
                throw new ValidationException("Invalid template version.");
            if (string.IsNullOrEmpty(model.ProductName))
                throw new ValidationException("Invalid product name.");
            if (string.IsNullOrEmpty(model.VMName))
                throw new ValidationException("Invalid VM name");
            if (string.IsNullOrEmpty(model.VMSize))
                throw new ValidationException("Invalid VM size.");
        }

        public void ValidateConfigure(MachineConfigureRequest model)
        {
            if (string.IsNullOrEmpty(model.RequestId))
                throw new ValidationException("The trace id was not provided");
            if (model.Id < 1)
                throw new ValidationException("Invalid server id");
            if (string.IsNullOrEmpty(model.ProductName))
                throw new ValidationException("Invalid product name.");
            if (string.IsNullOrEmpty(model.VMSize))
                throw new ValidationException("Invalid VM size.");
            if (!ValidActions.Contains(model.Action))
            {
                throw new ValidationException(
                    $"Received action '{model.Action}', valid actions are: '{string.Join(", ", ValidActions)}'."
                );
            }
        }

        public void ValidateOperation(MachineOperationRequest model)
        {
            if (string.IsNullOrEmpty(model.RequestId))
                throw new ValidationException("The trace id was not provided");
            if (model.Id < 1)
                throw new ValidationException("Invalid server id");
            if (string.IsNullOrEmpty(model.VMName))
                throw new ValidationException("Invalid VM name");
        }
    }
}
