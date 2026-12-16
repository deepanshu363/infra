using System.ComponentModel.DataAnnotations;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using RadarBackend.Exceptions.impl;
using RadarBackend.Models.Output;
using RadarBackend.Models.Output.Build;
using RadarBackend.Models.Output.Taxonomy;
using RadarBackend.Services;
using Swashbuckle.AspNetCore.Annotations;

namespace RadarBackend.Controllers
{
    /// <summary>
    /// Build system mappings controller.
    /// </summary>
    [Authorize]
    [Route("api/[controller]")]
    [Produces("application/json")]
    public class BuildSystemMappingsController(IBuildSystemsMappingService _buildSystemsMappingService) : BaseController
    {
        /// <summary>
        /// Get the mapping of product and component name given a value/project name.
        /// </summary>
        /// <param name="value">The value equivalent to a project name.</param>
        /// <param name="buildSystemName">The name of the build system the value belongs to.</param>
        /// <returns>
        /// A single record containing the mapping for the value.
        /// </returns>
        [HttpGet("GetBuildSystemMapping")]
        [ProducesResponseType(typeof(BuildSystemMappingDto), 200)]
        [SwaggerResponse(400, "Mapping not found.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "value property missing.", typeof(ErrorResponse))]
        public BuildSystemMappingDto GetBuildSystemMapping([Required] string value, [Required] string buildSystemName)
        {
            if (string.IsNullOrEmpty(value))
            {
                throw new BadRequestException("The 'value' property is missing from the request.");
            }
            if (string.IsNullOrEmpty(buildSystemName))
            {
                throw new BadRequestException("The 'buildSystemName' property is missing from the request.");
            }
            var mapping = _buildSystemsMappingService.GetBuildSystemsMapping(value, buildSystemName);
            if (mapping == null)
            {
                throw new NotFoundException($"The mapping '{value}' for '{buildSystemName}' build system was not found.");
            }
            return new BuildSystemMappingDto { ProductName = mapping.ProductName, ComponentName = mapping.ComponentName };
        }
    }
}
