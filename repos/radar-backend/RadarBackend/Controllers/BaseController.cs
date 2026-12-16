using Microsoft.AspNetCore.Mvc;
using RadarBackend.Filters;

namespace RadarBackend.Controllers
{
    [ApiController]
    [AuthorizationFilter]
    [LogEnrichmentFilter]
    public abstract class BaseController : ControllerBase { }
}
