using System.ComponentModel.DataAnnotations;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using RadarBackend.Attributes;
using RadarBackend.Exceptions.impl;
using RadarBackend.Filters;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Security;
using RadarBackend.Models.Local.Test;
using RadarBackend.Models.Output;
using RadarBackend.Models.Output.Build;
using RadarBackend.Models.Output.Test;
using RadarBackend.Services;
using Swashbuckle.AspNetCore.Annotations;

namespace RadarBackend.Controllers
{
    /// <summary>
    /// Test controller.
    /// </summary>
    [Authorize]
    [Route("api/[controller]")]
    [Produces("application/json")]
    public class TestController(ITestService testService) : BaseController
    {
        /// <summary>
        /// Create a new test record.
        /// </summary>
        /// <param name="model">The test record model.</param>
        [HttpPost("TestRecord")]
        [ValidateModelFilter]
        [ProductAction(AuthorizationArgumentsType.BuildRecordIdInModel, "BuildRecordID")]
        [ProducesResponseType(typeof(TestRecordIdDto), 200)]
        [SwaggerResponse(400, "Invalid test result.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Invalid test platform.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Invalid test architecture.", typeof(ErrorResponse))]
        public TestRecordIdDto TestRecord([Required] TestRecordModel model)
        {
            // Check Platform and Architecture passed are allowed values
            if (!testService.CheckForValidPlatformValue(model.Platform))
            {
                throw new BadRequestException($"Invalid test platform value: '{model.Platform}'.");
            }
            if (!testService.CheckForValidArchitectureValue(model.Architecture))
            {
                throw new BadRequestException($"Invalid test architecture value: '{model.Architecture}'.");
            }
            // Test result is not mandatory
            if (model.Result != null)
            {
                // Check for valid test results - can only be passed, failed or pending
                if (!testService.CheckForValidTestResult(model.Result))
                {
                    throw new BadRequestException($"Invalid test record result '{model.Result}', use one of Passed, Failed or Pending.");
                }
            }
            else
            {
                model.Result = string.Empty;
            }
            var suites = model
                .Suites.Select(s =>
                {
                    var cases = new List<TestCaseResult>();
                    if (s.TestCases != null)
                    {
                        cases = s
                            .TestCases.Select(c => new TestCaseResult { Name = c.TestCaseName, Result = c.TestCaseResult ?? string.Empty })
                            .ToList();
                    }
                    var suite = new TestSuite
                    {
                        TestSuiteName = s.TestSuiteName,
                        TotalNumberOfTests = s.TotalNumberOfTests,
                        TestCaseResults = cases,
                    };
                    return suite;
                })
                .ToList();
            var record = new TestRecord
            {
                BuildRecordId = model.BuildRecordID,
                TestType = model.TestType,
                Platform = model.Platform,
                Architecture = model.Architecture,
                Url = model.URL,
                Result = model.Result,
                TestSuites = suites,
            };

            // Save TestRecord with all associated test suites/cases
            testService.SaveTestRecord(record);

            // Return new TestRecordId to user (used in subsequent API calls)
            return new TestRecordIdDto { TestRecordId = record.TestRecordId };
        }

        /// <summary>
        /// Update the test record result.
        /// </summary>
        /// <param name="model">The test record model.</param>
        [HttpPost("TestRecordResult")]
        [ValidateModelFilter]
        [ProductAction(AuthorizationArgumentsType.TestRecordIdInModel, "TestRecordID")]
        [ProducesResponseType(204)]
        [SwaggerResponse(404, "Test record not found.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Invalid test record result.", typeof(ErrorResponse))]
        public void TestRecordResult([Required] TestRecordResultModel model)
        {
            // Check for valid test results - can only be passed, failed or pending
            if (!testService.CheckForValidTestResult(model.TestResult))
            {
                throw new BadRequestException($"Invalid test record result '{model.TestResult}', use one of Passed, Failed or Pending.");
            }
            if (!testService.UpdateTestResult(model.TestRecordID, model.TestResult))
            {
                throw new NotFoundException("test record", model.TestRecordID);
            }
        }

        /// <summary>
        /// Add results of individual test cases.
        /// </summary>
        /// <param name="model">The test case result model.</param>
        [HttpPost("TestCaseResult")]
        [ValidateModelFilter]
        [ProductAction(AuthorizationArgumentsType.TestRecordIdInModel, "TestRecordID")]
        [ProducesResponseType(204)]
        [SwaggerResponse(404, "Test suite not found.", typeof(ErrorResponse))]
        public void TestCaseResult([Required] TestCaseResultModel model)
        {
            var testSuiteId = testService.LookupTestSuiteId(model.TestRecordId, model.TestSuiteName);
            if (testSuiteId == -1)
            {
                throw new NotFoundException("test suite", model.TestSuiteName);
            }
            testService.SaveTestCaseResult(
                new TestCaseResult
                {
                    TestSuiteId = testSuiteId,
                    Name = model.TestCaseName,
                    Result = model.TestCaseResult,
                }
            );
        }

        /// <summary>
        /// Get the test results for a build.
        /// </summary>
        /// <param name="buildRecordId">The build record id.</param>
        /// <returns>The test results for a build.</returns>
        [HttpGet("TestResults")]
        public IEnumerable<TestRecordDto> TestResults([Required] int buildRecordId) => testService.GetTestRecords(buildRecordId);
    }
}
