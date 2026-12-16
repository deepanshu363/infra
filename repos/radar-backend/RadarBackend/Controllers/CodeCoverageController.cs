using System.ComponentModel.DataAnnotations;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using RadarBackend.Attributes;
using RadarBackend.Filters;
using RadarBackend.Models.Local.KPI;
using RadarBackend.Models.Local.Security;
using RadarBackend.Models.Output;
using RadarBackend.Models.Output.Build;
using RadarBackend.Models.Output.Coverage;
using RadarBackend.Services;
using Swashbuckle.AspNetCore.Annotations;

namespace RadarBackend.Controllers
{
    /// <summary>
    /// Code coverage controller.
    /// </summary>
    [Authorize]
    [Route("api/[controller]")]
    [Produces("application/json")]
    public class CodeCoverageController(IBuildService buildService, ICodeCoverageService codeCoverageService) : BaseController
    {
        /// <summary>
        /// Get the code coverage results for a build.
        /// </summary>
        /// <param name="buildRecordId">The build record id.</param>
        /// <returns>The code coverage results.</returns>
        [HttpGet("CodeCoverageResults")]
        [ProducesResponseType(typeof(IEnumerable<CodeCoverageResultDto>), 200)]
        [SwaggerResponse(404, "Build not found.", typeof(ErrorResponse))]
        public IEnumerable<CodeCoverageResultDto> CodeCoverageResults([Required] int buildRecordId)
        {
            buildService.AssertBuildRecordExists(buildRecordId);
            return codeCoverageService.GetCodeCoverageResults(buildRecordId);
        }

        /// <summary>
        /// Add code coverage results to a build.
        /// </summary>
        /// <param name="model">The code coverage model.</param>
        [HttpPost("CodeCoverageResults")]
        [ValidateModelFilter]
        [ProducesResponseType(204)]
        [SwaggerResponse(404, "Build not found.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Coverage tool not found.", typeof(ErrorResponse))]
        [ProductAction(AuthorizationArgumentsType.BuildRecordIdInModel, "BuildRecordID")]
        public void CodeCoverageResults([Required] CodeCoverageModel model)
        {
            buildService.AssertBuildRecordExists(model.BuildRecordID);
            codeCoverageService.SaveCodeCoverageResult(model);
        }
    }
}
