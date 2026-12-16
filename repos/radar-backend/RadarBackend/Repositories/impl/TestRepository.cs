using Microsoft.EntityFrameworkCore;
using RadarBackend.Data;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Test;

namespace RadarBackend.Repositories.impl
{
    public class TestRepository(BaseContext context) : ITestRepository
    {
        /// <summary>
        /// Saves a test record
        /// </summary>
        /// <param name="dbRecord">The test record to be saved</param>
        /// <returns>void</returns>
        public void SaveTestRecord(TestRecord dbRecord)
        {
            context.TestRecords.Add(dbRecord);
            context.SaveChanges();
        }

        /// <summary>
        /// Saves a test suite
        /// </summary>
        /// <param name="dbRecord">The test suite to be saved</param>
        /// <returns>void</returns>
        public void SaveTestSuite(TestSuite dbRecord)
        {
            context.TestSuites.Add(dbRecord);
            context.SaveChanges();
        }

        /// <summary>
        /// Update test result
        /// </summary>
        /// <param name="testRecordId">The id of the test record</param>
        /// <param name="testResult">The result of the test</param>
        /// <returns>True if the record was updated successfully, else false</returns>
        public bool UpdateTestResult(int testRecordId, string testResult)
        {
            var rowToUpdate = context.TestRecords.SingleOrDefault(tr => tr.TestRecordId == testRecordId);
            if (rowToUpdate == null)
            {
                return false;
            }
            rowToUpdate.Result = testResult;
            context.SaveChanges();
            return true;
        }

        /// <summary>
        /// Saves a test case result
        /// </summary>
        /// <param name="record">The test case result to be saved</param>
        /// <returns>void</returns>
        public void SaveTestCaseResult(TestCaseResult record)
        {
            context.TestCaseResults.Add(record);
            context.SaveChanges();
        }

        /// <summary>
        /// Get a collection of test records by build record id,
        /// by performing a LEFT OUTER JOIN on the TestRecord,
        /// TestSuite and TestCaseResult tables.
        ///
        /// This is the most efficient way of accessing the database
        /// as we will retrieve all the records in a single query.
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <returns>A collection of flattened test records</returns>
        public IEnumerable<FlatTestRecord> GetTestRecords(int buildRecordId)
        {
            return (
                from TestRecord in context.TestRecords.AsNoTracking()
                join TestSuites in context.TestSuites.AsNoTracking() on TestRecord.TestRecordId equals TestSuites.TestRecordId into Join1
                from TestSuite in Join1.DefaultIfEmpty()
                join TestCaseResults in context.TestCaseResults.AsNoTracking()
                    on TestSuite.TestSuiteId equals TestCaseResults.TestSuiteId
                    into Join2
                from TestCaseResult in Join2.DefaultIfEmpty()
                where TestRecord.BuildRecordId == buildRecordId
                select new FlatTestRecord
                {
                    TestRecord = TestRecord,
                    TestSuite = TestSuite,
                    TestCaseResult = TestCaseResult,
                }
            ).ToList();
        }

        /// <summary>
        /// Get test suite by name and build record id
        /// </summary>
        /// <param name="testSuiteName">The test suite name</param>
        /// <param name="testRecordId">The test record id</param>
        /// <returns>Test suite</returns>
        public TestSuite? GetTestSuite(string testSuiteName, int testRecordId)
        {
            return context
                .TestSuites.AsNoTracking()
                .SingleOrDefault(ts => ts.TestSuiteName.ToLower() == testSuiteName.ToLower() && ts.TestRecordId == testRecordId);
        }

        /// <summary>
        /// Get the test result for a build
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <returns>The test result for a build</returns>
        public string GetOverallTestResult(int buildRecordId)
        {
            var records = context.TestRecords.AsNoTracking().Where(tr => tr.BuildRecordId == buildRecordId).ToList();
            if (!records.Any())
            {
                return string.Empty;
            }
            if (records.Any(r => r.Result?.ToLower() == "failed"))
                return "FAILED";
            if (records.Any(r => r.Result?.ToLower() == "pending"))
                return "PENDING";
            if (records.Any(r => r.Result?.ToLower() == "passed"))
                return "PASSED";
            return string.Empty;
        }

        /// <summary>
        /// Get the product id for a test record
        /// </summary>
        /// <param name="testRecordId">The test record id</param>
        /// <returns>The product id or -1 if the test record is not found</returns>
        public int GetProductIdForTestRecord(int testRecordId)
        {
            return context
                .TestRecords.AsNoTracking()
                .Include(r => r.BuildRecord)
                .Where(r => r.TestRecordId == testRecordId)
                .Select(t => t.BuildRecord.ProductId)
                .SingleOrDefault(-1);
        }
    }
}
