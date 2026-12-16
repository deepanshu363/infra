using RadarBackend.Models.Entities;
using RadarBackend.Models.Output.Artifactory;

namespace RadarBackend.Services
{
    public interface IArtifactoryInstanceService
    {
        ArtifactoryInstanceDto? GetArtifactoryInstanceByName(string name);
        ArtifactoryInstance? GetArtifactoryInstanceByUrl(string url);
        IEnumerable<ArtifactoryInstanceDto> GetActiveArtifactoryInstances();
    }
}
