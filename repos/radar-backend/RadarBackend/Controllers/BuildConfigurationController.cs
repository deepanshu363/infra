using System.ComponentModel.DataAnnotations;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using RadarBackend.Exceptions.impl;
using RadarBackend.Filters;
using RadarBackend.Models.Local;
using RadarBackend.Models.Local.BuildConfiguration;
using RadarBackend.Models.Output;
using RadarBackend.Models.Output.Build;
using RadarBackend.Models.Output.BuildConfiguration;
using RadarBackend.Services;
using Swashbuckle.AspNetCore.Annotations;

namespace RadarBackend.Controllers
{
    /// <summary>
    /// Build configuration controller.
    /// </summary>
    [Authorize]
    [Route("api/[controller]")]
    [Produces("application/json")]
    public class BuildConfigurationController(IBuildConfigurationService buildConfigurationService) : BaseController
    {
        /// <summary>
        /// Get the list of build configuration groups and their values.
        /// </summary>
        /// <returns>The list of build configuration groups.</returns>
        [HttpGet("GetGroups")]
        [ProducesResponseType(typeof(IEnumerable<BuildConfigurationGroupDto>), 200)]
        public IEnumerable<BuildConfigurationGroupDto> GetGroups() => buildConfigurationService.GetGroups();

        /// <summary>
        /// Get the list of build configuration values and their groups.
        /// </summary>
        /// <returns>The list of build configuration values</returns>
        [HttpGet("GetValues")]
        [ProducesResponseType(typeof(IEnumerable<BuildConfigurationValueDto>), 200)]
        public IEnumerable<BuildConfigurationValueDto> GetValues() => buildConfigurationService.GetValues();

        /// <summary>
        /// Get the list of build configuration values for a group.
        /// </summary>
        /// <returns>The list of values.</returns>
        [HttpGet("GetValuesForGroup")]
        [ProducesResponseType(typeof(Dictionary<string, string>), 200)]
        [SwaggerResponse(404, "Group not found.", typeof(ErrorResponse))]
        public Dictionary<string, string> GetValuesForGroup([Required] string group)
        {
            if (!buildConfigurationService.GroupExists(group))
            {
                throw new NotFoundException($"Group '{group}' not found.");
            }
            return buildConfigurationService.GetValuesForGroup(group);
        }

        /// <summary>
        /// Get a single build configuration value.
        /// </summary>
        /// <param name="key">The key to search for.</param>
        /// <returns>The build configuration value.</returns>
        [HttpGet("GetValue")]
        [ProducesResponseType(typeof(string), 200)]
        [SwaggerResponse(404, "Value not found.", typeof(ErrorResponse))]
        public string GetValue([Required] string key)
        {
            var value = buildConfigurationService.GetValue(key);
            if (value == null)
            {
                throw new NotFoundException($"Value with key '{key}' not found.");
            }
            return value.Value;
        }

        /// <summary>
        /// Create a build configuration group.
        /// </summary>
        /// <param name="model">The group model.</param>
        [HttpPost("CreateGroup")]
        [ValidateModelFilter]
        [ProducesResponseType(204)]
        [SwaggerResponse(400, "Group already exists.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Invalid model.", typeof(ErrorResponse))]
        public void CreateGroup([Required] BuildConfigurationGroupModel model)
        {
            if (buildConfigurationService.GroupExists(model.Name))
            {
                throw new BadRequestException($"Group '{model.Name}' already exists.");
            }
            string validationError = buildConfigurationService.ValidateConfigurationGroup(model.Name, model.Description);
            if (!string.IsNullOrEmpty(validationError))
            {
                throw new BadRequestException(validationError);
            }
            buildConfigurationService.CreateGroup(model.Name, model.Description);
        }

        /// <summary>
        /// Update a build configuration group.
        /// </summary>
        /// <param name="model">The group model.</param>
        [HttpPost("UpdateGroup")]
        [ValidateModelFilter]
        [ProducesResponseType(204)]
        [SwaggerResponse(404, "Group not found.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Group already exists.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Invalid model.", typeof(ErrorResponse))]
        public void UpdateGroup([Required] BuildConfigurationGroupModel model)
        {
            var group = buildConfigurationService.GetGroupByName(model.Name);
            if (group == null)
            {
                throw new NotFoundException($"Group '{model.Name}' not found.");
            }
            var groupExists = buildConfigurationService.GetGroupByName(model.NewName);
            if (groupExists != null && groupExists.Id != group.Id)
            {
                throw new BadRequestException($"Group '{model.NewName}' already exists.");
            }
            string validationError = buildConfigurationService.ValidateConfigurationGroup(model.NewName, model.Description);
            if (!string.IsNullOrEmpty(validationError))
            {
                throw new BadRequestException(validationError);
            }
            buildConfigurationService.UpdateGroup(model.Name, model.NewName, model.Description);
        }

