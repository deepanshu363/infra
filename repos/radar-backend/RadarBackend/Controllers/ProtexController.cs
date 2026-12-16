using System.ComponentModel.DataAnnotations;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using RadarBackend.Attributes;
using RadarBackend.Filters;
using RadarBackend.Models.Local.KPI;
using RadarBackend.Models.Local.Security;
using RadarBackend.Models.Output;
using RadarBackend.Models.Output.Protex;
using RadarBackend.Services;
using Swashbuckle.AspNetCore.Annotations;

namespace RadarBackend.Controllers
{
    /// <summary>
    /// Protex controller.
    /// </summary>
    [Authorize]
    [Route("api/[controller]")]
    [Produces("application/json")]
    public class ProtexController(IProtexService protexService, IBuildService buildService) : BaseController
    {
        /// <summary>
        /// Get the Protex results for a build.
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <returns>The Protex results.</returns>
        [HttpGet("ProtexResults")]
        public IEnumerable<ProtexResultDto> ProtexResults([Required] int buildRecordId) => protexService.GetProtexResults(buildRecordId);

        /// <summary>
        /// Save the Protex results for a build.
        /// </summary>
        /// <param name="model">The Protex results model.</param>
        [HttpPost("ProtexResults")]
        [ValidateModelFilter]
        [ProductAction(AuthorizationArgumentsType.BuildRecordIdInModel, "BuildRecordId")]
        [ProducesResponseType(204)]
        [SwaggerResponse(404, "Build not found.", typeof(ErrorResponse))]
        public void ProtexResults([Required] ProtexModel model)
        {
            buildService.AssertBuildRecordExists(model.BuildRecordId);
            protexService.SaveProtexResult(model);
        }
    }
}
