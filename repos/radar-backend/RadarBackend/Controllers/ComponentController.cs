using System.ComponentModel.DataAnnotations;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using RadarBackend.Attributes;
using RadarBackend.Exceptions.impl;
using RadarBackend.Filters;
using RadarBackend.Libraries;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Security;
using RadarBackend.Models.Local.Taxonomy;
using RadarBackend.Models.Output;
using RadarBackend.Models.Output.Taxonomy;
using RadarBackend.Security;
using RadarBackend.Services;
using Swashbuckle.AspNetCore.Annotations;

namespace RadarBackend.Controllers
{
    /// <summary>
    /// Component controller.
    /// </summary>
    [Authorize]
    [Route("api/[controller]")]
    [Produces("application/json")]
    public class ComponentController(
        IBackendHelper _backendHelper,
        IClaimHandler _claimHandler,
        ILogger<ComponentController> _logger,
        TimeProvider timeProvider,
        IBuildService _buildService,
        IComponentService _componentService,
        IJenkinsService _jenkinsService,
        IProductService _productService,
        INotificationService _notificationService
    ) : BaseController
    {
        /// <summary>
        /// Create a new component.
        /// </summary>
        /// <param name="model">The component model.</param>
        /// <returns>The id of the created component.</returns>
        [HttpPost("CreateConfig")]
        [ValidateModelFilter]
        [ProductAction(AuthorizationArgumentsType.ProductIdInModel, "productId")]
        [ProducesResponseType(typeof(IdDto), 200)]
        [SwaggerResponse(404, "Product not found.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Component already exists.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Validation failed.", typeof(ErrorResponse))]
        public IdDto CreateConfig([Required] CreateComponentModel model)
        {
            if (!_productService.ProductExistsById(model.productId))
            {
                throw new NotFoundException("product", model.productId);
            }
            //Check if the component name exists
            var componentNameExists = _componentService.getComponentConfigByProductIdAndName(model.productId, model.shortName);
            if (componentNameExists != null)
            {
                throw new AlreadyExistsException("component", model.shortName, "short name");
            }
            //Check if the component long name exists
            var componentLongNameExists = _componentService.getComponentConfigByProductIdAndLongName(model.productId, model.longName);
            if (componentLongNameExists != null)
            {
                throw new AlreadyExistsException("component", model.longName, "long name");
            }

            string namingValidationError = ValidateComponentValues(model);
            if (!string.IsNullOrEmpty(namingValidationError))
            {
                throw new BadRequestException(namingValidationError);
            }
            var component = _componentService.CreateNewComponentConfig(
                new ComponentConfig
                {
                    ShortName = model.shortName,
                    LongName = model.longName,
                    ProductId = model.productId,
                    CreatedBy = _claimHandler.GetLoggedInUserId(),
                    CreatedOn = timeProvider.GetUtcNow().UtcDateTime,
                    WhitelistingPromotionState = model.whitelistingPromotionState,
                    Active = true,
                    WhitelistingExclusions = model
                        .whitelistingExclusions.Where(x => !string.IsNullOrEmpty(x))
                        .Select(x => new ComponentConfigWhitelistingExclusions { Value = x })
                        .ToList(),
                }
            );
            return new IdDto { Id = component.Id };
        }

        /// <summary>
        /// Get all components by product id.
        /// </summary>
        /// <param name="productId">The product id.</param>
        /// <returns>The list of components.</returns>
        [HttpGet("GetComponentsByProductId")]
        [ProducesResponseType(typeof(IEnumerable<ComponentDto>), 200)]
        public IEnumerable<ComponentDto> GetComponentsByProductId([Required] int productId)
        {
            var components = _componentService.GetComponentsByProductId(productId);
            return components.Select(c => ComponentDto.Create(c));
        }

        /// <summary>
        /// Get all component configs by product id.
        /// </summary>
        /// <param name="productId">The product id.</param>
        /// <returns>The list of component configs.</returns>
        [HttpGet("GetComponentConfigsByProductId")]
        public IEnumerable<ComponentConfigDto> GetComponentConfigsByProductId([Required] int productId)
        {
            var configs = _componentService.getComponentConfigsByProductId(productId);
            return configs.Select(c => ComponentConfigDto.Create(c));
        }

        /// <summary>
        /// Get all component names.
        /// </summary>
        /// <returns>The list of component names.</returns>
        [HttpGet("GetAllComponentNames")]
        [ProducesResponseType(typeof(IEnumerable<ComponentNameDto>), 200)]
        public IEnumerable<ComponentNameDto> GetAllComponentNames()
        {
            var components = _componentService.GetAllActiveComponents();
            return components.Select(c => ComponentNameDto.Create(c.Config));
        }

        /// <summary>
        /// Get component versions by component name.
        /// </summary>
        /// <param name="name">The component name.</param>
        /// <returns>The list of component versions.</returns>
        [HttpGet("GetComponentVersionsByName")]
        [ProducesResponseType(typeof(IEnumerable<ComponentDto>), 200)]
        public IEnumerable<ComponentDto> GetComponentVersionsByName([Required] string name)
        {
            var components = _componentService.GetComponentsByName(name);
            return components.Select(c => ComponentDto.Create(c));
        }

        /// <summary>
        /// Update a component config.
        /// </summary>
        /// <param name="model">The component model.</param>
        [HttpPost("UpdateConfig")]
        [ValidateModelFilter]
        [ProductAction(AuthorizationArgumentsType.ComponentConfigIdInModel, "id")]
        [ProducesResponseType(204)]
        [SwaggerResponse(404, "Component not found.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Invalid server status.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Validation failed.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Component not changed.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Component already exists.", typeof(ErrorResponse))]
        public void UpdateConfig([Required] UpdateComponentModel model)
        {
            var configExists = _componentService.getComponentConfigById(model.id);
            if (configExists == null)
            {
                throw new NotFoundException("component config", model.id);
            }
            var status = _productService.GetServerStatus(configExists.ProductId);
            if (status != "ready" && status != "none")
            {
                throw new InvalidServerStatusException(status);
            }
            //Any validation errors?
            string validationError = ValidateComponentValues(model);
            if (!string.IsNullOrEmpty(validationError))
            {
                throw new BadRequestException(validationError);
            }
            //Check if component has changed
            if (model.Equals(configExists))
            {
                throw new BadRequestException("The component config has not changed.");
            }
            //Check if name already exists
            var existingName = _componentService.getComponentConfigByProductIdAndName(configExists.ProductId, model.shortName);
            if (existingName != null && existingName.Id != model.id)
            {
                throw new AlreadyExistsException("component", model.shortName, "short name");
            }
            //Check if the component long name exists
            var componentLongNameExists = _componentService.getComponentConfigByProductIdAndLongName(
                configExists.ProductId,
                model.longName
            );
            if (componentLongNameExists != null && componentLongNameExists.Id != model.id)
            {
                throw new AlreadyExistsException("component", model.longName, "long name");
            }
            bool justUpdateDatabase = false;
            if (status == "none")
            {
                _logger.LogInformation($"Product server does not exist, only updating component '{configExists.ShortName}' in DB.");
                justUpdateDatabase = true;
            }
            //Create the updated component
            var updatedComponentConfig = new ComponentConfig
            {
                Id = model.id,
                ShortName = model.shortName,
                LongName = model.longName,
                ProductId = model.productId,
                UpdatedBy = _claimHandler.GetLoggedInUserId(),
                UpdatedOn = timeProvider.GetUtcNow().UtcDateTime,
                WhitelistingPromotionState = model.whitelistingPromotionState,
                Active = model.active,
                WhitelistingExclusions = model
                    .whitelistingExclusions.Where(x => !string.IsNullOrEmpty(x))
                    .Select(x => new ComponentConfigWhitelistingExclusions { Value = x })
                    .ToList(),
            };
            // update database
            _componentService.UpdateComponentConfig(updatedComponentConfig);

            if (!justUpdateDatabase)
            {
                var product = _productService.GetProductById(configExists.ProductId);
                var oldFolderName = product.ProductShortName.Replace(" ", "_") + "/" + configExists.ShortName.Replace(" ", "_");
                bool folderExists = _jenkinsService.FolderExists(product.ProductShortName, oldFolderName);
                // Update build system
                if (configExists.Active != updatedComponentConfig.Active)
                {
                    if (updatedComponentConfig.Active)
                    {
                        _productService.CreateJobsForComponent(configExists);
                    }
                    else if (folderExists)
                    {
                        _jenkinsService.DeleteFolder(product.ProductShortName, oldFolderName);
                    }
                }
                else if (folderExists && configExists.ShortName != updatedComponentConfig.ShortName)
                {
                    var newFolderName = updatedComponentConfig.ShortName;
                    _jenkinsService.RenameFolder(product.ProductShortName, oldFolderName, newFolderName);
                }
            }

            if (configExists.ShortName != updatedComponentConfig.ShortName || configExists.LongName != updatedComponentConfig.LongName)
            {
                _notificationService.Notify(
                    model.productId,
                    "Component Name Change",
                    new
                    {
                        Username = _claimHandler.GetLoggedInUsername(),
                        OldComponentShortName = configExists.ShortName,
                        OldComponentLongName = configExists.LongName,
                        NewComponentShortName = updatedComponentConfig.ShortName,
                        NewComponentLongName = updatedComponentConfig.LongName,
                    }
                );
            }
        }

        /// <summary>
        /// Get components by config id.
        /// </summary>
        /// <param name="configId">The config id.</param>
        /// <returns>The list of component versions.</returns>
        [HttpGet("GetComponentsByConfigId")]
        [ProducesResponseType(typeof(IEnumerable<ComponentDto>), 200)]
        public IEnumerable<ComponentDto> GetComponentsByConfigId([Required] int configId)
        {
            var components = _componentService.GetComponentsByConfigId(configId);
            return components.Select(c => ComponentDto.Create(c));
        }

        /// <summary>
        /// Manage a component version.
        /// </summary>
        /// <param name="model">The component model.</param>
        [HttpPost("ManageComponentVersion")]
        [ValidateModelFilter]
        [ProductAction(AuthorizationArgumentsType.ComponentIdInModel, "id")]
        [ProducesResponseType(204)]
        [SwaggerResponse(404, "Component not found.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Validation failed.", typeof(ErrorResponse))]
        public void ManageComponentVersion([Required] UpdateComponentVersionModel model)
        {
            //Check if configuration id exists
            var componentExists = _componentService.getComponentById(model.id);
            if (componentExists == null)
            {
                throw new NotFoundException("component", model.id);
            }
            // If a next build number is provided by customer
            if (model.NextBuildNumber != null)
            {
                // Current latest existing build number + 1
                int nextBuildNumber = _buildService.GetNextBuildNumber(model.id);
                // The provided next build number has to be larger than current existing latest build number
                if (model.NextBuildNumber >= nextBuildNumber)
                {
                    componentExists.NextBuildNumber = model.NextBuildNumber;
                }
                else
                {
                    throw new BadRequestException($"The next build number must be at least '{nextBuildNumber}'.");
                }
            }
            else
            {
                componentExists.NextBuildNumber = null;
            }
            componentExists.Active = model.active ? 1 : 0;
            componentExists.UpdatedBy = _claimHandler.GetLoggedInUserId();
            componentExists.UpdatedOn = timeProvider.GetUtcNow().UtcDateTime;
            _componentService.UpdateComponent(componentExists);
        }

        /// <summary>
        /// Validates component values.
        /// </summary>
        /// <param name="model">The component model to validate.</param>
        /// <returns>An error message or empty string if success.</returns>
        private string ValidateComponentValues(CreateComponentModel model)
        {
            string error = _backendHelper.validateAgainstTaxonomyNameRegEx(model.shortName);
            if (!string.IsNullOrEmpty(error))
            {
                return "Short name is incorrect. " + error;
            }
            if (model.shortName.Contains(" "))
            {
                return "Short name is incorrect. Please use _ instead of spaces.";
            }
            error = _backendHelper.validateAgainstTaxonomyNameRegEx(model.longName);
            if (!string.IsNullOrEmpty(error))
            {
                return "Long name is incorrect. " + error;
            }
            return string.Empty;
        }
    }
}
