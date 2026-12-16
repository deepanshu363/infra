using RadarBackend.Models.Entities;
using RadarBackend.Models.Output.InterOp;
using RadarBackend.Repositories;

namespace RadarBackend.Services.impl
{
    public class InterOpService(IInterOpRepository _interOpRepository) : IInterOpService
    {
        /// Lookup the ID of an InterOp test suite in the database
        /// </summary>
        /// <param name="testSuiteName">The name of the test suite</param>
        /// <returns>The ID of the InterOp test suite in the database, -1 if not found or an error occurs</returns>
        public int LookupInterOpTestSuiteId(int testRecordId, string testSuiteName)
        {
            return _interOpRepository.GetInterOpTestSuiteId(testRecordId, testSuiteName);
        }

        /// <summary>
        /// Check for a valid InterOp test result
        /// </summary>
        /// <param name="result">The InterOp test result passed</param>
        /// <returns>True if this is a valid test result, false otherwise</returns>
        public bool CheckForValidInterOpTestResult(string result)
        {
            result = result.ToLower();

            if (result == "passed")
                return true;
            if (result == "failed")
                return true;

            return false;
        }

        /// <summary>
        /// Get InterOp test results
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <returns>InterOp test results</returns>
        public IEnumerable<InterOpTestRecordDto> GetInterOpTestResultsByBuildId(int buildRecordId)
        {
            return _interOpRepository
                .GetInterOpTestResultsByBuildId(buildRecordId)
                .GroupBy(
                    r => InterOpTestRecordDto.Create(r.TestRecord),
                    (testRecord, group) =>
                    {
                        testRecord.Suites = group.Where(r => r.TestSuite != null).Select(s => InterOpTestSuiteDto.Create(s.TestSuite));
                        return testRecord;
                    }
                );
        }

        /// <summary>
        /// Save an interop test record
        /// </summary>
        /// <param name="newTestRecord">The record to be saved</param>
        /// <returns>The id of the new record</returns>
        public int SaveInterOpTestRecord(InterOpTestRecord newTestRecord)
        {
            return _interOpRepository.SaveInterOpTestRecord(newTestRecord);
        }

        /// <summary>
        /// Save an interop test suite
        /// </summary>
        /// <param name="newTestSuiteRecord">The test suiterecord to be saved</param>
        /// <returns>The id of the new record</returns>
        public void SaveInterOpTestSuite(InterOpTestSuite newTestSuiteRecord)
        {
            _interOpRepository.SaveInterOpTestSuite(newTestSuiteRecord);
        }

        /// <summary>
        /// Update an interOp test record with a result
        /// </summary>
        /// <param name="testRecordId">The id of the record to be updated</param>
        /// <param name="testResult">The test result</param>
        public void UpdateInterOpTestResult(int testRecordId, string testResult)
        {
            _interOpRepository.UpdateInterOpTestResult(testRecordId, testResult);
        }

        /// <summary>
        /// Update an interOp test suite record with a result
        /// </summary>
        /// <param name="testSuiteId">The id of the test suite record to be updated</param>
        /// <param name="testResult">The test result</param>
        /// <returns>void</returns>
        public void UpdateInterOpTestSuiteResult(int testSuiteId, string testResult)
        {
            _interOpRepository.UpdateInterOpTestSuiteResult(testSuiteId, testResult);
        }

        /// <summary>
        /// Update an interOp test suite record with a result
        /// </summary>
        /// <param name="testSuiteId">The id of the test suite record to be updated</param>
        /// <param name="passed">The number of passed test cases</param>
        /// <param name="failed">The number of failed test cases</param>
        /// <param name="testResult">The test result</param>
        /// <returns>void</returns>
        public void UpdateInterOpTestSuiteResult(int testSuiteId, int passed, int failed, string testResult)
        {
            _interOpRepository.UpdateInterOpTestSuiteResult(testSuiteId, passed, failed, testResult);
        }

        /// <summary>
        /// Check if the test record exists
        /// </summary>
        /// <param name="id">The test record id</param>
        /// <returns>Whether the test record exists</returns>
        public bool InterOpTestRecordExists(int id)
        {
            return _interOpRepository.InterOpTestRecordExists(id);
        }
    }
}
