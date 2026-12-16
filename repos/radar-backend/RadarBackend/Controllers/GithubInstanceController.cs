using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using RadarBackend.Models.Output.Github;
using RadarBackend.Services;

namespace RadarBackend.Controllers
{
    /// <summary>
    /// GitHub instance controller.
    /// </summary>
    [Authorize]
    [Route("api/[controller]")]
    [Produces("application/json")]
    public class GithubInstanceController(IGithubInstanceService _githubInstanceService) : BaseController
    {
        /// <summary>
        /// Get the list of GitHub instances.
        /// </summary>
        /// <returns>The list of GitHub instance.</returns>
        [HttpGet("GetAll")]
        public IEnumerable<GithubInstanceDto> GetAll() => _githubInstanceService.GetAll();
    }
}
