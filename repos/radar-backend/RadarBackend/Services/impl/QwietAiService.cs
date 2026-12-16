using RadarBackend.Exceptions.impl;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Bom;
using RadarBackend.Models.Local.QwietAi;
using RadarBackend.Models.Output.QwietAi;
using RadarBackend.Repositories;

namespace RadarBackend.Services.impl
{
    public class QwietAiService(IQwietAiRepository _qwietRepository, IBomRepository _bomRepository, IBuildRepository _buildRepository)
        : IQwietAiService
    {
        /// <summary>
        /// Create a qwiet AI scan
        /// </summary>
        /// <param name="scan">The scan model to create</param>
        /// <returns>The created scan dto</returns>
        public QwietAiScanDto CreateScan(QwietAiScanModel scan)
        {
            FlatSourceCode? sourceCode = null;
            if (_buildRepository.GetBuildRecordByBuildRecordId(scan.BuildRecordId) == null)
            {
                throw new BuildNotFoundException(scan.BuildRecordId);
            }
            if (scan.SourceCodeId != null)
            {
                sourceCode = _bomRepository.GetSourceCode((int)scan.SourceCodeId);
                if (sourceCode == null)
                {
                    throw new NotFoundException("source code", (int)scan.SourceCodeId);
                }
            }

            var createdScan = _qwietRepository.Create(
                new QwietAiScan
                {
                    AppName = scan.AppName,
                    Id = scan.Id,
                    Branch = scan.Branch,
                    BuildRecordId = scan.BuildRecordId,
                    SourceCodeId = scan.SourceCodeId,
                    Location = scan.Location,
                    Timestamp = scan.Timestamp,
                }
            );

            var flatScan = new FlatQwietAiScan
            {
                QwietAiScan = createdScan,
                SourceCode = sourceCode?.SourceCode,
                GithubInstance = sourceCode?.GithubInstance,
            };
            return QwietAiScanDto.Create(flatScan);
        }

        /// <summary>
        /// Get a list of scans per build record
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <returns>List of scans</returns>
        public IEnumerable<QwietAiScanDto> GetScans(int buildRecordId) =>
            _qwietRepository.GetScans(buildRecordId).Select(QwietAiScanDto.Create);
    }
}
