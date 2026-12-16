namespace RadarBackend.Models.Local.Provision.Messages
{
    public class ProvisionMessage : ReconfigureMessage
    {
        public required string Name { get; set; }
        public required string Version { get; set; }
        public required bool Active { get; set; }
    }
}
