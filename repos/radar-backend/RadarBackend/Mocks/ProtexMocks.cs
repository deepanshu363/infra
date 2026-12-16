using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.KPI;
using RadarBackend.Models.Output.Protex;

namespace RadarBackend.Mocks
{
    public class ProtexMocks
    {
        public static ProtexResult GetProtexResult(int id = 4501, int build_record_id = 3401) =>
            new ProtexResult
            {
                Id = id,
                BuildRecordId = build_record_id,
                FilesAnalyzed = 10,
                FilesSkipped = 10,
                ProjectId = $"project {id}",
                PendingId = id,
                Url = $"http://protex.example.com/{id}",
                NoDiscoveries = 1,
                RepoScanned = $"Repos {id}",
                DiscoveredComponents = 1,
                TotalComponents = 1,
                TotalLicenses = 1,
                PendingReview = 1,
                LicenseViolations = 0,
            };

        public static IEnumerable<ProtexResult> GetProtexResults() =>
            [GetProtexResult(4501), GetProtexResult(4502), GetProtexResult(4503, 3403)];

        public static ProtexResultDto GetProtexResultDto(int id = 4501, int build_id = 3401) =>
            new ProtexResultDto
            {
                ID = id,
                BuildRecordID = build_id,
                FilesAnalyzed = 10,
                FilesSkipped = 10,
                ProjectID = $"project {id}",
                PendingID = id,
                URL = $"http://protex.example.com/{id}",
                NoDiscoveries = 1,
                RepoScanned = $"Repos {id}",
                DiscoveredComponents = 1,
                TotalComponents = 1,
                TotalLicenses = 1,
                PendingReview = 1,
                LicenseViolations = 0,
            };

        public static IEnumerable<ProtexResultDto> GetProtexResultDtos() => [GetProtexResultDto(4501), GetProtexResultDto(4502)];

        public static ProtexModel GetModel(int id = 4501) =>
            new ProtexModel
            {
                BuildRecordId = 3401,
                FilesAnalyzed = 10,
                FilesSkipped = 10,
                ProjectID = $"project {id}",
                PendingID = id,
                URL = $"http://protex.example.com/{id}",
                NoDiscoveries = 1,
                RepoScanned = $"Repos {id}",
                DiscoveredComponents = 1,
                TotalComponents = 1,
                TotalLicenses = 1,
                PendingReview = 1,
                LicenseViolations = 0,
            };
    };
}
