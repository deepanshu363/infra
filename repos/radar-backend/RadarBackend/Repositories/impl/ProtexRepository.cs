using Microsoft.EntityFrameworkCore;
using RadarBackend.Data;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.KPI;

namespace RadarBackend.Repositories.impl
{
    public class ProtexRepository(BaseContext context) : IProtexRepository
    {
        /// <summary>
        /// Add a protex result to a build
        /// </summary>
        /// <param name="model">The protex result</param>
        public void SaveProtexResult(ProtexModel model)
        {
            context.ProtexResults.Add(
                new ProtexResult
                {
                    BuildRecordId = model.BuildRecordId,
                    FilesAnalyzed = model.FilesAnalyzed,
                    FilesSkipped = model.FilesSkipped,
                    ProjectId = model.ProjectID,
                    PendingId = model.PendingID,
                    Url = model.URL,
                    NoDiscoveries = model.NoDiscoveries,
                    RepoScanned = model.RepoScanned,
                    DiscoveredComponents = model.DiscoveredComponents,
                    TotalComponents = model.TotalComponents,
                    TotalLicenses = model.TotalLicenses,
                    PendingReview = model.PendingReview,
                    LicenseViolations = model.LicenseViolations,
                }
            );
            context.SaveChanges();
        }

        /// <summary>
        /// Gets the protex results for a build.
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <returns>A list of protex results</returns>
        public IEnumerable<ProtexResult> GetProtexResults(int buildRecordId)
        {
            return context.ProtexResults.AsNoTracking().Where(pr => pr.BuildRecordId == buildRecordId).ToList();
        }

        /// <summary>
        /// Get the number of protex results for a build.
        /// </summary>
        /// <param name="buildRecordId">The id of the build record</param>
        /// <returns>The number of protex results</returns>
        public int GetProtexResultsCount(int buildRecordId)
        {
            return context.ProtexResults.AsNoTracking().Count(pr => pr.BuildRecordId == buildRecordId);
        }
    }
}
