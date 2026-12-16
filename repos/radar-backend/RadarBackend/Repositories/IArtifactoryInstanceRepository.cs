using RadarBackend.Models.Entities;

namespace RadarBackend.Repositories
{
    public interface IArtifactoryInstanceRepository
    {
        ArtifactoryInstance? GetArtifactoryInstanceByName(string name);
        ArtifactoryInstance? GetArtifactoryInstanceByUrl(string url);
        IEnumerable<ArtifactoryInstance> GetActiveArtifactoryInstances();
    }
}
