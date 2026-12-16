using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.InterOp;
using RadarBackend.Models.Output.InterOp;

namespace RadarBackend.Mocks
{
    public class InteropMocks
    {
        public static InterOpTestRecord GetTestRecord(int id = 5501) =>
            new InterOpTestRecord
            {
                Architecture = $"test architecture {id}",
                Id = id,
                Platform = $"test platform {id}",
                Result = "passed",
                Type = $"test type {id}",
                Url = $"http://interop.example.com/{id}/",
            };

        public static InterOpTestSuite GetTestSuite(int id = 5601) =>
            new InterOpTestSuite
            {
                Id = id,
                Name = $"test suite name {id}",
                Failed = 1,
                Passed = 2,
                Result = $"test suite result {id}",
                TotalNumberOfTests = 3,
            };

        public static IEnumerable<FlatInterOpTestRecord> GetFlatTestRecords() =>
            [new FlatInterOpTestRecord { TestRecord = GetTestRecord(), TestSuite = GetTestSuite() }];

        public static IEnumerable<InterOpTestRecordDto> GetTestRecordDtos() =>
            [
                new InterOpTestRecordDto
                {
                    Architecture = "test architecture 5501",
                    Id = 5501,
                    Platform = "test platform 5501",
                    Result = "passed",
                    Suites =
                    [
                        new InterOpTestSuiteDto
                        {
                            Id = 5601,
                            Name = "test suite name 5601",
                            Failed = 1,
                            Passed = 2,
                            Result = "test suite result 5601",
                            TotalTests = 3,
                        },
                    ],
                    Type = "test type 5501",
                    URL = "http://interop.example.com/5501/",
                },
            ];

        public static InterOpTestRecordModel GetTestRecordModel(
            string architecture = "test architecture",
            string platform = "test platform"
        ) =>
            new InterOpTestRecordModel
            {
                Architecture = architecture,
                BuildRecordID = 3401,
                Platform = platform,
                Suites =
                [
                    new InterOpTestSuiteModel { TestSuiteName = "test suite name 5601", TotalNumberOfTests = 2 },
                    new InterOpTestSuiteModel { TestSuiteName = "test suite name 5602", TotalNumberOfTests = 3 },
                ],
                TestType = "ut",
                URL = "http://interop.example.com/",
            };

        public static InterOpTestRecordResultModel GetTestRecordResultModel(int id = 5501, string result = "test result") =>
            new InterOpTestRecordResultModel { TestRecordID = id, TestResult = result };

        public static InterOpTestCaseResultModel GetTestCaseResultModel(
            int id = 5501,
            string result = "test result",
            string suite = "test suite name"
        ) =>
            new InterOpTestCaseResultModel
            {
                TestCaseResult = result,
                TestRecordId = id,
                TestSuiteName = suite,
            };

        public static InterOpTestSuiteResultModel GetTestSuiteResultModel(
            int id = 5501,
            string result = "test result",
            string suite = "test suite name"
        ) =>
            new InterOpTestSuiteResultModel
            {
                TestRecordId = id,
                TestSuiteName = suite,
                Result = result,
                Passed = 1,
                Failed = 2,
            };
    }
}
