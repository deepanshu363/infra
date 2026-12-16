using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using RadarBackend.Configuration;
using RadarBackend.Models.Output.Proxy;
using RadarBackend.Services;

namespace RadarBackend.Controllers
{
    /// <summary>
    /// Proxy controller.
    /// </summary>
    [Authorize]
    [Route("api/[controller]")]
    [Produces("application/json")]
    public class ProxyController(
        IArtifactoryInstanceService artifactoryInstanceService,
        INetworkConfiguration configuration,
        IGithubInstanceService githubInstanceService
    ) : BaseController
    {
        /// <summary>
        /// Get the proxy settings.
        /// </summary>
        /// <returns>The proxy settings.</returns>
        [HttpGet("Settings")]
        public ProxySettingsDto Settings() =>
            ProxySettingsDto.Create(
                configuration.ProxyHost,
                configuration.ProxyPort,
                githubInstanceService
                    .GetAll()
                    .Where(instance => !instance.UseProxy)
                    .Select(instance => instance.Domain)
                    .Concat(artifactoryInstanceService.GetActiveArtifactoryInstances().Select(instance => instance.Domain))
            );
    }
}
