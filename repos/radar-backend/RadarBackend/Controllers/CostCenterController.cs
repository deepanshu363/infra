using System.ComponentModel.DataAnnotations;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using RadarBackend.Models.Output.Build;
using RadarBackend.Models.Output.CostCenter;
using RadarBackend.Services;

namespace RadarBackend.Controllers
{
    [Authorize]
    [Route("api/[controller]")]
    [Produces("application/json")]
    public class CostCenterController(ICostCenterService costCenterService) : BaseController
    {
        /// <summary>
        /// Returns cost center information
        /// </summary>
        /// <param name="buildSystemLogin">The build system login of the user</param>
        /// <param name="productShortName">The product short name</param>
        /// <returns>Cost center information if available</returns>
        [HttpGet("Get")]
        [ProducesResponseType(typeof(CostCenterDto), 200)]
        public CostCenterDto Get([Required] string productShortName, string? buildSystemLogin = null) =>
            costCenterService.GetCostCenter(buildSystemLogin, productShortName);
    }
}
