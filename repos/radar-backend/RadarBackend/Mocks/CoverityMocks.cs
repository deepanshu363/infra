using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.KPI;
using RadarBackend.Models.Output.Coverity;

namespace RadarBackend.Mocks
{
    public class CoverityMocks
    {
        public static CoverityModel GetCoverityModel(int buildrecord_id = 3401) =>
            new CoverityModel
            {
                BuildRecordID = buildrecord_id,
                URL = $"test_url_{buildrecord_id}",
                Duration = "100",
                FilesAnalyzed = 1,
                TotalLOCAnalyzed = 100,
                FunctionsAnalyzed = 1,
                PathsAnalyzed = 1,
                OutstandingDefects = 0,
            };

        public static IEnumerable<CoverityResultDto> GetCoverityResultDtos() =>
            [
                new CoverityResultDto
                {
                    CoverityResultId = 4801,
                    BuildRecordId = 3410,
                    FilesAnalyzed = 1,
                    TotalLOCAnalyzed = 2,
                    FunctionsAnalyzed = 3,
                    PathsAnalyzed = 4,
                    Duration = "1:00",
                    URL = "http://example.com/",
                    NewDefectsFound = 5,
                    OutstandingDefectsFound = 6,
                    BuildTarget = "Default",
                    DefectsList = new List<CoverityFailureDto>
                    {
                        new CoverityFailureDto
                        {
                            CoverityFailureId = 4901,
                            Cid = 102,
                            Severity = "test severity 1",
                            Classification = "test classification 1",
                            Impact = "test impact 1",
                            File = "test file 1",
                            Category = "test category 1",
                            Type = "test type 1",
                        },
                        new CoverityFailureDto
                        {
                            CoverityFailureId = 4902,
                            Cid = 202,
                            Severity = "test severity 2",
                            Classification = "test classification 2",
                            Impact = "test impact 2",
                            File = "test file 2",
                            Category = "test category 2",
                            Type = "test type 2",
                        },
                    },
                },
            ];

        public static IEnumerable<FlatCoverityFailure> GetFlatCoverityFailures() =>
            [
                new FlatCoverityFailure
                {
                    Failure = new CoverityFailure
                    {
                        CoverityFailureId = 4901,
                        Cid = 102,
                        Severity = "test severity 1",
                        Classification = "test classification 1",
                        Impact = "test impact 1",
                        File = "test file 1",
                        Category = "test category 1",
                        Type = "test type 1",
                    },
                    Result = new CoverityResult
                    {
                        CoverityResultId = 4801,
                        BuildRecordId = 3410,
                        FilesAnalyzed = 1,
                        TotalLocanalyzed = 2,
                        FunctionsAnalyzed = 3,
                        PathsAnalyzed = 4,
                        Duration = "1:00",
                        Url = "http://example.com/",
                        NewDefectsFound = 5,
                        OutstandingDefects = 6,
                        BuildTarget = "Default",
                    },
                },
                new FlatCoverityFailure
                {
                    Failure = new CoverityFailure
                    {
                        CoverityFailureId = 4902,
                        Cid = 202,
                        Severity = "test severity 2",
                        Classification = "test classification 2",
                        Impact = "test impact 2",
                        File = "test file 2",
                        Category = "test category 2",
                        Type = "test type 2",
                    },
                    Result = new CoverityResult
                    {
                        CoverityResultId = 4801,
                        BuildRecordId = 3410,
                        FilesAnalyzed = 1,
                        TotalLocanalyzed = 2,
                        FunctionsAnalyzed = 3,
                        PathsAnalyzed = 4,
                        Duration = "1:00",
                        Url = "http://example.com/",
                        NewDefectsFound = 5,
                        OutstandingDefects = 6,
                        BuildTarget = "Default",
                    },
                },
            ];
    }
}
