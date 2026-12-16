namespace RadarBackend.Models.Local.Build
{
    public class TriggerBuildModel
    {
        public required int Id { get; set; }
        public string? Branch { get; set; }
        public Dictionary<string, object>? Parameters { get; set; }
    }
}
