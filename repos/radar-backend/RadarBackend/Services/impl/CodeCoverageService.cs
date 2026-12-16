using RadarBackend.Exceptions.impl;
using RadarBackend.Models.Local.KPI;
using RadarBackend.Models.Output.Coverage;
using RadarBackend.Repositories;

namespace RadarBackend.Services.impl
{
    public class CodeCoverageService(ICodeCoverageRepository codeCoverageRepository) : ICodeCoverageService
    {
        /// <summary>
        /// Gets the code coverage results for a build
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <returns>A list of code coverage results</returns>
        public IEnumerable<CodeCoverageResultDto> GetCodeCoverageResults(int buildRecordId)
        {
            return codeCoverageRepository.GetCodeCoverageResults(buildRecordId).Select(CodeCoverageResultDto.Create);
        }

        /// <summary>
        /// Save the code coverage result for a build.
        /// </summary>
        /// <param name="model">The code coverage results.</param>
        public void SaveCodeCoverageResult(CodeCoverageModel model)
        {
            var tool = codeCoverageRepository.GetCodeCoverageTool(model.CoverageTool);
            if (tool == null)
            {
                throw new NotFoundException("coverage tool", model.CoverageTool);
            }
            codeCoverageRepository.SaveCodeCoverageResult(model, tool.CodeCoverageToolId);
        }
    }
}
