using RadarBackend.Models.Entities;
using RadarBackend.Models.Output.Verdir;
using RadarBackend.Repositories;

namespace RadarBackend.Services.impl
{
    public class VerDirService(IVerDirRepository _verDirRepository) : IVerDirService
    {
        /// <summary>
        /// Check if Verdir results exist for a build record ID
        /// </summary>
        /// <param name="buildRecordId">The build record ID to check against</param>
        /// <returns>True if Verdir results already exist for this build record ID, false otherwise</returns>
        public bool VerdirResultsExist(int buildRecordId) => _verDirRepository.VerdirResultsExist(buildRecordId);

        /// <summary>
        /// save VerDir result
        /// </summary>
        /// <param name="dbRecord">The VerDir result</param>
        public void SaveVerdirResult(VerDirResult dbRecord) => _verDirRepository.SaveVerdirResult(dbRecord);

        /// <summary>
        /// Get VerDir Results
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <returns>List of VerDir results</returns>
        public IEnumerable<VerdirResultDto> GetVerdirResults(int buildRecordId) =>
            _verDirRepository
                .GetVerdirResults(buildRecordId)
                .GroupBy(
                    result => VerdirResultDto.Create(result),
                    (value, group) =>
                    {
                        value.FailureList = group.Where(r => r.Failure != null).Select(VerdirFailureDto.Create);
                        return value;
                    }
                );
    }
}
