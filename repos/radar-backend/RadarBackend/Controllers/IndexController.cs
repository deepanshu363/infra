using System.Text.Json;
using Microsoft.AspNetCore.Mvc;

namespace RadarBackend.Controllers
{
    /// <summary>
    /// Index controller.
    /// </summary>
    [ApiController]
    public class IndexController : ControllerBase
    {
        /// <summary>
        /// Default route.
        /// </summary>
        /// <returns>An info message.</returns>
        [HttpGet("/")]
        [HttpGet("/api")]
        public string Index() => JsonSerializer.Serialize("Radar backend API v1. See also: https://docs.orbit.corp.entsec.com/radar/");
    }
}
