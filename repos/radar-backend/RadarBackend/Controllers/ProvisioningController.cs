using System.ComponentModel.DataAnnotations;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using RadarBackend.Attributes;
using RadarBackend.Exceptions.impl;
using RadarBackend.Filters;
using RadarBackend.Libraries;
using RadarBackend.Models.Local.Provision;
using RadarBackend.Models.Local.Security;
using RadarBackend.Models.Output;
using RadarBackend.Models.Output.Build;
using RadarBackend.Models.Output.Servers;
using RadarBackend.Security;
using RadarBackend.Services;
using Swashbuckle.AspNetCore.Annotations;

namespace RadarBackend.Controllers
{
    /// <summary>
    /// Provisioning controller.
    /// </summary>
    [Authorize]
    [Route("api/[controller]")]
    [Produces("application/json")]
    public class ProvisioningController(
        IBackgroundWorker worker,
        IClaimHandler claimHandler,
        IProductService productService,
        IProvisioningService provisioningService
    ) : BaseController
    {
        /// <summary>
        /// Get a server by id.
        /// </summary>
        /// <param name="serverId">The server id.</param>
        [HttpGet("Server")]
        [ProducesResponseType(typeof(ServerDto), 200)]
        [SwaggerResponse(404, "Server not found.", typeof(ErrorResponse))]
        public ServerDto Server([Required] int serverId)
        {
            return productService.GetServer(serverId);
        }

        /// <summary>
        /// Update the provisioning status of the server, with optional Ip.
        /// </summary>
        /// <param name="model">The provisioning model.</param>
        [HttpPost("Success")]
        [ValidateModelFilter]
        [ProducesResponseType(204)]
        [SwaggerResponse(400, "Invalid request payload.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Server not found.", typeof(ErrorResponse))]
        public void Success([Required] ProvisioningStatusModel model)
        {
            provisioningService.UpdateServerStatus(model);
        }

        /// <summary>
        /// Log errors thrown by the provisioner when creating/destroying a server.
        /// </summary>
        /// <param name="model">The server log model.</param>
        [HttpPost("Error")]
        [ValidateModelFilter]
        [ProducesResponseType(204)]
        [SwaggerResponse(400, "Invalid request payload.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Server not found.", typeof(ErrorResponse))]
        public void Error([Required] ProvisioningLogModel model)
        {
            provisioningService.LogError(model.Operation, model.Id, model.Message);
            provisioningService.UpdateServerStatus(
                new ProvisioningStatusModel
                {
                    Id = model.Id,
                    Operation = model.Operation,
                    Status = "Error",
                }
            );
        }

        /// <summary>
        /// Gets the list of available VM templates.
        /// </summary>
        /// <returns>The list of available VM templates.</returns>
        [HttpGet("Templates")]
        public IEnumerable<VMTemplate> Templates() => provisioningService.GetVmTemplates();

        /// <summary>
        /// Destroy a server.
        /// </summary>
        /// <param name="model">The provisioning model.</param>
        [HttpPost("Destroy")]
        [ValidateModelFilter]
        [ProductAction(AuthorizationArgumentsType.ServerIdInModel, "ServerId")]
        [ProducesResponseType(204)]
        [SwaggerResponse(404, "Server not found.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "VM name not known.", typeof(ErrorResponse))]
        public async Task Destroy([Required] ActionByServerId model) =>
            await provisioningService.DestroyServer(model.ServerId, claimHandler.GetLoggedInUsername());

        /// <summary>
        /// Destroy a collection of servers.
        /// </summary>
        /// <param name="model">The provisioning model.</param>
        [HttpPost("BulkDestroy")]
        [ValidateModelFilter]
        [ProducesResponseType(204)]
        public void BulkDestroy([Required] ActionByServerIds model)
        {
            var username = claimHandler.GetLoggedInUsername();
            foreach (var id in model.ServerIds)
            {
                worker.Enqueue(async sp => await sp.GetRequiredService<IProvisioningService>().DestroyServer(id, username));
            }
        }

        /// <summary>
        /// Provision a server.
        /// </summary>
        /// <param name="model">The provisioning model.</param>
        [HttpPost("Provision")]
        [ValidateModelFilter]
        [ProductAction(AuthorizationArgumentsType.ProductIdInModel, "ProductId")]
        [ProducesResponseType(typeof(ServerDto), 200)]
        [SwaggerResponse(404, "Product not found.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Invalid vm template.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Invalid vm size.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "No IP addresses available.", typeof(ErrorResponse))]
        public async Task<ServerDto> Provision([Required] ProvisionProductModel model)
        {
            return await provisioningService.ProvisionServer(model, claimHandler.GetLoggedInUsername());
        }

        /// <summary>
        /// Provision a collection of servers.
        /// </summary>
        /// <param name="model">The provisioning model.</param>
        [HttpPost("BulkProvision")]
        [ValidateModelFilter]
        [ProducesResponseType(204)]
        public void BulkProvision([Required] ProvisionProductsModel model)
        {
            var username = claimHandler.GetLoggedInUsername();
            foreach (var productId in model.ProductIds)
            {
                var productModel = new ProvisionProductModel
                {
                    ProductId = productId,
                    TemplateName = model.TemplateName,
                    TemplateVersion = model.TemplateVersion,
                    VMSize = model.VMSize,
                    Active = model.Active,
                };
                worker.Enqueue(async sp => await sp.GetRequiredService<IProvisioningService>().ProvisionServer(productModel, username));
            }
        }

        /// <summary>
        /// Get a list of server names registered with a product.
        /// </summary>
        /// <returns>
        /// List of server names associated with a product.
        /// </returns>
        [HttpGet("GetActiveVMs")]
        public IEnumerable<string> GetActiveVMs()
        {
            return provisioningService.GetActiveVMs();
        }

        /// <summary>
        /// Reboot a server.
        /// </summary>
        /// <param name="model">The provisioning model.</param>
        [HttpPost("Reboot")]
        [ValidateModelFilter]
        [ProductAction(AuthorizationArgumentsType.ServerIdInModel, "ServerId")]
        [ProducesResponseType(204)]
        [SwaggerResponse(404, "Product not found.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Server not found.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Invalid server status.", typeof(ErrorResponse))]
        public async Task Reboot([Required] ActionByServerId model) =>
            await provisioningService.RebootServer(model.ServerId, claimHandler.GetLoggedInUsername());

        /// <summary>
        /// Reboot a collection of servers.
        /// </summary>
        /// <param name="model">The provisioning model.</param>
        [HttpPost("BulkReboot")]
        [ValidateModelFilter]
        [ProducesResponseType(204)]
        public void BulkReboot([Required] ActionByServerIds model)
        {
            var username = claimHandler.GetLoggedInUsername();
            foreach (var id in model.ServerIds)
            {
                worker.Enqueue(async sp => await sp.GetRequiredService<IProvisioningService>().RebootServer(id, username));
            }
        }

        /// <summary>
        /// Re-configure a server.
        /// </summary>
        /// <param name="model">The provisioning model.</param>
        [HttpPost("Reconfigure")]
        [ValidateModelFilter]
        [ProductAction(AuthorizationArgumentsType.ServerIdInModel, "ServerId")]
        [ProducesResponseType(204)]
        [SwaggerResponse(404, "Product not found.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Server not found.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Invalid server status.", typeof(ErrorResponse))]
        public async Task Reconfigure([Required] ActionByServerId model)
        {
            await provisioningService.ReconfigureServer(model.ServerId, claimHandler.GetLoggedInUsername());
        }

        /// <summary>
        /// Re-configure a collection of servers.
        /// </summary>
        /// <param name="model">The provisioning model.</param>
        [HttpPost("BulkReconfigure")]
        [ValidateModelFilter]
        [ProducesResponseType(204)]
        public void BulkReconfigure([Required] ActionByServerIds model)
        {
            var username = claimHandler.GetLoggedInUsername();
            foreach (var id in model.ServerIds)
            {
                worker.Enqueue(async sp => await sp.GetRequiredService<IProvisioningService>().ReconfigureServer(id, username));
            }
        }
    }
}
