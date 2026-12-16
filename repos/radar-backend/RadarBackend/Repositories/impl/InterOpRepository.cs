using Microsoft.EntityFrameworkCore;
using RadarBackend.Data;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.InterOp;

namespace RadarBackend.Repositories.impl
{
    public class InterOpRepository(BaseContext context) : IInterOpRepository
    {
        /// <summary>
        /// Lookup the id of an InterOp test suite in the database
        /// </summary>
        /// <param name="testRecordId">The test record id</param>
        /// <param name="testSuiteName">The name of the test suite</param>
        /// <returns>The id of the InterOp test suite in the database, -1 if not found.</returns>
        public int GetInterOpTestSuiteId(int testRecordId, string testSuiteName)
        {
            var testSuite = context
                .InterOpTestSuites.AsNoTracking()
                .SingleOrDefault(ts => ts.Name.ToLower() == testSuiteName.ToLower() && ts.InterOpTestRecordId == testRecordId);
            if (testSuite == null)
            {
                return -1;
            }
            return testSuite.Id;
        }

        /// <summary>
        /// Get InterOp test results
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <returns>InterOp test results</returns>
        public IEnumerable<FlatInterOpTestRecord> GetInterOpTestResultsByBuildId(int buildRecordId)
        {
            return (
                from InterOpTestRecord in context.InterOpTestRecords.AsNoTracking()
                join InterOpTestSuites in context.InterOpTestSuites.AsNoTracking()
                    on InterOpTestRecord.Id equals InterOpTestSuites.InterOpTestRecordId
                    into Join1
                from InterOpTestSuite in Join1.DefaultIfEmpty()
                where InterOpTestRecord.BuildRecordId == buildRecordId
                select new FlatInterOpTestRecord { TestRecord = InterOpTestRecord, TestSuite = InterOpTestSuite }
            ).ToList();
        }

        /// <summary>
        /// Save an interop test record
        /// </summary>
        /// <param name="record">The record to be saved</param>
        /// <returns>The id of the new record</returns>
        public int SaveInterOpTestRecord(InterOpTestRecord record)
        {
            context.InterOpTestRecords.Add(record);
            context.SaveChanges();
            return record.Id;
        }

        /// <summary>
        /// Save an interop test suite
        /// </summary>
        /// <param name="record">The test suiterecord to be saved</param>
        public void SaveInterOpTestSuite(InterOpTestSuite record)
        {
            context.InterOpTestSuites.Add(record);
            context.SaveChanges();
        }

        /// <summary>
        /// Update an interOp test record with a result
        /// </summary>
        /// <param name="testRecordId">The id of the record to be updated</param>
        /// <param name="testResult">The test result</param>
        public void UpdateInterOpTestResult(int testRecordId, string testResult)
        {
            var record = context.InterOpTestRecords.Single(tr => tr.Id == testRecordId);
            record.Result = testResult;
            context.SaveChanges();
        }

        /// <summary>
        /// Update an interOp test suite record with a result
        /// </summary>
        /// <param name="testSuiteId">The id of the test suite record to be updated</param>
        /// <param name="testResult">The test result</param>
        /// <returns>void</returns>
        public void UpdateInterOpTestSuiteResult(int testSuiteId, string testResult)
        {
            var testSuite = context.InterOpTestSuites.Single(ts => ts.Id == testSuiteId);
            //If Passed then increment passed by 1
            testSuite.Passed = testResult.ToLower().Equals("passed") ? testSuite.Passed + 1 : testSuite.Passed;
            //If Failed then increment failed by 1
            testSuite.Failed = testResult.ToLower().Equals("failed") ? testSuite.Failed + 1 : testSuite.Failed;
            //If current status is failed leave as failed
            //Else check if new status is failed then update to failed
            //Else check to see if number of passed test cases is the same as total then update to passed else pending
            testSuite.Result =
                testSuite.Result.Equals("failed") ? testSuite.Result
                : testResult.ToLower().Equals("failed") ? testResult.ToLower()
                : testSuite.TotalNumberOfTests > testSuite.Passed ? "pending"
                : "passed";
            context.SaveChanges();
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
            var suite = context.InterOpTestSuites.Single(ts => ts.Id == testSuiteId);
            suite.Passed = passed;
            suite.Failed = failed;
            suite.Result = testResult;
            context.SaveChanges();
        }

        /// <summary>
        /// Get interOp test records by build record id
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <returns>list of InterOp Test Records</returns>
        public IEnumerable<InterOpTestRecord> GetInterOpTestRecordByBuildRecordId(int buildRecordId)
        {
            return context.InterOpTestRecords.AsNoTracking().Where(tr => tr.BuildRecordId == buildRecordId).ToList();
        }

        /// <summary>
        /// Check if the test record exists
        /// </summary>
        /// <param name="id">The test record id</param>
        /// <returns>Whether the test record exists</returns>
        public bool InterOpTestRecordExists(int id)
        {
            return context.InterOpTestRecords.AsNoTracking().Any(tr => tr.Id == id);
        }

        /// <summary>
        /// Get the product id for a test record
        /// </summary>
        /// <param name="testRecordId">The test record id</param>
        /// <returns>The product id or -1 if the test record is not found</returns>
        public int GetProductIdForTestRecord(int testRecordId)
        {
            return context
                .InterOpTestRecords.AsNoTracking()
                .Include(r => r.BuildRecord)
                .Where(r => r.Id == testRecordId)
                .Select(t => t.BuildRecord.ProductId)
                .SingleOrDefault(-1);
        }
    }
}
