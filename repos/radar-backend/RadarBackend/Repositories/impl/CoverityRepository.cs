using Microsoft.EntityFrameworkCore;
using RadarBackend.Data;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.KPI;

namespace RadarBackend.Repositories.impl
{
    public class CoverityRepository(BaseContext context) : ICoverityRepository
    {
        /// <summary>
        /// Save a coverity result record
        /// </summary>
        /// <param name="dbRecord">The coverity result record</param>
        /// <returns>void</returns>
        public void SaveCoverityResult(CoverityResult dbRecord)
        {
            context.CoverityResults.Add(dbRecord);
            context.SaveChanges();
        }

        /// <summary>
        /// Get the coverity results
        /// </summary>
        /// <param name="buildRecordId">The id of the build record</param>
        /// <returns>List of coverity defects</returns>
        public IEnumerable<FlatCoverityFailure> GetCoverityResults(int buildRecordId)
        {
            return (
                from Result in context.CoverityResults.AsNoTracking()
                join Failure in context.CoverityFailures.AsNoTracking() on Result.CoverityResultId equals Failure.CoverityResultId
                where Result.BuildRecordId == buildRecordId
                select new FlatCoverityFailure { Failure = Failure, Result = Result }
            ).ToList();
        }

        /// <summary>
        /// Get the coverity result by build record id
        /// </summary>
        /// <param name="buildRecordId">The id of the build record</param>
        /// <param name="buildTarget">The build target. E.g: "Release_x86", "64-bit", "noarch", etc...</param>
        /// <returns>True if the result exists</returns>
        public bool CoverityResultsExist(int buildRecordId, string buildTarget)
        {
            return context.CoverityResults.Any(cr => cr.BuildRecordId == buildRecordId && cr.BuildTarget == buildTarget);
        }

        /// <summary>
        /// Get the coverity results by build record id
        /// </summary>
        /// <param name="buildRecordId">The id of the build record</param>
        /// <returns>Coverity results</returns>
        public int? GetFailureCount(int buildRecordId)
        {
            var results = context
                .CoverityResults.AsNoTracking()
                .Include(r => r.CoverityFailures)
                .Where(cr => cr.BuildRecordId == buildRecordId);
            if (results.Any())
            {
                return null;
            }
            return results.SelectMany(r => r.CoverityFailures).Select(f => f.Cid).Distinct().Count();
        }
    }
}
