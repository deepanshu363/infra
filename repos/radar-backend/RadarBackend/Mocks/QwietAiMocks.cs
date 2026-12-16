using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.QwietAi;
using RadarBackend.Models.Output.QwietAi;

namespace RadarBackend.Mocks
{
    public class QwietAiMocks
    {
        public static QwietAiScan GetQwietAiScan(int id = 3301, int buildRecordId = 3401, int? sourceCodeId = 3501) =>
            new QwietAiScan
            {
                Id = id,
                AppName = $"test appName {id}",
                Branch = $"test branch {id}",
                Location = $"test location {id}",
                Timestamp = new DateTime(1999, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                BuildRecordId = buildRecordId,
                SourceCodeId = sourceCodeId,
            };

        public static IEnumerable<QwietAiScan> GetQwietAiScans() =>
            [GetQwietAiScan(3301, 3401, 3501), GetQwietAiScan(3302, 3402, 3502), GetQwietAiScan(3303, 3403, 3503)];

        public static FlatQwietAiScan GetFlatQwietAiScan(
            int id = 3301,
            int buildRecordId = 3401,
            int sourceCodeId = 3501,
            int githubId = 1101
        ) =>
            new FlatQwietAiScan
            {
                QwietAiScan = GetQwietAiScan(id, buildRecordId),
                SourceCode = SourceCodeMocks.GetSourceCode(sourceCodeId),
                GithubInstance = GithubMocks.GetInstance(githubId),
            };

        public static IEnumerable<FlatQwietAiScan> GetFlatQwietAiScans(int buildRecordId = 3401) =>
            [GetFlatQwietAiScan(3301, buildRecordId), GetFlatQwietAiScan(3302, buildRecordId), GetFlatQwietAiScan(3303, buildRecordId)];

        public static QwietAiScanDto GetScanDto(int id = 3301, int buildRecordId = 3401, int sourceCodeId = 3501)
        {
            var flatScan = GetFlatQwietAiScan(id, buildRecordId, sourceCodeId, 1101);

            return QwietAiScanDto.Create(flatScan);
        }

        public static IEnumerable<QwietAiScanDto> GetScanDtos() => [GetScanDto(3301), GetScanDto(3302), GetScanDto(3303)];

        public static QwietAiScanModel GetQwietAiScanModel(int id = 3301, int buildRecordId = 3401, int sourceCodeId = 3501) =>
            new QwietAiScanModel
            {
                Id = id,
                AppName = $"test appName {id}",
                Branch = $"test branch {id}",
                Location = $"test location {id}",
                Timestamp = new DateTime(1999, 1, 1, 0, 0, 0, DateTimeKind.Utc),
                BuildRecordId = buildRecordId,
                SourceCodeId = sourceCodeId,
            };
    }
}
