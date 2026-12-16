using RadarBackend.Models.Entities;

namespace RadarBackend.Repositories
{
    public interface IBuildSigningRepository
    {
        void createBuildSigning(BuildSigning buildSigning);
    }
}
