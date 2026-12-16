using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Output.Build
{
    public class HighLevelBuildReportDto
    {
        public int ProductId { get; set; }
        public int BuildRecordID { get; set; }
        public int BuildNumber { get; set; }
        public string Branch { get; set; }
        public string MileStone { get; set; }
        public string BuildResult { get; set; }
        public string BuildStartTime { get; set; }
        public int? OpenDefects { get; set; }
        public int? CoverityOutstandingDefects { get; set; }
        public int? VerDirFailures { get; set; }
        public int? QwietAiScans { get; set; }
        public string TestingResult { get; set; }
        public int? CodeCoverageScans { get; set; }
        public string InterTestOpResult { get; set; }
        public string Type { get; set; }
        public int ProtexScans { get; set; }
        public int Parameters { get; set; }
        public int Promotions { get; set; }
        public HighLevelBuildReportDependenciesDto Dependencies { get; set; }
        public BuildLinkDto Previous { get; set; }
        public BuildLinkDto Next { get; set; }

        public static HighLevelBuildReportDto Create(
            Product product,
            BuildRecord buildRecord,
            BuildRecord previous,
            BuildRecord next,
            string milestone,
            int? coverityFailures,
            int? verdirFailures,
            int? qwietAiScans,
            string testResult,
            int? codeCoverageScans,
            string interopTestResult,
            int protexScans,
            int upstreamDependencies,
            int downstreamDependencies
        ) =>
            new HighLevelBuildReportDto
            {
                ProductId = product.ProductId,
                BuildRecordID = buildRecord.BuildRecordId,
                BuildNumber = buildRecord.BuildNumber,
                Branch = buildRecord.Branch,
                MileStone = milestone,
                BuildResult = buildRecord.BuildResult,
                BuildStartTime = buildRecord.TimeStamp,
                OpenDefects = buildRecord.OpenProjectDefects,
                CoverityOutstandingDefects = coverityFailures,
                VerDirFailures = verdirFailures,
                QwietAiScans = qwietAiScans,
                TestingResult = testResult,
                CodeCoverageScans = codeCoverageScans,
                InterTestOpResult = interopTestResult,
                Type = buildRecord.Type,
                ProtexScans = protexScans,
                Parameters = buildRecord.BuildParameters.Count,
                Promotions = buildRecord.BuildMilestonesRecords.Count,
                Dependencies = new HighLevelBuildReportDependenciesDto
                {
                    Upstream = upstreamDependencies,
                    Downstream = downstreamDependencies,
                },
                Next = BuildLinkDto.Create(next),
                Previous = BuildLinkDto.Create(previous),
            };
    }
}
