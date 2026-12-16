using RadarBackend.Data;
using RadarBackend.Models.Entities;

namespace RadarBackend.Repositories.impl
{
    public class BuildSigningRepository(BaseContext context) : IBuildSigningRepository
    {
        /// <summary>
        /// Create a new BuildSigning record
        /// </summary>
        /// <param name="buildSigning">The BuildSigning object</param>
        public void createBuildSigning(BuildSigning buildSigning)
        {
            context.BuildSignings.Add(buildSigning);
            context.SaveChanges();
        }
    }
}
