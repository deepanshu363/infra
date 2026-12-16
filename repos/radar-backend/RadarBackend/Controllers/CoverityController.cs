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
using RadarBackend.Models.Output.Build;
using RadarBackend.Models.Output.Coverity;
using RadarBackend.Services;
using Swashbuckle.AspNetCore.Annotations;

namespace RadarBackend.Controllers
{
    /// <summary>
    /// Coverity controller.
    /// </summary>
    [Authorize]
    [Route("api/[controller]")]
    [Produces("application/json")]
    public class CoverityController(ICoverityService _coverityService) : BaseController
    {
        /// <summary>
        /// Get the coverity results for a build.
        /// </summary>
        /// <param name="buildRecordId">The Build ID to query</param>
        /// <returns>The coverity results.</returns>
        [HttpGet("CoverityResults")]
        [ProducesResponseType(typeof(IEnumerable<CoverityResultDto>), 200)]
        public IEnumerable<CoverityResultDto> CoverityResults([Required] int buildRecordId)
        {
            return _coverityService.GetCoverityResults(buildRecordId);
        }

        /// <summary>
        /// Add the coverity results to a build.
        /// </summary>
        /// <param name="model">The coverity results model.</param>
        [HttpPost("CoverityResults")]
        [ValidateModelFilter]
        [ProductAction(AuthorizationArgumentsType.BuildRecordIdInModel, "BuildRecordID")]
        [ProducesResponseType(204)]
        [SwaggerResponse(400, "Coverity Results already exists.", typeof(ErrorResponse))]
        public void CoverityResults([Required] CoverityModel model)
        {
            if (string.IsNullOrWhiteSpace(model.BuildTarget))
            {
                model.BuildTarget = "Default";
            }
            // Ensure we haven't received Coverity results for this build record ID before
            if (_coverityService.CoverityResultsExist(model.BuildRecordID, model.BuildTarget))
            {
                throw new BadRequestException($"Coverity results already exist for the specified build target '{model.BuildTarget}'.");
            }

            var record = new CoverityResult
            {
                BuildRecordId = model.BuildRecordID,
                FilesAnalyzed = model.FilesAnalyzed,
                TotalLocanalyzed = model.TotalLOCAnalyzed,
                FunctionsAnalyzed = model.FunctionsAnalyzed,
                PathsAnalyzed = model.PathsAnalyzed,
                Duration = model.Duration,
                Url = model.URL,
                NewDefectsFound = model.NewDefectsFound,
                OutstandingDefects = model.OutstandingDefects,
                BuildTarget = model.BuildTarget,
                CoverityFailures =
                    model.DefectsList == null
                        ? new List<CoverityFailure>()
                        : model
                            .DefectsList.Select(d => new CoverityFailure
                            {
                                Cid = d.Cid,
                                Severity = d.Severity,
                                Classification = d.Classification,
                                Impact = d.Impact,
                                File = d.File,
                                Category = d.Category,
                                Type = d.Type,
                            })
                            .ToList(),
            };
            _coverityService.SaveCoverityResult(record);
        }
    }
}
