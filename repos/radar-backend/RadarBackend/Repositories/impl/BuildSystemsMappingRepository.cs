using Microsoft.EntityFrameworkCore;
using RadarBackend.Data;
using RadarBackend.Models.Entities;

namespace RadarBackend.Repositories.impl
{
    public class BuildSystemsMappingRepository(BaseContext context) : IBuildSystemsMappingRepository
    {
        /// <summary>
        /// Get a build system's project mapping based on project value
        /// </summary>
        /// <param name="value">The name of what is equivalent to project name to get its build system mapping</param>
        /// <param name="buildSystemName">The name of the build system to get its build project-product/component mapping</param>
        /// <returns>The row with the matching project name</returns>
        public BuildSystemsMapping? GetBuildSystemsMapping(string value, string buildSystemName)
        {
            return context
                .BuildSystemsMappings.AsNoTracking()
                .Include(i => i.BuildSystem)
                .SingleOrDefault(bsm =>
                    bsm.BuildSystem.Name.ToLower() == buildSystemName.ToLower() && bsm.Value.ToLower() == value.ToLower()
                );
        }
    }
}
