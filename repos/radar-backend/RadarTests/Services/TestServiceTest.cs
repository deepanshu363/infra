using NSubstitute;
using RadarBackend.Configuration;
using RadarBackend.Libraries;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Test;
using RadarBackend.Models.Output.Test;
using RadarBackend.Repositories;
using RadarBackend.Services.impl;

namespace RadarTests.Services
{
    public class TestServiceTest
    {
        private class TestBundle
        {
            public required IBackendHelper BackendHelper { get; set; }
            public required IRadarConfiguration RadarConfiguration { get; set; }
            public required ISystemRepository SystemRepository { get; set; }
            public required ITestRepository TestRepository { get; set; }
            public required TestService Service { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var backendHelper = Dependencies.GetInstance<IBackendHelper>();
            var radarConfiguration = Dependencies.GetInstance<IRadarConfiguration>();
            var systemRepository = Dependencies.GetInstance<ISystemRepository>();
            var testRepository = Dependencies.GetInstance<ITestRepository>();
            return new TestBundle
            {
                BackendHelper = backendHelper,
                RadarConfiguration = radarConfiguration,
                SystemRepository = systemRepository,
                TestRepository = testRepository,
                Service = new TestService(backendHelper, radarConfiguration, systemRepository, testRepository),
            };
        }

        #region Unit Tests for LookupTestSuiteId

        [Test]
        public void LookupTestSuiteIdTestSuiteNotFoundTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.LookupTestSuiteId(0, "test suite name");
            Assert.AreEqual(-1, actual);
        }

        [Test]
        public void LookupTestSuiteIdSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.LookupTestSuiteId(5201, "test suite name");
            Assert.AreEqual(5301, actual);
        }

        #endregion

        #region Unit Tests for SaveTestRecord

        [Test]
        public void SaveTestRecordTest()
        {
            var bundle = GetBundle();
            var record = TestMocks.GetTestRecord();
            bundle.Service.SaveTestRecord(record);
            bundle.TestRepository.Received().SaveTestRecord(record);
        }

        #endregion

        #region Unit Tests for SaveTestSuite

        [Test]
        public void SaveTestSuiteTest()
        {
            var bundle = GetBundle();
            var suite = TestMocks.GetTestSuite();
            bundle.Service.SaveTestSuite(suite);
            bundle.TestRepository.Received().SaveTestSuite(suite);
        }

        #endregion

        #region Unit Tests for CheckForValidPlatformValue

