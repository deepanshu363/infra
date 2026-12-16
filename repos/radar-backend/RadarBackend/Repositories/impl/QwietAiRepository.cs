using Microsoft.EntityFrameworkCore;
using RadarBackend.Data;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.QwietAi;

namespace RadarBackend.Repositories.impl
{
    public class QwietAiRepository(BaseContext context) : IQwietAiRepository
    {
        /// <summary>
        /// Create a qwiet AI scan
        /// </summary>
        /// <param name="qwietScan">The scan to create</param>
        /// <returns>The created scan</returns>
        public QwietAiScan Create(QwietAiScan qwietScan)
        {
            context.QwietAiScans.Add(qwietScan);
            context.SaveChanges();
            return qwietScan;
        }

        /// <summary>
        /// Get a list of scans per build record
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <returns>List of flat scans</returns>
        public IEnumerable<FlatQwietAiScan> GetScans(int buildRecordId)
        {
            return (
                from QwietAIScan in context.QwietAiScans.AsNoTracking()

                join SourceCode in context.SourceCodes.AsNoTracking() on QwietAIScan.SourceCodeId equals SourceCode.Id into join1
                from SourceCode in join1.DefaultIfEmpty()

                join GithubInstance in context.GithubInstances.AsNoTracking()
                    on SourceCode.GithubInstanceId equals GithubInstance.Id
                    into join2
                from GithubInstance in join2.DefaultIfEmpty()

                where QwietAIScan.BuildRecordId == buildRecordId

                select new FlatQwietAiScan
                {
                    QwietAiScan = QwietAIScan,
                    GithubInstance = GithubInstance,
                    SourceCode = SourceCode,
                }
            ).ToList();
        }

        /// <summary>
        /// Get the number of QwietAI scans for the given build record ID
        /// </summary>
        /// <param name="buildRecordId">The build record id to search under</param>
        /// <returns>The number of QwietAI scans for the given build record ID</returns>
        public int? GetScanCount(int buildRecordId)
        {
            return context.QwietAiScans.AsNoTracking().Count(q => q.BuildRecordId == buildRecordId);
        }
    }
}
