using System.ComponentModel.DataAnnotations;
using Amazon.SecretsManager;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using RadarBackend.Attributes;
using RadarBackend.Exceptions.impl;
using RadarBackend.Models.Local.Credential;
using RadarBackend.Models.Local.Security;
using RadarBackend.Models.Output.Credential;
using RadarBackend.Services;

namespace RadarBackend.Controllers
{
    /// <summary>
    /// Credential controller.
    /// </summary>
    [Authorize]
    [Route("api/[controller]")]
    [Produces("application/json")]
    public class CredentialController(ICredentialConfigService credentialConfigService, ILogger<CredentialController> logger)
        : BaseController
    {
        /// <summary>
        /// Get the list of configured credentials for a product.
        /// </summary>
        /// <param name="productId">The product id.</param>
        /// <returns>The list of credentials.</returns>
        [HttpGet("All")]
        public async Task<IEnumerable<CredentialDto>> All([Required] int productId) => await credentialConfigService.Get(productId);

        /// <summary>
        /// Create a credential for a product.
        /// </summary>
        /// <param name="model">The credential model.</param>
        [HttpPost("Create")]
        [ProductAction(AuthorizationArgumentsType.ProductIdInModel, "ProductId")]
        public async Task<CredentialDto> Create([Required] JenkinsCredentialModel model)
        {
            try
            {
                return await credentialConfigService.Create(model);
            }
            catch (AmazonSecretsManagerException ex)
            {
                logger.LogError(ex, "Failed to create credential");
                throw new BadRequestException(ex.Message);
            }
        }

        /// <summary>
        /// Update a credential for a product.
        /// </summary>
        /// <param name="model">The credential model.</param>
        [HttpPost("Update")]
        [ProductAction(AuthorizationArgumentsType.ProductIdInModel, "ProductId")]
        public async Task<CredentialDto> Update([Required] JenkinsCredentialModel model)
        {
            try
            {
                return await credentialConfigService.Update(model);
            }
            catch (AmazonSecretsManagerException ex)
            {
                logger.LogError(ex, "Failed to update credential");
                throw new BadRequestException(ex.Message);
            }
        }

        /// <summary>
        /// Delete a credential for a product.
        /// </summary>
        /// <param name="model">The credential model.</param>
        [HttpPost("Delete")]
        [ProductAction(AuthorizationArgumentsType.ProductIdInModel, "ProductId")]
        public async Task<CredentialDto>? Delete([Required] JenkinsCredentialModel model)
        {
            try
            {
                return await credentialConfigService.Delete(model);
            }
            catch (AmazonSecretsManagerException ex)
            {
                logger.LogError(ex, "Failed to delete credential");
                throw new BadRequestException(ex.Message);
            }
        }
    }
}
