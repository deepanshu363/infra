using RadarBackend.Configuration;
using RadarBackend.Libraries;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Output.Test;
using RadarBackend.Repositories;

namespace RadarBackend.Services.impl
{
    public class TestService(
        IBackendHelper backendHelper,
        IRadarConfiguration radarConfiguration,
        ISystemRepository systemRepository,
        ITestRepository testRepository
    ) : ITestService
    {
        /// <summary>
        /// Lookup the ID of a test suite in the database
        /// </summary>
        /// <param name="testRecordId">The test record id</param>
        /// <param name="testSuiteName">The name of the test suite</param>
        /// <returns>The ID of the test suite in the database, -1 if not found or an error occurs</returns>
        public int LookupTestSuiteId(int testRecordId, string testSuiteName)
        {
            var testSuite = testRepository.GetTestSuite(testSuiteName, testRecordId);
            if (testSuite == null)
            {
                return -1;
            }
            return testSuite.TestSuiteId;
        }

        /// <summary>
        /// Saves a test record
        /// </summary>
        /// <param name="dbRecord">The test record to be saved</param>
        /// <returns>void</returns>
        public void SaveTestRecord(TestRecord dbRecord)
        {
            testRepository.SaveTestRecord(dbRecord);
        }

        /// <summary>
        /// Saves a test suite
        /// </summary>
        /// <param name="dbRecord">The test suite to be saved</param>
        /// <returns>void</returns>
        public void SaveTestSuite(TestSuite dbRecord)
        {
            testRepository.SaveTestSuite(dbRecord);
        }

        /// <summary>
        /// Check for a valid test platform value
        /// </summary>
        /// <param name="value">The value passed</param>
        /// <returns>True if this is a valid test platform, false otherwise</returns>
        public bool CheckForValidPlatformValue(string value)
        {
            var domain = int.Parse(radarConfiguration.ValidOSPlatformValuesDomain);
            return systemRepository.CheckForValidPlatformValue(value, domain);
        }

        /// <summary>
        /// Check for a valid test architecture value
        /// </summary>
        /// <param name="value">The value passed</param>
        /// <returns>True if this is a valid test architecture, false otherwise</returns>
        public bool CheckForValidArchitectureValue(string value)
        {
            return backendHelper.CheckForValidArchitectureValue(value);
        }

        /// <summary>
        /// Check for a valid test result
        /// </summary>
        /// <param name="result">The test result passed</param>
        /// <returns>True if this is a valid test result, false otherwise</returns>
        public bool CheckForValidTestResult(string result)
        {
            return backendHelper.CheckForValidTestResult(result);
        }

        /// <summary>
        /// Update test result
        /// </summary>
        /// <param name="testRecordId">The id of the test record</param>
        /// <param name="testResult">The result of the test</param>
        /// <returns>True if the record was updated successfully, else false</returns>
        public bool UpdateTestResult(int testRecordId, string testResult)
        {
            return testRepository.UpdateTestResult(testRecordId, testResult);
        }

        /// <summary>
        /// Saves a test case result
        /// </summary>
        /// <param name="dbRecord">The test case result to be saved</param>
        /// <returns>void</returns>
        public void SaveTestCaseResult(TestCaseResult dbRecord)
        {
            testRepository.SaveTestCaseResult(dbRecord);
        }

        /// <summary>
        /// Get a list of test records by build record id.
        /// The collection returned by the repository layer is flattened,
        /// so let's group them to create the nested data structure that
        /// is to be retruned from the api.
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <returns>List of Test Records</returns>
        public IEnumerable<TestRecordDto> GetTestRecords(int buildRecordId)
        {
            return testRepository
                .GetTestRecords(buildRecordId)
                .GroupBy(
                    r => TestRecordDto.Create(r.TestRecord),
                    (testRecord, group) =>
                    {
                        testRecord.TestSuites = group
                            .Where(r => r.TestSuite != null)
                            .GroupBy(
                                s => TestSuiteDto.Create(s.TestSuite),
                                (testSuite, group1) =>
                                {
                                    testSuite.TestCaseResults = group1
                                        .Where(t => t.TestCaseResult != null)
                                        .Select(t => TestCaseResultDto.Create(t.TestCaseResult));
                                    return testSuite;
                                }
                            );
                        return testRecord;
                    }
                );
        }
    }
}
