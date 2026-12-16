using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Output.Protex
{
    public class ProtexResultDto : Dto<int>
    {
        public int ID { get; set; }
        public int BuildRecordID { get; set; }
        public int FilesAnalyzed { get; set; }
        public int FilesSkipped { get; set; }
        public string ProjectID { get; set; }
        public int PendingID { get; set; }
        public string URL { get; set; }
        public int NoDiscoveries { get; set; }
        public string RepoScanned { get; set; }
        public int DiscoveredComponents { get; set; }
        public int TotalComponents { get; set; }
        public int TotalLicenses { get; set; }
        public int PendingReview { get; set; }
        public int LicenseViolations { get; set; }

        public override int Identity() => ID;

        public static ProtexResultDto Create(ProtexResult result) =>
            new ProtexResultDto
            {
                ID = result.Id,
                BuildRecordID = result.BuildRecordId,
                FilesAnalyzed = result.FilesAnalyzed,
                FilesSkipped = result.FilesSkipped,
                ProjectID = result.ProjectId,
                PendingID = result.PendingId,
                URL = result.Url,
                NoDiscoveries = result.NoDiscoveries,
                RepoScanned = result.RepoScanned,
                DiscoveredComponents = result.DiscoveredComponents,
                TotalComponents = result.TotalComponents,
                TotalLicenses = result.TotalLicenses,
                PendingReview = result.PendingReview,
                LicenseViolations = result.LicenseViolations,
            };
    }
}
