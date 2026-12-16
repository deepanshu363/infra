using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.KPI;
using RadarBackend.Models.Output.Verdir;

namespace RadarBackend.Mocks
{
    public class VerDirMocks
    {
        public static VerDirModel GetVerDirModel(int buildrecord_id = 3401) =>
            new VerDirModel
            {
                BuildNumber = 100,
                BuildRecordID = buildrecord_id,
                FailureCount = 2,
                FailureList = new VerDirFailureModel[]
                {
                    new VerDirFailureModel { Errors = new string[] { "test 1", " test 2" }, File = "test" },
                },
                FilesAnalyzed = 3,
                Status = "passed",
            };

        public static IEnumerable<FlatVerdirFailure> GetFlatVerdirFailures() =>
            [
                new FlatVerdirFailure
                {
                    Failure = new VerDirFailure
                    {
                        VerDirFailureId = 4901,
                        Error = "oops 2",
                        FilePath = "/path/to/file/2",
                    },
                    Result = new VerDirResult
                    {
                        VerDirId = 4801,
                        BuildRecordId = 3401,
                        FileAnalyzed = 1,
                        FailureCount = 2,
                        Status = "test status",
                    },
                },
                new FlatVerdirFailure
                {
                    Failure = new VerDirFailure
                    {
                        VerDirFailureId = 4902,
                        Error = "oops 1",
                        FilePath = "/path/to/file/1",
                    },
                    Result = new VerDirResult
                    {
                        VerDirId = 4801,
                        BuildRecordId = 3401,
                        FileAnalyzed = 1,
                        FailureCount = 2,
                        Status = "test status",
                    },
                },
            ];

        public static IEnumerable<VerdirResultDto> GetVerdirResultDtos() =>
            [
                new VerdirResultDto
                {
                    VerdirId = 4801,
                    BuildRecordId = 3401,
                    FailureList = new List<VerdirFailureDto>
                    {
                        new VerdirFailureDto
                        {
                            VerDirFailureId = 4901,
                            Error = "oops 2",
                            FilePath = "/path/to/file/2",
                        },
                        new VerdirFailureDto
                        {
                            VerDirFailureId = 4902,
                            Error = "oops 1",
                            FilePath = "/path/to/file/1",
                        },
                    },
                    FilesAnalyzed = 1,
                    FailureCount = 2,
                    Status = "test status",
                },
            ];
    }
}
