using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.InterOp;

namespace RadarBackend.Repositories
{
    public interface IInterOpRepository
    {
        int GetInterOpTestSuiteId(int testRecordId, string testSuiteName);
        IEnumerable<FlatInterOpTestRecord> GetInterOpTestResultsByBuildId(int BuildRecordId);
        int SaveInterOpTestRecord(InterOpTestRecord newTestRecord);
        void SaveInterOpTestSuite(InterOpTestSuite newTestSuiteRecord);
        void UpdateInterOpTestResult(int testRecordId, string testResult);
        void UpdateInterOpTestSuiteResult(int testSuiteId, string testResult);
        void UpdateInterOpTestSuiteResult(int testSuiteId, int passed, int failed, string testResult);
        IEnumerable<InterOpTestRecord> GetInterOpTestRecordByBuildRecordId(int buildRecordId);
        bool InterOpTestRecordExists(int id);
        int GetProductIdForTestRecord(int testRecordId);
    }
}
