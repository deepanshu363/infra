using RadarBackend.Models.Local.KPI;
using RadarBackend.Models.Output.Protex;
using RadarBackend.Repositories;

namespace RadarBackend.Services.impl
{
    public class ProtexService(IProtexRepository protexRepository) : IProtexService
    {
        /// <summary>
        /// Save a protex result record
        /// </summary>
        /// <param name="model">The protex result</param>
        public void SaveProtexResult(ProtexModel model)
        {
            protexRepository.SaveProtexResult(model);
        }

        /// <summary>
        /// Get the protex results
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <returns>List of protex results</returns>
        public IEnumerable<ProtexResultDto> GetProtexResults(int buildRecordId)
        {
            return protexRepository.GetProtexResults(buildRecordId).Select(ProtexResultDto.Create);
        }
    }
}
