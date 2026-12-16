using System.ComponentModel.DataAnnotations;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using RadarBackend.Attributes;
using RadarBackend.Filters;
using RadarBackend.Models.Local.Artifact;
using RadarBackend.Models.Local.Security;
using RadarBackend.Models.Output;
using RadarBackend.Models.Output.Artifactory;
using RadarBackend.Services;
using Swashbuckle.AspNetCore.Annotations;

namespace RadarBackend.Controllers
{
    /// <summary>
    /// Artifacts controller.
    /// Keeps track of the uploaded artifacts, so that the av scan job knows what to scan.
    /// </summary>
    [Authorize]
    [Route("api/[controller]")]
    [Produces("application/json")]
    public class ArtifactsController(IArtifactsService artifactsService) : BaseController
    {
        /// <summary>
        /// Get the list artifacts for a build.
        /// </summary>
        /// <param name="buildRecordId">The build record id.</param>
        /// <returns>List of artifacts</returns>
        [HttpGet("Artifacts")]
        [ProducesResponseType(typeof(ScannedArtifactsDto), 200)]
        [SwaggerResponse(404, "Artifacts not found.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Build not found.", typeof(ErrorResponse))]
        public ScannedArtifactsDto Artifacts([Required] int buildRecordId) => artifactsService.Get(buildRecordId);

        /// <summary>
        /// Record the upload of artifacts for a build.
        /// </summary>
        /// <param name="model">The list of artifacts.</param>
        [HttpPost("Artifacts")]
        [ValidateModelFilter]
        [ProductAction(AuthorizationArgumentsType.BuildRecordIdInModel, "BuildRecordId")]
        [ProducesResponseType(204)]
        [SwaggerResponse(400, "The av scan has started.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Build not found.", typeof(ErrorResponse))]
        public void Artifacts([Required] ArtifactsModel model) => artifactsService.Set(model);
    }
}
