using NSubstitute;
using RadarBackend.Mocks;
using RadarBackend.Repositories;
using RadarBackend.Services.impl;

namespace RadarTests.Services
{
    public class InterOpServiceTest
    {
        private class TestBundle
        {
            public required IInterOpRepository InteropRepository { get; set; }
            public required InterOpService Service { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var interopRepository = Dependencies.GetInstance<IInterOpRepository>();
            return new TestBundle { InteropRepository = interopRepository, Service = new InterOpService(interopRepository) };
        }

        #region Unit Tests for GetInterOpTestResultsByBuildId

        [Test]
        public void GetInterOpTestResultsByBuildId()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetInterOpTestResultsByBuildId(3401);
            JsonAssert.AreEqual(InteropMocks.GetTestRecordDtos(), actual);
        }

        #endregion

        #region Unit Tests for SaveInterOpTestRecord

        [Test]
        public void SaveInterOpTestRecord()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.SaveInterOpTestRecord(InteropMocks.GetTestRecord());
            Assert.AreEqual(5504, actual);
        }

        #endregion

        #region Unit Tests for SaveInterOpTestSuite

        [Test]
        public void SaveInterOpTestSuiteTest()
        {
            var bundle = GetBundle();
            var suite = InteropMocks.GetTestSuite();
            bundle.Service.SaveInterOpTestSuite(suite);
            bundle.InteropRepository.Received().SaveInterOpTestSuite(suite);
        }

        #endregion

        #region Unit Tests for UpdateInterOpTestSuiteResult

        [Test]
        public void UpdateInterOpTestSuiteResult()
        {
            var bundle = GetBundle();
            bundle.Service.UpdateInterOpTestSuiteResult(5601, "test result");
            bundle.InteropRepository.Received().UpdateInterOpTestSuiteResult(5601, "test result");
        }

        [Test]
        public void UpdateInterOpTestSuiteResultWithPassedAndFailed()
        {
            var bundle = GetBundle();
            bundle.Service.UpdateInterOpTestSuiteResult(5601, 1, 2, "test result");
            bundle.InteropRepository.Received().UpdateInterOpTestSuiteResult(5601, 1, 2, "test result");
        }

        #endregion

        #region Unit Tests for UpdateInterOpTestResult

        [Test]
        public void UpdateInterOpTestResult()
        {
            var bundle = GetBundle();
            bundle.Service.UpdateInterOpTestResult(5501, "test result");
            bundle.InteropRepository.Received().UpdateInterOpTestResult(5501, "test result");
        }

        #endregion

        #region Unit Tests for LookupInterOpTestSuiteId

        [Test]
        public void LookupInterOpTestSuiteId()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.LookupInterOpTestSuiteId(5501, "test suite name 5601");
            Assert.AreEqual(5601, actual);
        }

        #endregion

        #region Unit Tests for CheckForValidInterOpTestResult

        [Test]
        public void CheckForValidInterOpTestResultPassed()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.CheckForValidInterOpTestResult("passed");
            Assert.IsTrue(actual);
        }

        [Test]
        public void CheckForValidInterOpTestResultFailed()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.CheckForValidInterOpTestResult("failed");
            Assert.IsTrue(actual);
        }

        [Test]
        public void CheckForValidInterOpTestResultInvalid()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.CheckForValidInterOpTestResult("invalid");
            Assert.IsFalse(actual);
        }

        #endregion

        #region Unit Tests for InterOpTestRecordExists

        [Test]
        public void InterOpTestRecordExists()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.InterOpTestRecordExists(5501);
            JsonAssert.AreEqual(true, actual);
        }

        #endregion
    }
}
