using RadarBackend.Models.Entities;

namespace RadarBackend.Services
{
    public interface IBuildSigningService
    {
        void CreateBuildSigning(BuildSigning buildSigning);
    }
}
