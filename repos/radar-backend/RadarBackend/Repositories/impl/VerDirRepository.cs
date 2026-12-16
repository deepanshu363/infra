using Microsoft.EntityFrameworkCore;
using RadarBackend.Data;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.KPI;

namespace RadarBackend.Repositories.impl
{
    public class VerDirRepository(BaseContext context) : IVerDirRepository
    {
        /// <summary>
        /// save VerDir result
        /// </summary>
        /// <param name="dbRecord">The VerDir result</param>
        public void SaveVerdirResult(VerDirResult dbRecord)
        {
            context.VerDirResults.Add(dbRecord);
            context.SaveChanges();
        }

        /// <summary>
        /// Get VerDir Results
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <returns>List of VerDir results</returns>
        public IEnumerable<FlatVerdirFailure> GetVerdirResults(int buildRecordId)
        {
            return (
                from Result in context.VerDirResults.AsNoTracking()
                join Failure in context.VerDirFailures.AsNoTracking() on Result.VerDirId equals Failure.VerDirId
                select new FlatVerdirFailure { Failure = Failure, Result = Result }
            ).ToList();
        }

        /// <summary>
        /// Returns the number of verdir failures for a build
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <returns>The number of failures or null if the scan was not exucuted</returns>
        public int? GetFailureCount(int buildRecordId)
        {
            return context.VerDirResults.AsNoTracking().SingleOrDefault(vdr => vdr.BuildRecordId == buildRecordId)?.FailureCount;
        }

        /// <summary>
        /// Check whether a verdir scan was executed for a build.
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <returns>True if a verdir scan was executed for the build, false otherwise.</returns>
        public bool VerdirResultsExist(int buildRecordId)
        {
            return context.VerDirResults.AsNoTracking().Any(vdr => vdr.BuildRecordId == buildRecordId);
        }
    }
}
