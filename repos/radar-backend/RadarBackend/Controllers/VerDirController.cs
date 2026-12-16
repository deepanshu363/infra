using System.ComponentModel.DataAnnotations;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using RadarBackend.Attributes;
using RadarBackend.Exceptions.impl;
using RadarBackend.Filters;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.KPI;
using RadarBackend.Models.Local.Security;
using RadarBackend.Models.Output;
using RadarBackend.Models.Output.Verdir;
using RadarBackend.Services;
using Swashbuckle.AspNetCore.Annotations;

namespace RadarBackend.Controllers
{
    /// <summary>
    /// VerDir controller.
    /// </summary>
    [Authorize]
    [Route("api/[controller]")]
    [Produces("application/json")]
    public class VerDirController(IVerDirService _verDirService) : BaseController
    {
        /// <summary>
        /// Add VerDir scan data to a build.
        /// </summary>
        /// <param name="model">The VerDir report model.</param>
        [HttpPost("VerDirResults")]
        [ValidateModelFilter]
        [ProductAction(AuthorizationArgumentsType.BuildRecordIdInModel, "BuildRecordID")]
        [ProducesResponseType(204)]
        [SwaggerResponse(400, "VerDir already exists.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "FailuresList is missing.", typeof(ErrorResponse))]
        public void VerDirResults([Required] VerDirModel model)
        {
            if (_verDirService.VerdirResultsExist(model.BuildRecordID))
            {
                throw new BadRequestException("VerDir results already exists for the specified build.");
            }
            if (model.FailureCount != 0 && model.FailureList == null)
            {
                throw new BadRequestException("FailureCount is non-zero but FailuresList is missing from payload.");
            }
            var failures = new List<VerDirFailure>();
            failures.AddRange(model.FailureList.SelectMany(f => f.Errors.Select(e => new VerDirFailure { Error = e, FilePath = f.File })));
            _verDirService.SaveVerdirResult(
                new VerDirResult
                {
                    BuildRecordId = model.BuildRecordID,
                    BuildNumber = model.BuildNumber,
                    FileAnalyzed = model.FilesAnalyzed,
                    FailureCount = model.FailureCount,
                    Status = model.Status,
                    VerDirFailures = failures,
                }
            );
        }

        /// <summary>
        /// Get the VerDir results for a build.
        /// </summary>
        /// <param name="buildRecordId">The build record id.</param>
        /// <returns>The VerDir results.</returns>
        [HttpGet("VerDirResults")]
        public IEnumerable<VerdirResultDto> VerDirResults([Required] int buildRecordId) => _verDirService.GetVerdirResults(buildRecordId);
    }
}
