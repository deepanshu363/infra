namespace RadarBackend.Models.Local.Provision
{
    public class VMTemplate
    {
        public required string Name { get; set; }
        public required List<string> Snapshots { get; set; }
        public required List<string> Released { get; set; }
    }
}