        /// <summary>
        /// Delete a build configuration group.
        /// </summary>
        /// <param name="model">The group model.</param>
        [HttpPost("DeleteGroup")]
        [ValidateModelFilter]
        [ProducesResponseType(204)]
        [SwaggerResponse(404, "Group not found.", typeof(ErrorResponse))]
        public void DeleteGroup([Required] DeleteByNameModel model)
        {
            if (!buildConfigurationService.GroupExists(model.Name))
            {
                throw new NotFoundException($"Group '{model.Name}' not found.");
            }
            buildConfigurationService.DeleteGroup(model.Name);
        }

        /// <summary>
        /// Create a build configuration value.
        /// </summary>
        /// <param name="model">The value model.</param>
        [HttpPost("CreateValue")]
        [ValidateModelFilter]
        [ProducesResponseType(204)]
        [SwaggerResponse(400, "Value already exists.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Invalid model.", typeof(ErrorResponse))]
        public void CreateValue([Required] BuildConfigurationValueModel model)
        {
            if (buildConfigurationService.ValueExists(model.Key))
            {
                throw new BadRequestException("Value to create already exists.");
            }
            string validationError = buildConfigurationService.ValidateConfigurationValue(model.Key, model.Value, model.Description);
            if (!string.IsNullOrEmpty(validationError))
            {
                throw new BadRequestException(validationError);
            }
            buildConfigurationService.CreateValue(model.Key, model.Value, model.Description);
        }

        /// <summary>
        /// Delete a build configuration value.
        /// </summary>
        /// <param name="model">The value model.</param>
        [HttpPost("DeleteValue")]
        [ValidateModelFilter]
        [ProducesResponseType(204)]
        [SwaggerResponse(404, "Value not found.", typeof(ErrorResponse))]
        public void DeleteValue([Required] DeleteByKeyModel model)
        {
            if (!buildConfigurationService.ValueExists(model.Key))
            {
                throw new NotFoundException($"Value with key '{model.Key}' not found.");
            }
            buildConfigurationService.DeleteValue(model.Key);
        }

        /// <summary>
        /// Update a build configuration value.
        /// </summary>
        /// <param name="model">The value model.</param>
        [HttpPost("UpdateValue")]
        [ValidateModelFilter]
        [ProducesResponseType(204)]
        [SwaggerResponse(404, "Value not found.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Value already exists.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Invalid model.", typeof(ErrorResponse))]
        public void UpdateValue([Required] BuildConfigurationValueModel model)
        {
            var value = buildConfigurationService.GetValue(model.Key);
            if (value == null)
            {
                throw new NotFoundException($"Value with key '{model.Key}' not found.");
            }
            var newKeyValue = buildConfigurationService.GetValue(model.NewKey);
            if (newKeyValue != null && newKeyValue.Id != value.Id)
            {
                throw new BadRequestException($"Key '{model.NewKey}' already exists.");
            }
            string validationError = buildConfigurationService.ValidateConfigurationValue(model.NewKey, model.Value, model.Description);
            if (!string.IsNullOrEmpty(validationError))
            {
                throw new BadRequestException(validationError);
            }
            buildConfigurationService.UpdateValue(model.Key, model.Value, model.NewKey, model.Description);
        }

        /// <summary>
        /// Adds a value to a group.
        /// </summary>
        /// <param name="model">The group/value model.</param>
        [HttpPost("AddValueToGroup")]
        [ValidateModelFilter]
        [ProducesResponseType(204)]
        [SwaggerResponse(404, "Group not found.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Value not found.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Value already in group.", typeof(ErrorResponse))]
        public void AddValueToGroup([Required] BuildConfigurationGroupValueModel model)
        {
            var group = buildConfigurationService.GetGroupByName(model.Group);
            if (group == null)
            {
                throw new NotFoundException($"Group '{model.Group}' not found.");
            }
            var value = buildConfigurationService.GetValue(model.Key);
            if (value == null)
            {
                throw new NotFoundException($"Value with key '{model.Key}' not found.");
            }
            if (buildConfigurationService.IsValueInGroup(value.Id, group.Id))
            {
                throw new BadRequestException($"Value with key '{model.Key}' already belongs to group '{model.Group}'.");
            }
            buildConfigurationService.AddValueToGroup(value.Id, group.Id);
        }

        /// <summary>
        /// Removes a value from a group.
        /// </summary>
        /// <param name="model">The group/value model.</param>
        [HttpPost("RemoveValueFromGroup")]
        [ValidateModelFilter]
        [ProducesResponseType(204)]
        [SwaggerResponse(400, "Value not in group.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Group not found.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Value not found.", typeof(ErrorResponse))]
        public void RemoveValueFromGroup([Required] BuildConfigurationGroupValueModel model)
        {
            var group = buildConfigurationService.GetGroupByName(model.Group);
            if (group == null)
            {
                throw new NotFoundException($"Group '{model.Group}' not found.");
            }
            var value = buildConfigurationService.GetValue(model.Key);
            if (value == null)
            {
                throw new NotFoundException($"Value with key '{model.Key}' not found.");
            }
            if (!buildConfigurationService.IsValueInGroup(value.Id, group.Id))
            {
                throw new BadRequestException($"Value with key '{model.Key}' does not belong to group '{model.Group}'.");
            }
            buildConfigurationService.RemoveValueFromGroup(value.Id, group.Id);
        }
    }
}
