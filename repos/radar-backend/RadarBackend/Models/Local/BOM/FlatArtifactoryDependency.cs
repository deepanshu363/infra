using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Local.Bom
{
    public class FlatArtifactoryDependency
    {
        public ArtifactoryInstance ArtifactoryInstance { get; set; }
        public ArtifactoryDependency ArtifactoryDependency { get; set; }
        public ArtifactoryDependencyFile ArtifactoryDependencyFile { get; set; }
    }
}
