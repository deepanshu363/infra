namespace RadarBackend.Models.Output.Build
{
    public class BuildSearchResponseDto
    {
        public int BuildRecordId { get; set; }
        public int BuildNumber { get; set; }
        public string ArtifactoryUrl { get; set; }
    }
}
