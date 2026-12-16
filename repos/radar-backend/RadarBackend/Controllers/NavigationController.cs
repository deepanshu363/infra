using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using RadarBackend.Models.Output.Navigation;
using RadarBackend.Services;

namespace RadarBackend.Controllers
{
    /// <summary>
    /// Navigation controller.
    /// </summary>
    [Authorize]
    [Route("api/[controller]")]
    [Produces("application/json")]
    public class NavigationController(IComponentService _componentService) : BaseController
    {
        /// <summary>
        /// Generates the tree data structure for the navigation menu.
        /// </summary>
        /// <returns>A tree of products, components and versions.</returns>
        [HttpGet("Navigation")]
        public IEnumerable<ProductNodeDto> Navigation() => _componentService.GetComponentsForNavigation();
    }
}
