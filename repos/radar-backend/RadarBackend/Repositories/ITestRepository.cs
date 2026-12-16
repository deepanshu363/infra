using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Test;

namespace RadarBackend.Repositories
{
    public interface ITestRepository
    {
        void SaveTestRecord(TestRecord dbRecord);
        void SaveTestSuite(TestSuite dbRecord);
        bool UpdateTestResult(int testRecordId, string testResult);
        void SaveTestCaseResult(TestCaseResult dbRecord);
        IEnumerable<FlatTestRecord> GetTestRecords(int buildRecordId);
        TestSuite? GetTestSuite(string testSuiteName, int testRecordId);
        string GetOverallTestResult(int buildRecordId);
        int GetProductIdForTestRecord(int testRecordId);
    }
}
