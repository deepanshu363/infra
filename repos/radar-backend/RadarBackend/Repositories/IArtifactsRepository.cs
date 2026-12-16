using RadarBackend.Models.Local.Artifact;

namespace RadarBackend.Repositories
{
    public interface IArtifactsRepository
    {
        IEnumerable<FlatScannedArtifact> Get(int buildRecordId);
        void Set(ArtifactsModel model);
    }
}
