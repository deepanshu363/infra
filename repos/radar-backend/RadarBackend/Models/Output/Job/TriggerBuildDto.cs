namespace RadarBackend.Models.Output.Job
{
    public class TriggerBuildDto
    {
        public required string JobUrl { get; set; }
        public required string orbitGUID { get; set; }
    }
}
