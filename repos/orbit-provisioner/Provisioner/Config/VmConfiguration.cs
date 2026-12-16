namespace Provisioner.Config
{
    public class VmConfiguration
    {
        public required string Size { get; set; }
        public int HddGB { get; set; }
        public required string MachineType { get; set; }

        public override string ToString()
        {
            return $"Size: {Size}, HDD: {HddGB} GB, Machine Type: {MachineType}";
        }

        public static VmConfiguration Get(string vmSize) =>
            vmSize.ToLowerInvariant() switch
            {
                "small" => new VmConfiguration
                {
                    Size = "Small",
                    HddGB = 200,
                    MachineType = "n2-standard-2",
                },
                "medium" => new VmConfiguration
                {
                    Size = "Medium",
                    HddGB = 400,
                    MachineType = "n2-standard-4",
                },
                "large" => new VmConfiguration
                {
                    Size = "Large",
                    HddGB = 600,
                    MachineType = "n2-standard-8",
                },
                _ => throw new ArgumentException("virtual machine size"),
            };
    }
}
