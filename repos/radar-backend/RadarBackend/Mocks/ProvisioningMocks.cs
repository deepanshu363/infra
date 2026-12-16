using RadarBackend.Models.Local.Provision;

namespace RadarBackend.Mocks
{
    public class ProvisioningMocks
    {
        public static ProvisioningStatusModel GetStatus(int id = 1801) =>
            new ProvisioningStatusModel
            {
                Id = id,
                Ip = "test ip address",
                Status = "test status",
                Operation = "test operation",
                VmName = "test vm name",
            };
    }
}
