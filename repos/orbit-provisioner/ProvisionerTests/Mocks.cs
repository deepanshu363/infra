using Provisioner.Models;
using Provisioner.Models.Operations;

namespace ProvisionerTests
{
    public class Mocks
    {
        public static OrbitTemplate[] GetTemplates() =>
            new OrbitTemplate[]
            {
                new OrbitTemplate
                {
                    Name = "test template",
                    Snapshots = new string[] { "0.0.0" },
                    Released = new string[] { "1.0.0" },
                },
            };

        public static MachineProvisionRequest GetProvision() =>
            new MachineProvisionRequest
            {
                RequestId = "000",
                Action = "install",
                Active = true,
                Id = 123,
                Name = "test-vm",
                ProductId = 234,
                ProductName = "test-product-name",
                Token = "test-token",
                Version = "1.0.0",
                VMName = "test-vm-name",
                VMSize = "small",
            };

        public static MachineConfigureRequest GetConfigure() =>
            new MachineConfigureRequest
            {
                RequestId = "000",
                Action = "install",
                Id = 123,
                ProductId = 234,
                ProductName = "test-product-name",
                Token = "test-token",
                VMName = "test-vm-name",
                VMSize = "small",
            };

        public static MachineOperationRequest GetOperation() =>
            new MachineOperationRequest
            {
                RequestId = "000",
                Id = 123,
                VMName = "test-vm-name",
            };
    }
}
