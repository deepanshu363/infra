using NSubstitute;
using RadarBackend.Controllers;
using RadarBackend.Exceptions.impl;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Output.Test;
using RadarBackend.Services;

namespace RadarTests.Controllers
{
    public class TestControllerTest
    {
        private class TestBundle
        {
            public required ITestService Service { get; set; }
            public required TestController Controller { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var service = Dependencies.GetInstance<ITestService>();
            return new TestBundle { Service = service, Controller = new TestController(service) };
        }

        #region Unit Tests for TestRecord

        [Test]
        public void TestRecordInvalidPlatform()
        {
            var bundle = GetBundle();
            var data = TestMocks.GetTestRecordModel("invalid");
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.TestRecord(data));
            Assert.AreEqual("Invalid test platform value: 'invalid'.", ex.Message);
        }

        [Test]
        public void TestRecordInvalidArchitecture()
        {
            var bundle = GetBundle();
            var data = TestMocks.GetTestRecordModel("test platform", "invalid");
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.TestRecord(data));
            Assert.AreEqual("Invalid test architecture value: 'invalid'.", ex.Message);
        }

        [Test]
        public void TestRecordInvalidResult()
        {
            var bundle = GetBundle();
            var data = TestMocks.GetTestRecordModel("test platform", "test architecture", "invalid");
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.TestRecord(data));
            Assert.AreEqual("Invalid test record result 'invalid', use one of Passed, Failed or Pending.", ex.Message);
        }

        [Test]
        public void TestRecordSuccess()
        {
            var bundle = GetBundle();
            var data = TestMocks.GetTestRecordModel();
            var actual = bundle.Controller.TestRecord(data);
            JsonAssert.AreEqual(new TestRecordIdDto { TestRecordId = 0 }, actual);
        }

        #endregion

        #region Unit Tests for TestRecordResult

        [Test]
        public void TestRecordResultInvalidResult()
        {
            var bundle = GetBundle();
            var data = TestMocks.GetTestRecordResultModel(5201, "invalid");
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.TestRecordResult(data));
            Assert.AreEqual("Invalid test record result 'invalid', use one of Passed, Failed or Pending.", ex.Message);
        }

        [Test]
        public void TestRecordResultNotFound()
        {
            var bundle = GetBundle();
            var data = TestMocks.GetTestRecordResultModel(0);
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.TestRecordResult(data));
            Assert.AreEqual("The test record with id '0' was not found.", ex.Message);
        }

        [Test]
        public void TestRecordResultSuccess()
        {
            var bundle = GetBundle();
            var data = TestMocks.GetTestRecordResultModel();
            bundle.Controller.TestRecordResult(data);
            bundle.Service.Received().UpdateTestResult(5201, "test result");
        }

        #endregion

        #region Unit Tests for TestResults

        [Test]
        public void TestResultsSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.TestResults(3401);
            JsonAssert.AreEqual(TestMocks.GetTestResultDtos(), actual);
        }

        #endregion

        #region Unit Tests for TestCaseResult

        [Test]
        public void TestCaseResultNotFound()
        {
            var bundle = GetBundle();
            var data = TestMocks.GetTestCaseResultModel(0);
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.TestCaseResult(data));
            Assert.AreEqual("The test suite with name 'test suite name' was not found.", ex.Message);
        }

        [Test]
        public void TestCaseResultSuccess()
        {
            var bundle = GetBundle();
            var data = TestMocks.GetTestCaseResultModel();
            bundle.Controller.TestCaseResult(data);
            bundle.Service.Received().SaveTestCaseResult(Arg.Is<TestCaseResult>(r => r.TestSuiteId == 5301));
        }

        #endregion
    }
}
