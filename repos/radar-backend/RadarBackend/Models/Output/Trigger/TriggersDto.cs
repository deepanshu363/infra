namespace RadarBackend.Models.Output.Trigger
{
    public class TriggersDto
    {
        public required IEnumerable<TriggerDto> Triggers { get; set; }
        public required IEnumerable<string> Configs { get; set; }
    }
}
