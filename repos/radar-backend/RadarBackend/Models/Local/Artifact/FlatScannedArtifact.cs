using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Local.Artifact
{
    public class FlatScannedArtifact
    {
        public required ScannedArtifact Artifact { get; set; }
        public required ArtifactoryInstance Instance { get; set; }
        public required string Url { get; set; }
        public required string Root { get; set; }
    }
}
