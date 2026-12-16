using RadarBackend.Models.Entities;
using RadarBackend.Models.Output.Coverity;
using RadarBackend.Repositories;

namespace RadarBackend.Services.impl
{
    public class CoverityService(ICoverityRepository _coverityRepository) : ICoverityService
    {
        /// <summary>
        /// Check if Coverity results exist for a build record ID and build target
        /// </summary>
        /// <param name="buildRecordId">The build record ID to check against</param>
        /// <param name="buildTarget">The build target. E.g: "Release_x86", "64-bit", "noarch", etc...</param>
        /// <returns>True if Coverity results already exist for this build record ID and build target, false otherwise</returns>
        public bool CoverityResultsExist(int buildRecordId, string buildTarget)
        {
            return _coverityRepository.CoverityResultsExist(buildRecordId, buildTarget);
        }

        /// <summary>
        /// Save a coverity result record
        /// </summary>
        /// <param name="result">The coverity result record</param>
        public void SaveCoverityResult(CoverityResult result)
        {
            _coverityRepository.SaveCoverityResult(result);
        }

        /// <summary>
        /// Get the coverity results
        /// </summary>
        /// <param name="buildRecordId">The id of the build record</param>
        /// <returns>List of coverity results</returns>
        public IEnumerable<CoverityResultDto> GetCoverityResults(int buildRecordId) =>
            _coverityRepository
                .GetCoverityResults(buildRecordId)
                .GroupBy(
                    result => CoverityResultDto.Create(result),
                    (value, group) =>
                    {
                        value.DefectsList = group.Where(r => r.Failure != null).Select(CoverityFailureDto.Create);
                        return value;
                    }
                );
    }
}
