using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Local.Build
{
    public class FlatBuildRecord
    {
        public required BuildRecord Record { get; set; }
        public required Product Product { get; set; }
        public required ComponentConfig Config { get; set; }
        public required Component Component { get; set; }
        public Entities.Bom Bom { get; set; }
        public BuildMilestone Milestone { get; set; }
        public ArtifactoryInstance ArtifactoryInstance { get; set; }
        public BuildArtifactArtifactory ArtifactArtifactory { get; set; }
        public BuildArtifactFileshare ArtifactFileshare { get; set; }
        public WhitelistingStatus WhitelistingStatus { get; set; }
        public IEnumerable<BuildStep> Steps { get; set; }
    }
}
