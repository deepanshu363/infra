using RadarBackend.Models.Local.Artifact;
using RadarBackend.Models.Output.Artifactory;

namespace RadarBackend.Services
{
    public interface IArtifactsService
    {
        ScannedArtifactsDto Get(int buildRecordId);
        void Set(ArtifactsModel model);
    }
}
