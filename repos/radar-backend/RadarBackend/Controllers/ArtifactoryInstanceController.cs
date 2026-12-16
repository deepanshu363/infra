using System.ComponentModel.DataAnnotations;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using RadarBackend.Exceptions.impl;
using RadarBackend.Models.Output;
using RadarBackend.Models.Output.Artifactory;
using RadarBackend.Services;
using Swashbuckle.AspNetCore.Annotations;

namespace RadarBackend.Controllers
{
    /// <summary>
    /// The artifactory instance controller.
    /// </summary>
    [Authorize]
    [Route("api/[controller]")]
    [Produces("application/json")]
    public class ArtifactoryInstanceController(IArtifactoryInstanceService artifactoryInstanceService) : BaseController
    {
        /// <summary>
        /// Get the list of active Artifactory instances.
        /// </summary>
        [HttpGet("GetAll")]
        public IEnumerable<ArtifactoryInstanceDto> GetAll() => artifactoryInstanceService.GetActiveArtifactoryInstances();

        /// <summary>
        /// Get an Artifactory instance by name.
        /// </summary>
        /// <param name="name">The name of the Artifactory instance to find.</param>
        /// <returns>The Artifactory instance object.</returns>
        [HttpGet("GetByName")]
        [ProducesResponseType(typeof(ArtifactoryInstanceDto), 200)]
        [SwaggerResponse(404, "Artifactory instance not found.", typeof(ErrorResponse))]
        public ArtifactoryInstanceDto GetByName([Required] string name)
        {
            var instance = artifactoryInstanceService.GetArtifactoryInstanceByName(name);
            if (instance == null)
            {
                throw new NotFoundException($"Artifactory instance with name '{name}' not found.");
            }
            return instance;
        }
    }
}
