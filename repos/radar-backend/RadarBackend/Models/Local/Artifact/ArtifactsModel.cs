namespace RadarBackend.Models.Local.Artifact
{
    public class ArtifactsModel
    {
        public required int BuildRecordId { get; set; }
        public required IEnumerable<ArtifactsFile> Files { get; set; }
    }
}
