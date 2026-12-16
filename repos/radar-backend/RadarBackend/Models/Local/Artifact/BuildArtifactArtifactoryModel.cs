namespace RadarBackend.Models.Local.Artifact
{
    public class BuildArtifactArtifactoryModel
    {
        public required string ArtifactoryServer { get; set; }
        public required string ArtifactoryURL { get; set; }
        public required string ArtifactoryBuildURL { get; set; }
        public required string ArtifactsRoot { get; set; }
    }
}
