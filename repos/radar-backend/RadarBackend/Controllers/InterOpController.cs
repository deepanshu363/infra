using System.ComponentModel.DataAnnotations;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using RadarBackend.Attributes;
using RadarBackend.Exceptions.impl;
using RadarBackend.Filters;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.InterOp;
using RadarBackend.Models.Local.Security;
using RadarBackend.Models.Output;
using RadarBackend.Models.Output.Build;
using RadarBackend.Models.Output.InterOp;
using RadarBackend.Services;
using Swashbuckle.AspNetCore.Annotations;

namespace RadarBackend.Controllers
{
    /// <summary>
    /// InterOp controller.
    /// </summary>
    [Authorize]
    [Route("api/[controller]")]
    [Produces("application/json")]
    public class InterOpController(IInterOpService interOpService, ITestService testService) : BaseController
    {
        /// <summary>
        /// Add a new test record to a build.
        /// </summary>
        /// <param name="model">Test record model.</param>
        [HttpPost("InterOpTestRecord")]
        [ValidateModelFilter]
        [ProductAction(AuthorizationArgumentsType.BuildRecordIdInModel, "BuildRecordID")]
        [ProducesResponseType(typeof(InterOpTestRecordIdDto), 200)]
        [SwaggerResponse(400, "Invalid test architecture.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Invalid test platform.", typeof(ErrorResponse))]
        public InterOpTestRecordIdDto InterOpTestRecord([Required] InterOpTestRecordModel model)
        {
            if (!testService.CheckForValidPlatformValue(model.Platform))
            {
                throw new BadRequestException($"Invalid test platform '{model.Platform}'.");
            }
            if (!testService.CheckForValidArchitectureValue(model.Architecture))
            {
                throw new BadRequestException($"Invalid test architecture '{model.Architecture}'.");
            }
            // Insert this to test records to get a new TestRecordID
            // This is need to add the test suites and to return to the caller
            int testRecordId = interOpService.SaveInterOpTestRecord(
                new InterOpTestRecord
                {
                    BuildRecordId = model.BuildRecordID,
                    Type = model.TestType,
                    Platform = model.Platform,
                    Architecture = model.Architecture,
                    Url = model.URL,
                    Result = "",
                }
            );
            // Submit Test Suites
            foreach (var ts in model.Suites)
            {
                interOpService.SaveInterOpTestSuite(
                    new InterOpTestSuite
                    {
                        InterOpTestRecordId = testRecordId,
                        Name = ts.TestSuiteName,
                        TotalNumberOfTests = ts.TotalNumberOfTests,
                        Passed = 0,
                        Failed = 0,
                        Result = "",
                    }
                );
            }
            // Return new TestRecordId to user (used in subsequent API calls)
            return new InterOpTestRecordIdDto { InterOpTestRecordId = testRecordId };
        }

        /// <summary>
        /// Update the result of a test record.
        /// </summary>
        /// <param name="model">Test result model.</param>
        [HttpPost("InterOpTestRecordResult")]
        [ValidateModelFilter]
        [ProductAction(AuthorizationArgumentsType.InterOpTestRecordIdInModel, "TestRecordID")]
        [ProducesResponseType(204)]
        [SwaggerResponse(400, "Invalid test result.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Test record not found.", typeof(ErrorResponse))]
        public void InterOpTestRecordResult([Required] InterOpTestRecordResultModel model)
        {
            if (!interOpService.InterOpTestRecordExists(model.TestRecordID))
            {
                throw new NotFoundException("test record", model.TestRecordID);
            }
            if (!testService.CheckForValidTestResult(model.TestResult))
            {
                throw new BadRequestException($"Invalid test record result '{model.TestResult}', use one of Passed, Failed or Pending.");
            }
            interOpService.UpdateInterOpTestResult(model.TestRecordID, model.TestResult);
        }

        /// <summary>
        /// Add an InterOp test case result to a test record.
        /// </summary>
        /// <param name="model">Test case result model.</param>
        [HttpPost("InterOpTestCaseResult")]
        [ValidateModelFilter]
        [ProductAction(AuthorizationArgumentsType.InterOpTestRecordIdInModel, "TestRecordID")]
        [ProducesResponseType(204)]
        [SwaggerResponse(400, "Invalid test case result.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Test suite not found.", typeof(ErrorResponse))]
        public void InterOpTestCaseResult([Required] InterOpTestCaseResultModel model)
        {
            var testSuiteId = interOpService.LookupInterOpTestSuiteId(model.TestRecordId, model.TestSuiteName);
            if (testSuiteId == -1)
            {
                throw new NotFoundException("test suite", model.TestSuiteName);
            }
            if (!interOpService.CheckForValidInterOpTestResult(model.TestCaseResult))
            {
                throw new BadRequestException($"Invalid test case result '{model.TestCaseResult}', use one of Passed or Failed.");
            }
            interOpService.UpdateInterOpTestSuiteResult(testSuiteId, model.TestCaseResult);
        }

        /// <summary>
        /// Update an InterOp test suite result.
        /// </summary>
        /// <param name="model">Test suite result model.</param>
        [HttpPost("InterOpTestSuiteResult")]
        [ValidateModelFilter]
        [ProductAction(AuthorizationArgumentsType.InterOpTestRecordIdInModel, "TestRecordID")]
        [ProducesResponseType(204)]
        [SwaggerResponse(400, "Invalid test case result.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Test suite not found.", typeof(ErrorResponse))]
        public void InterOpTestSuiteResult([Required] InterOpTestSuiteResultModel model)
        {
            var testSuiteId = interOpService.LookupInterOpTestSuiteId(model.TestRecordId, model.TestSuiteName);
            if (testSuiteId == -1)
            {
                throw new NotFoundException("test suite", model.TestSuiteName);
            }
            if (!testService.CheckForValidTestResult(model.Result))
            {
                throw new BadRequestException($"Invalid test case result '{model.Result}', use one of Passed or Failed.");
            }
            interOpService.UpdateInterOpTestSuiteResult(testSuiteId, model.Passed, model.Failed, model.Result);
        }

        /// <summary>
        /// Get the InterOp test results for a build.
        /// </summary>
        /// <param name="buildRecordId">The build record id.</param>
        /// <returns>The InterOp test results.</returns>
        [HttpGet("InterOpTestResults")]
        public IEnumerable<InterOpTestRecordDto> InterOpTestResults([Required] int buildRecordId) =>
            interOpService.GetInterOpTestResultsByBuildId(buildRecordId);
    }
}
