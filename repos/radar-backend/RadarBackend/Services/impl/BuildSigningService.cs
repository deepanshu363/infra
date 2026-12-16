using RadarBackend.Models.Entities;
using RadarBackend.Repositories;

namespace RadarBackend.Services.impl
{
    public class BuildSigningService(IBuildSigningRepository buildSigningRepository) : IBuildSigningService
    {
        /// <summary>
        /// Creates a new Build Signing record
        /// </summary>
        /// <param name="buildSigning">The BuildSigning object</param>
        public void CreateBuildSigning(BuildSigning buildSigning)
        {
            buildSigningRepository.createBuildSigning(buildSigning);
        }
    }
}
