using System.ComponentModel.DataAnnotations;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using RadarBackend.Attributes;
using RadarBackend.Filters;
using RadarBackend.Models.Local.QwietAi;
using RadarBackend.Models.Local.Security;
using RadarBackend.Models.Output;
using RadarBackend.Models.Output.QwietAi;
using RadarBackend.Services;
using Swashbuckle.AspNetCore.Annotations;

namespace RadarBackend.Controllers
{
    /// <summary>
    /// Qwiet AI controller.
    /// </summary>
    [Authorize]
    [Route("api/[controller]")]
    [Produces("application/json")]
    public class QwietAiController(IQwietAiService _qwietService) : BaseController
    {
        /// <summary>
        /// Create a scan record
        /// </summary>
        /// <param name="scan">Contains the scan data</param>
        [HttpPost("Scan")]
        [ProductAction(AuthorizationArgumentsType.BuildRecordIdInModel, "BuildRecordId")]
        public QwietAiScanDto Scan([Required] QwietAiScanModel scan) => _qwietService.CreateScan(scan);

        /// <summary>
        /// Get scans per build record
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        [HttpGet("Scans")]
        [ProducesResponseType(typeof(IEnumerable<QwietAiScanDto>), 200)]
        [SwaggerResponse(404, "QwietAI scan not found.", typeof(ErrorResponse))]
        public IEnumerable<QwietAiScanDto> Scans([Required] int buildRecordId) => _qwietService.GetScans(buildRecordId);
    }
}
