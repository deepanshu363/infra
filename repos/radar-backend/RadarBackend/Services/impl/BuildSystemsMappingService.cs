using RadarBackend.Models.Entities;
using RadarBackend.Repositories;

namespace RadarBackend.Services.impl
{
    public class BuildSystemsMappingService(IBuildSystemsMappingRepository _buildSystemsMappingRepository) : IBuildSystemsMappingService
    {
        /// <summary>
        /// Get a build system's project mapping based on project value
        /// </summary>
        /// <param name="value">The name of what is equivalent to project name to get its build system mapping</param>
        /// <param name="buildSystemName">The name of the build system to get its build project-product/component mapping</param>
        /// <returns>The row with the matching project name</returns>
        public BuildSystemsMapping? GetBuildSystemsMapping(string value, string buildSystemName)
        {
            return _buildSystemsMappingRepository.GetBuildSystemsMapping(value, buildSystemName);
        }
    }
}
