using System.Collections.Concurrent;
using System.ComponentModel.DataAnnotations;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using RadarBackend.Filters;
using RadarBackend.Models.Local.Jenkins;
using RadarBackend.Models.Local.Servers;
using RadarBackend.Models.Output;
using RadarBackend.Models.Output.Jenkins;
using RadarBackend.Services;
using Swashbuckle.AspNetCore.Annotations;

namespace RadarBackend.Controllers
{
    /// <summary>
    /// Server controller.
    /// </summary>
    [Authorize]
    [Route("api/[controller]")]
    [Produces("application/json")]
    public class ServerController(IServerService serverService, IServiceProvider serviceProvider) : BaseController
    {
        /// <summary>
        /// Run a script on a Jenkins server.
        /// </summary>
        /// <param name="model">The script model.</param>
        /// <returns>The server response.</returns>
        [HttpPost("RunScript")]
        [ValidateModelFilter]
        [ProducesResponseType(typeof(JenkinsResponse), 200)]
        [SwaggerResponse(404, "Product not found.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Script not found.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Server unavailable.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Invalid script parameters.", typeof(ErrorResponse))]
        public JenkinsResponse RunScript([Required] ServerScriptModel model) =>
            serverService.RunScript(model.ScriptName, model.Parameters, model.ProductId);

        /// <summary>
        /// Get a list of all scripts and their parameters.
        /// </summary>
        /// <returns>The list of scripts and their parameters.</returns>
        [HttpGet("GetScripts")]
        public IEnumerable<JenkinsScriptDto> GetScripts() =>
            serverService
                .GetAllScripts()
                .Select(script => JenkinsScriptDto.Create(script.Name, serverService.GetScriptParameters(script.Script)));

        /// <summary>
        /// Run a script on multiple Jenkins servers.
        /// </summary>
        /// <param name="model">The script model.</param>
        /// <returns>The server responses.</returns>
        [HttpPost("BulkRunScript")]
        [ValidateModelFilter]
        [ProducesResponseType(typeof(IEnumerable<JenkinsResponse>), 200)]
        [SwaggerResponse(404, "Product not found.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Script not found.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Server unavailable.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Invalid script parameters.", typeof(ErrorResponse))]
        public IEnumerable<JenkinsResponse> BulkRunScript([Required] ServersScriptModel model)
        {
            var allResponses = new ConcurrentBag<JenkinsResponse>();
            Parallel.ForEach(
                model.ProductIds,
                new ParallelOptions { MaxDegreeOfParallelism = 16 },
                productId =>
                {
                    // Because the ef core database context is not thread safe, we need to create a separate service instance
                    // for each new thread that we spin up. This way we can execute the requests concurrently without crashing.
                    using var scope = serviceProvider.CreateScope();
                    var service = scope.ServiceProvider.GetRequiredService<IServerService>();
                    try
                    {
                        allResponses.Add(service.RunScript(model.ScriptName, model.Parameters, productId));
                    }
                    catch (Exception e)
                    {
                        allResponses.Add(new JenkinsResponse { error = e.Message, productId = productId });
                    }
                }
            );
            return allResponses.ToList();
        }
    }
}
