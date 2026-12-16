using RadarBackend.Models.Entities;
using RadarBackend.Models.Output.Test;

namespace RadarBackend.Services
{
    public interface ITestService
    {
        int LookupTestSuiteId(int testRecordId, string testSuiteName);
        void SaveTestRecord(TestRecord dbRecord);
        void SaveTestSuite(TestSuite dbRecord);
        bool CheckForValidPlatformValue(string value);
        bool CheckForValidArchitectureValue(string value);
        bool CheckForValidTestResult(string result);
        bool UpdateTestResult(int testRecordId, string testResult);
        void SaveTestCaseResult(TestCaseResult dbRecord);
        IEnumerable<TestRecordDto> GetTestRecords(int buildRecordId);
    }
}
