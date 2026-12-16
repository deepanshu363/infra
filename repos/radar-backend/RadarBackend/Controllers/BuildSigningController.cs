using System.ComponentModel.DataAnnotations;
using Microsoft.AspNetCore.Mvc;
using RadarBackend.Attributes;
using RadarBackend.Exceptions.impl;
using RadarBackend.Filters;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Build;
using RadarBackend.Models.Local.Security;
using RadarBackend.Models.Output;
using RadarBackend.Services;
using Swashbuckle.AspNetCore.Annotations;

namespace RadarBackend.Controllers
{
    /// <summary>
    /// Build signing controller.
    /// </summary>
    [AuthorizationFilter]
    [Route("api/[controller]")]
    [Produces("application/json")]
    public class BuildSigningController(IBuildService buildService, IBuildSigningService buildSigningService, TimeProvider timeProvider)
        : BaseController
    {
        /// <summary>
        /// Create a new build signing record.
        /// </summary>
        /// <param name="model">Build signing model</param>
        [HttpPost("Create")]
        [ProductAction(AuthorizationArgumentsType.BuildRecordIdInModel, "BuildRecordID")]
        [ProducesResponseType(204)]
        [SwaggerResponse(404, "Build not found.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Build node not found.", typeof(ErrorResponse))]
        public void Create([Required] BuildSigningModel model)
        {
            buildService.AssertBuildRecordExists(model.BuildRecordID);
            //Get BuildNode associated with BuildRecordID
            var buildNode = buildService.GetBuildNodeById(model.BuildNode);
            if (buildNode == null)
            {
                throw new NotFoundException("build node", model.BuildNode);
            }
            var buildSigning = new BuildSigning
            {
                BuildRecordId = model.BuildRecordID,
                CertificateIdentity = model.CertificateIdentity,
                Tool = model.Tool,
                Status = model.Status,
                Message = model.Message,
                TimestampServer = model.TimestampServer,
                FileName = model.FileName,
                BuildNode = model.BuildNode,
                Timestamp = timeProvider.GetUtcNow().UtcDateTime,
            };
            buildSigningService.CreateBuildSigning(buildSigning);
        }
    }
}
