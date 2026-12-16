using RadarBackend.Models.Entities;
using RadarBackend.Models.Output.InterOp;

namespace RadarBackend.Services
{
    public interface IInterOpService
    {
        int LookupInterOpTestSuiteId(int testRecordId, string testSuiteName);
        bool CheckForValidInterOpTestResult(string result);
        IEnumerable<InterOpTestRecordDto> GetInterOpTestResultsByBuildId(int buildRecordId);
        int SaveInterOpTestRecord(InterOpTestRecord newTestRecord);
        void SaveInterOpTestSuite(InterOpTestSuite newTestSuiteRecord);
        void UpdateInterOpTestResult(int testRecordId, string testResult);
        void UpdateInterOpTestSuiteResult(int testSuiteId, string testResult);
        void UpdateInterOpTestSuiteResult(int testSuiteId, int passed, int failed, string testResult);
        bool InterOpTestRecordExists(int id);
    }
}
