using NSubstitute;
using RadarBackend.Controllers;
using RadarBackend.Exceptions.impl;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Output.InterOp;
using RadarBackend.Services;

namespace RadarTests.Controllers
{
    public class InterOpControllerTest
    {
        private class TestBundle
        {
            public required IInterOpService InteropService { get; set; }
            public required ITestService TestService { get; set; }
            public required InterOpController Controller { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var interopService = Dependencies.GetInstance<IInterOpService>();
            var testService = Dependencies.GetInstance<ITestService>();
            return new TestBundle
            {
                InteropService = interopService,
                TestService = testService,
                Controller = new InterOpController(interopService, testService),
            };
        }

        #region Unit Tests for InterOpTestRecord

        [Test]
        public void InterOpTestRecordInvalidPlatform()
        {
            var bundle = GetBundle();
            var data = InteropMocks.GetTestRecordModel("test architecture", "invalid");
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.InterOpTestRecord(data));
            Assert.AreEqual("Invalid test platform 'invalid'.", ex.Message);
        }

        [Test]
        public void InterOpTestRecordInvalidArchitecture()
        {
            var bundle = GetBundle();
            var data = InteropMocks.GetTestRecordModel("invalid");
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.InterOpTestRecord(data));
            Assert.AreEqual("Invalid test architecture 'invalid'.", ex.Message);
        }

        [Test]
        public void InterOpTestRecordSuccess()
        {
            var bundle = GetBundle();
            var data = InteropMocks.GetTestRecordModel();
            var actual = bundle.Controller.InterOpTestRecord(data);
            JsonAssert.AreEqual(new InterOpTestRecordIdDto { InterOpTestRecordId = 5504 }, actual);
            bundle.InteropService.Received().SaveInterOpTestSuite(Arg.Is<InterOpTestSuite>(s => s.InterOpTestRecordId == 5504));
        }

        #endregion

        #region Unit Tests for InterOpTestRecordResult

        [Test]
        public void InterOpTestRecordInvalidResult()
        {
            var bundle = GetBundle();
            var data = InteropMocks.GetTestRecordResultModel(5501, "invalid");
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.InterOpTestRecordResult(data));
            Assert.AreEqual("Invalid test record result 'invalid', use one of Passed, Failed or Pending.", ex.Message);
        }

        [Test]
        public void InterOpTestRecordNotFound()
        {
            var bundle = GetBundle();
            var data = InteropMocks.GetTestRecordResultModel(0);
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.InterOpTestRecordResult(data));
            Assert.AreEqual("The test record with id '0' was not found.", ex.Message);
        }

        [Test]
        public void InterOpTestRecordResultSuccess()
        {
            var bundle = GetBundle();
            var data = InteropMocks.GetTestRecordResultModel();
            bundle.Controller.InterOpTestRecordResult(data);
            bundle.InteropService.Received().UpdateInterOpTestResult(5501, "test result");
        }

        #endregion

        #region Unit Tests for InterOpTestCaseResult

        [Test]
        public void InterOpTestCaseResultNotFound()
        {
            var bundle = GetBundle();
            var data = InteropMocks.GetTestCaseResultModel(0);
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.InterOpTestCaseResult(data));
            Assert.AreEqual("The test suite with name 'test suite name' was not found.", ex.Message);
        }

        [Test]
        public void InterOpTestCaseResultInvalidResult()
        {
            var bundle = GetBundle();
            var data = InteropMocks.GetTestCaseResultModel(5501, "invalid");
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.InterOpTestCaseResult(data));
            Assert.AreEqual("Invalid test case result 'invalid', use one of Passed or Failed.", ex.Message);
        }

        [Test]
        public void InterOpTestCaseResultSuccess()
        {
            var bundle = GetBundle();
            var data = InteropMocks.GetTestCaseResultModel();
            bundle.Controller.InterOpTestCaseResult(data);
            bundle.InteropService.Received().UpdateInterOpTestSuiteResult(5601, "test result");
        }

        #endregion

        #region Unit Tests for InterOpTestSuiteResult

        [Test]
        public void InterOpTestSuiteResultNotFound()
        {
            var bundle = GetBundle();
            var data = InteropMocks.GetTestSuiteResultModel(0);
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.InterOpTestSuiteResult(data));
            Assert.AreEqual("The test suite with name 'test suite name' was not found.", ex.Message);
        }

        [Test]
        public void InterOpTestSuiteResultInvalidResult()
        {
            var bundle = GetBundle();
            var data = InteropMocks.GetTestSuiteResultModel(5501, "invalid");
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.InterOpTestSuiteResult(data));
            Assert.AreEqual("Invalid test case result 'invalid', use one of Passed or Failed.", ex.Message);
        }

        [Test]
        public void InterOpTestSuiteResultSuccess()
        {
            var bundle = GetBundle();
            var data = InteropMocks.GetTestSuiteResultModel();
            bundle.Controller.InterOpTestSuiteResult(data);
            bundle.InteropService.Received().UpdateInterOpTestSuiteResult(5601, 1, 2, "test result");
        }

        #endregion

        #region Unit Tests for InterOpTestResults

        [Test]
        public void InterOpTestResultsSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.InterOpTestResults(5501);
            JsonAssert.AreEqual(InteropMocks.GetTestRecordDtos(), actual);
        }

        #endregion
    }
}
