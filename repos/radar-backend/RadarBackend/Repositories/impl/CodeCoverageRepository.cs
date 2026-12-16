using Microsoft.EntityFrameworkCore;
using RadarBackend.Data;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Coverage;
using RadarBackend.Models.Local.KPI;

namespace RadarBackend.Repositories.impl
{
    public class CodeCoverageRepository(BaseContext context) : ICodeCoverageRepository
    {
        /// <summary>
        /// Save a code coverage result record
        /// </summary>
        /// <param name="results">The code coverage result record</param>
        /// <param name="toolId">The id of the code coverage tool</param>
        public void SaveCodeCoverageResult(CodeCoverageModel results, int toolId)
        {
            context.CodeCoverageResults.Add(
                new CodeCoverageResult
                {
                    BuildRecordId = results.BuildRecordID,
                    FunctionCoverage = results.FunctionCoverage,
                    UncoveredFunctions = results.UncoveredFunctions,
                    DecisionCoverage = results.DecisionCoverage,
                    UncoveredDecision = results.UncoveredDecision,
                    CoverageType = results.CoverageType,
                    CoverageToolId = toolId,
                    CoverageToolVersion = results.CoverageToolVersion,
                    Url = results.URL,
                }
            );
            context.SaveChanges();
        }

        /// <summary>
        /// Gets the code coverage results for a build
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <returns>A list of code coverage results</returns>
        public IEnumerable<FlatCodeCoverageResult> GetCodeCoverageResults(int buildRecordId)
        {
            return (
                from Result in context.CodeCoverageResults.AsNoTracking()
                join Tool in context.CodeCoverageTools.AsNoTracking() on Result.CoverageToolId equals Tool.CodeCoverageToolId
                where Result.BuildRecordId == buildRecordId
                select new FlatCodeCoverageResult { Result = Result, Tool = Tool }
            ).ToList();
        }

        /// <summary>
        /// Gets a code coverage tool object by name
        /// </summary>
        /// <param name="name">Code coverage tool name</param>
        /// <returns>A code coverage toolreturns>
        public CodeCoverageTool? GetCodeCoverageTool(string name)
        {
            return context.CodeCoverageTools.AsNoTracking().SingleOrDefault(cct => cct.CodeCoverageToolName == name && cct.IsActive == 1);
        }
    }
}
