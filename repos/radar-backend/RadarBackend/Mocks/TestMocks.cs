using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Test;
using RadarBackend.Models.Output.Test;

namespace RadarBackend.Mocks
{
    public class TestMocks
    {
        public static TestRecordModel GetTestRecordModel(
            string platform = "test platform",
            string architecture = "test architecture",
            string result = "test result"
        ) =>
            new TestRecordModel
            {
                Architecture = architecture,
                BuildRecordID = 3401,
                Platform = platform,
                Suites =
                [
                    new TestSuiteModel
                    {
                        TestSuiteName = "test suite name 1",
                        TotalNumberOfTests = 1,
                        TestCases = [],
                    },
                    new TestSuiteModel
                    {
                        TestSuiteName = "test suite name 2",
                        TotalNumberOfTests = 2,
                        TestCases =
                        [
                            new TestCaseModel { TestCaseName = "test case name 1", TestCaseResult = "pass" },
                            new TestCaseModel { TestCaseName = "testcase name 2", TestCaseResult = "fail" },
                        ],
                    },
                ],
                TestType = "ut",
                Result = result,
                URL = "http://test.example.com/",
            };

        public static TestRecordResultModel GetTestRecordResultModel(int id = 5201, string result = "test result") =>
            new TestRecordResultModel { TestRecordID = id, TestResult = result };

        public static IEnumerable<TestRecordDto> GetTestResultDtos() =>
            [
                new TestRecordDto
                {
                    TestRecordId = 5201,
                    BuildRecordId = 3401,
                    TestType = "ut",
                    URL = "http://test.example.com/",
                    Platform = "Windows 7 Enterprise",
                    Architecture = "x64",
                    Result = "passed",
                    TestSuites =
                    [
                        new TestSuiteDto
                        {
                            TestSuiteId = 5301,
                            TestRecordId = 5201,
                            TestSuiteName = "test suite name 5301",
                            TotalNumberOfTests = 1,
                            TestCaseResults =
                            [
                                new TestCaseResultDto
                                {
                                    TestResultId = 5401,
                                    Name = "test case 5401",
                                    Result = "passed",
                                },
                            ],
                        },
                    ],
                },
            ];

        public static TestCaseResultModel GetTestCaseResultModel(int id = 5201) =>
            new TestCaseResultModel
            {
                TestCaseName = "test case name",
                TestCaseResult = "passed",
                TestRecordId = id,
                TestSuiteName = "test suite name",
            };

        public static TestRecord GetTestRecord() =>
            new TestRecord
            {
                Architecture = "test architecture",
                BuildRecordId = 3401,
                Platform = "test platform",
                Result = "test result",
                TestRecordId = 5201,
                TestType = "test type",
                Url = "http://test.example.com/",
            };

        public static TestSuite GetTestSuite(int id = 5301) =>
            new TestSuite
            {
                TestSuiteId = id,
                TestSuiteName = $"test suite name {id}",
                TotalNumberOfTests = 3,
            };

        public static TestCaseResult GetTestCaseResult(int id = 5401) =>
            new TestCaseResult
            {
                Name = $"test case result {id}",
                TestResultId = id,
                Result = "test result",
            };
    }
}