        [Test]
        public void CheckForValidPlatformValueTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.CheckForValidPlatformValue("test platform");
            Assert.IsTrue(actual);
        }

        #endregion

        #region Unit Tests for CheckForValidArchitectureValue

        [Test]
        public void CheckForValidArchitectureValueTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.CheckForValidArchitectureValue("test architecture");
            Assert.IsTrue(actual);
        }

        #endregion

        #region Unit Tests for CheckForValidTestResult

        [Test]
        public void CheckForValidTestResultTest()
        {
            var bundle = GetBundle();
            bool actual = bundle.Service.CheckForValidTestResult("test result");
            Assert.IsTrue(actual);
        }

        #endregion

        #region Unit Tests for UpdateTestResult

        [Test]
        public void UpdateTestResultTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.UpdateTestResult(5201, "test result");
            Assert.IsTrue(actual);
        }

        #endregion

        #region Unit Tests for SaveTestCaseResult

        [Test]
        public void SaveTestCaseResultTest()
        {
            var bundle = GetBundle();
            var result = TestMocks.GetTestCaseResult();
            bundle.Service.SaveTestCaseResult(result);
            bundle.TestRepository.Received().SaveTestCaseResult(result);
        }

        #endregion

        #region Unit Tests for GetTestRecordByBuildId
        [Test]
        public void GetTestRecordByBuildIdTest()
        {
            var bundle = GetBundle();
            // Because the repository is doing a left outer join,
            // below we provide 3 records: one is complete and
            // the other 2 are missing progressively more data.
            bundle
                .TestRepository.GetTestRecords(5201)
                .Returns(a => new List<FlatTestRecord>
                {
                    new FlatTestRecord
                    {
                        TestRecord = new TestRecord
                        {
                            Architecture = "x86",
                            BuildRecordId = 1,
                            TestRecordId = 2,
                            TestType = "my type 1",
                            Url = "http://example.com/2",
                            Platform = "windows",
                            Result = "fail",
                        },
                    },
                    new FlatTestRecord
                    {
                        TestRecord = new TestRecord
                        {
                            Architecture = "x86",
                            BuildRecordId = 3,
                            TestRecordId = 4,
                            TestType = "my type 2",
                            Url = "http://example.com/4",
                            Platform = "windows",
                            Result = "pass",
                        },
                        TestSuite = new TestSuite
                        {
                            TestRecordId = 4,
                            TestSuiteId = 5,
                            TestSuiteName = "my suite 1",
                            TotalNumberOfTests = 0,
                        },
                    },
                    new FlatTestRecord
                    {
                        TestRecord = new TestRecord
                        {
                            Architecture = "x86",
                            BuildRecordId = 3,
                            TestRecordId = 4,
                            TestType = "my type 2",
                            Url = "http://example.com/4",
                            Platform = "windows",
                            Result = "pass",
                        },
                        TestSuite = new TestSuite
                        {
                            TestRecordId = 4,
                            TestSuiteId = 50,
                            TestSuiteName = "my suite 2",
                            TotalNumberOfTests = 0,
                        },
                    },
                    new FlatTestRecord
                    {
                        TestRecord = new TestRecord
                        {
                            Architecture = "x86",
                            BuildRecordId = 6,
                            TestRecordId = 7,
                            TestType = "my type 3",
                            Url = "http://example.com/7",
                            Platform = "windows",
                            Result = "pass",
                        },
                        TestSuite = new TestSuite
                        {
                            TestRecordId = 7,
                            TestSuiteId = 8,
                            TestSuiteName = "my suite 2",
                            TotalNumberOfTests = 2,
                        },
                        TestCaseResult = new TestCaseResult
                        {
                            TestResultId = 7,
                            Name = "my test 1",
                            Result = "pass",
                        },
                    },
                    new FlatTestRecord
                    {
                        TestRecord = new TestRecord
                        {
                            Architecture = "x86",
                            BuildRecordId = 6,
                            TestRecordId = 7,
                            TestType = "my type 3",
                            Url = "http://example.com/7",
                            Platform = "windows",
                            Result = "pass",
                        },
                        TestSuite = new TestSuite
                        {
                            TestRecordId = 7,
                            TestSuiteId = 8,
                            TestSuiteName = "my suite 2",
                            TotalNumberOfTests = 2,
                        },
                        TestCaseResult = new TestCaseResult
                        {
                            TestResultId = 9,
                            Name = "my test 2",
                            Result = "pending",
                        },
                    },
                });
            var actual = bundle.Service.GetTestRecords(5201).ToList();
            var expected = new List<TestRecordDto>
            {
                new TestRecordDto
                {
                    Architecture = "x86",
                    BuildRecordId = 1,
                    Platform = "windows",
                    Result = "FAIL",
                    TestRecordId = 2,
                    TestType = "my type 1",
                    URL = "http://example.com/2",
                    TestSuites = new List<TestSuiteDto>(),
                },
                new TestRecordDto
                {
                    Architecture = "x86",
                    BuildRecordId = 3,
                    Platform = "windows",
                    Result = "PASS",
                    TestRecordId = 4,
                    TestType = "my type 2",
                    URL = "http://example.com/4",
                    TestSuites = new List<TestSuiteDto>
                    {
                        new TestSuiteDto
                        {
                            TestRecordId = 4,
                            TestSuiteId = 5,
                            TestSuiteName = "my suite 1",
                            TotalNumberOfTests = 0,
                            TestCaseResults = new List<TestCaseResultDto>(),
                        },
                        new TestSuiteDto
                        {
                            TestRecordId = 4,
                            TestSuiteId = 50,
                            TestSuiteName = "my suite 2",
                            TotalNumberOfTests = 0,
                            TestCaseResults = new List<TestCaseResultDto>(),
                        },
                    },
                },
                new TestRecordDto
                {
                    Architecture = "x86",
                    BuildRecordId = 6,
                    Platform = "windows",
                    Result = "PASS",
                    TestRecordId = 7,
                    TestType = "my type 3",
                    URL = "http://example.com/7",
                    TestSuites = new List<TestSuiteDto>
                    {
                        new TestSuiteDto
                        {
                            TestRecordId = 7,
                            TestSuiteId = 8,
                            TestSuiteName = "my suite 2",
                            TotalNumberOfTests = 2,
                            TestCaseResults = new List<TestCaseResultDto>
                            {
                                new TestCaseResultDto
                                {
                                    TestResultId = 7,
                                    Name = "my test 1",
                                    Result = "PASS",
                                },
                                new TestCaseResultDto
                                {
                                    TestResultId = 9,
                                    Name = "my test 2",
                                    Result = "PENDING",
                                },
                            },
                        },
                    },
                },
            };
            JsonAssert.AreEqual(expected, actual);
        }
        #endregion
    }
}
