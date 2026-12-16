using RadarBackend.Configuration;
using RadarBackend.Exceptions.impl;
using RadarBackend.Libraries;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Provision;
using RadarBackend.Models.Output.Servers;
using RadarBackend.Queue;
using RadarBackend.Repositories;

namespace RadarBackend.Services.impl
{
    public class ProvisioningService(
        IApiUtils apiUtils,
        IBackendHelper backendHelper,
        IBuildService buildService,
        IJenkinsService jenkinsService,
        ILogger<ProvisioningService> logger,
        IFileUtils fileUtils,
        IMembershipService membershipService,
        IMessageQueue messageQueue,
        IProductService productService,
        IProvisioningRepository provisioningRepository,
        IRadarConfiguration radarConfiguration,
        IReverseProxyService reverseProxyService,
        ISystemService systemService,
        ITokenService tokenService,
        ITrace trace,
        TimeProvider timeProvider
    ) : IProvisioningService
    {
        private static readonly object syncLock = new object();

        /// <summary>
        /// Activates a standby server.
        /// </summary>
        /// <param name="serverId">The server id</param>
        /// <param name="productId">The product id</param>
        /// <param name="username">The name of the user that initiated the operation</param>
        public async Task Activate(int serverId, int productId, string username)
        {
            // get all other servers for product and delete them
            var servers = productService.GetServers(s => s.Product.ProductId == productId);
            foreach (var server in servers)
            {
                if (server.ServerId != serverId)
                {
                    await DestroyServer(server.ServerId, username);
                }
            }
            // activate selected stand-by server
            provisioningRepository.Activate(serverId);
        }

        /// <summary>
        /// Get server by id
        /// </summary>
        /// <param name="id">The server id</param>
        /// <returns>The server</returns>
        public Server GetServer(int id)
        {
            return provisioningRepository.GetServer(id);
        }

        /// <summary>
        /// Get the server status
        /// </summary>
        /// <param name="serverId">The server id</param>
        /// <returns>The server status</returns>
        public string GetServerStatus(int serverId)
        {
            return provisioningRepository.GetServerStatus(serverId);
        }

        /// <summary>
        /// Update the Status of a server using id, ip and Status
        /// </summary>
        /// <param name="model">The Id, Operation, Ip and Status of the Server to update</param>
        public void UpdateServerStatus(ProvisioningStatusModel? model)
        {
            Exception error;
            if (model == null)
            {
                error = new BadRequestException("Provisioning data received is null or you have a syntax error.");
                logger.LogError(error, "Failed to update server status.");
                throw error;
            }
            var server = provisioningRepository.GetServer(model.Id);
            if (server == null)
            {
                error = new NotFoundException("server", model.Id);
                logger.LogError(error, "Failed to update server status.");
                throw error;
            }
            var status = provisioningRepository.GetServerStatus(model.Id);
            if (backendHelper.IsNotNullOrEqual(status, model.Status.ToLower()))
            {
                status = model.Status;
                LogInfo(model.Operation, model.Id, "Updating Status to : " + model.Status);
            }
            var ip = server.Ip;
            if (backendHelper.IsNotNullOrEqual(server.Ip, model.Ip))
            {
                ip = model.Ip;
                LogInfo(model.Operation, model.Id, "Updating IP address to : " + model.Ip);
            }
            var vmName = server.VmName;
            if (backendHelper.IsNotNullOrEqual(server.VmName, model.VmName))
            {
                vmName = model.VmName;
                LogInfo(model.Operation, model.Id, "Updating VM name to : " + model.VmName);
            }
            provisioningRepository.UpdateServerStatus(model.Id, ip, vmName, status);
        }

        /// <summary>
        /// Gets a list of available VM templates
        /// </summary>
        /// <returns>List of VM templates</returns>
        public IEnumerable<VMTemplate> GetVmTemplates()
        {
            return apiUtils.GetVmTemplates();
        }

        /// <summary>
        /// Destroy a server
        /// </summary>
        /// <param name="id">The id server to be destroyed</param>
        /// <param name="username">The name of the user that initiated the operation</param>
        public async Task DestroyServer(int id, string username)
        {
            var server = provisioningRepository.GetServer(id);
            if (server == null)
            {
                throw new NotFoundException("server", id);
            }
            // To destroy a server a VM name is required
            if (string.IsNullOrEmpty(server.VmName))
            {
                throw new BadRequestException("The server cannot be destroyed as the VM name is not known yet. Try again later.");
            }
            LogInfo("destroy", id, "Destroy server triggered by " + username);
            var product = productService.GetProductById(server.ProductId);

            UpdateServerStatus(
                new ProvisioningStatusModel
                {
                    Id = server.Id,
                    Status = "Terminating",
                    Operation = "terminating",
                }
            );

            //Call groovy script from scripts folder
            LogInfo("destroy", id, "Putting " + product.ProductLongName + " into maintenance mode.");
            var script = fileUtils.ReadFile("Scripts/TerminateInstance.groovy");
            jenkinsService.Execute(product.ProductShortName, script);

            // Mark all running builds as Cancelled
            var cancelledBuilds = buildService.CancelAllBuildsForProduct(product);

            // Free all NPS leases in the BuildNode table associated with product
            cancelledBuilds?.ToList().ForEach(b => apiUtils.NpsFreeLease(b.BuildRecordId));

            // Evict product entry from cache
            reverseProxyService.EvictProductFromCache(product.ProductShortName);

            // Destroy
            provisioningRepository.DeleteServer(id);
            await messageQueue.DestroyServerAsync(trace.GetTraceId(), id, server.VmName);
        }

        /// <summary>
        /// Create a new server
        /// </summary>
        /// <param name="server">The server to be created</param>
        /// <returns>The server id</returns>
        public int CreateServer(Server server)
        {
            return provisioningRepository.CreateServer(server);
        }

        /// <summary>
        /// Provision a server
        /// </summary>
        /// <param name="model">The server provisioning model</param>
        /// <param name="username">The name of the user that initiated the operation</param>
        public async Task<ServerDto> ProvisionServer(ProvisionProductModel model, string username)
        {
            // Get the user
            var user = membershipService.GetUser(username)!;
            // Get the product
            var product = productService.GetProductById(model.ProductId);
            if (product == null)
            {
                throw new NotFoundException("product", model.ProductId);
            }

            // Validate template name and version
            var templates = apiUtils.GetVmTemplates();
            if (
                !templates
                    .Where(t =>
                        t.Name.ToLower() == model.TemplateName.ToLower()
                        && (t.Snapshots.Contains(model.TemplateVersion) || t.Released.Contains(model.TemplateVersion))
                    )
                    .Any()
            )
            {
                var error = new BadRequestException($"Requested template '{model.TemplateName} {model.TemplateVersion}' is not valid.");
                throw error;
            }

            // Check VM Size is not larger than allowed
            var vmSizes = systemService.GetEnumeratesByDomain(int.Parse(radarConfiguration.ValidVmSizeValuesDomain));
            var maxVmSize = vmSizes.Single(v => v.Text.ToLower().Trim() == product.MaxVmsize.ToLower());
            var selectedVmSize = vmSizes.SingleOrDefault(v => v.Text.ToLower().Trim() == model.VMSize.ToLower());
            if (selectedVmSize == null)
            {
                var error = new BadRequestException($"Invalid vm size '{model.VMSize}'.");
                throw error;
            }
            else if (maxVmSize.PromotionState < selectedVmSize.PromotionState)
            {
                var error = new BadRequestException($"The maximum VM size allowed for this product is '{product.MaxVmsize}'.");
                throw error;
            }
            // If the product has a server
            var server = productService.TryGetServer(product.ProductId);
            if (server != null && model.Active)
            {
                var serverId = server.ServerId;
                var status = provisioningRepository.GetServerStatus(serverId);
                // Check server status
                if (!new List<string> { "ready", "error" }.Contains(status))
                {
                    var error = new InvalidServerStatusException(status);
                    LogWarn("destroy", serverId, error.Message);
                    throw error;
                }
                // Evict product entry from cache
                reverseProxyService.EvictProductFromCache(product.ProductShortName);
                // Destroy
                await DestroyServer(serverId, username);
            }
            // Create a server in the database
            var vmName =
                "orbit-jenkins-"
                + product.ProductShortName.Replace(" ", "").Replace("_", "-").ToLowerInvariant()
                + "-"
                + timeProvider.GetUtcNow().UtcDateTime.ToString("yyyyMMddHHmmss");
            var id = provisioningRepository.CreateServer(
                new Server
                {
                    VmName = vmName,
                    VmSize = selectedVmSize.Text.Trim(),
                    ServerImageType = model.TemplateName,
                    ServerImageVersion = model.TemplateVersion,
                    CreatedBy = user.Id,
                    CreatedOn = timeProvider.GetUtcNow().UtcDateTime,
                    ProductId = product.ProductId,
                    Active = model.Active,
                }
            );
            // Get the radar token for the product
            var serviceAccount = membershipService.GetServiceAccountForProduct(product);
            var token = tokenService.GetToken(serviceAccount.Id, serviceAccount.Username, serviceAccount.IsServiceAccount);
            // Call provision
            await messageQueue.ProvisionServerAsync(
                trace.GetTraceId(),
                id,
                vmName,
                product.ProductShortName,
                product.ProductId,
                selectedVmSize.Text.Trim(),
                token.Token,
                "PROVISION",
                model.TemplateName,
                model.TemplateVersion,
                model.Active
            );
            return productService.GetServerByProduct(product.ProductId);
        }

        /// <summary>
        /// Get the names of active VMs
        /// </summary>
        /// <returns>List of VM names</returns>
        public IEnumerable<string> GetActiveVMs()
        {
            return provisioningRepository.GetActiveVMs();
        }

        /// <summary>
        /// Reconfigure a server
        /// </summary>
        /// <param name="id">The id of the server to be reconfigured</param>
        /// <param name="username">The name of the user that initiated the operation</param>
        public async Task ReconfigureServer(int id, string username)
        {
            var server = provisioningRepository.GetServer(id);
            if (server == null)
            {
                throw new NotFoundException("server", id);
            }
            else if (server.Ip == null)
            {
                throw new BadRequestException($"The vm ip is not known for server {id}.");
            }
            if (!server.Active)
            {
                await Activate(server.Id, server.ProductId, username);
            }
            var product = productService.GetProductById(server.ProductId);
            LogInfo("reconfigure", id, "Reconfigure server triggered by " + username);
            var status = provisioningRepository.GetServerStatus(id);
            // Check server status
            if (!new string[2] { "ready", "standby" }.Contains(status))
            {
                var error = new InvalidServerStatusException(status);
                LogWarn("reconfigure", id, error.Message);
                throw error;
            }
            // Get the radar token for the product
            var serviceAccount = membershipService.GetServiceAccountForProduct(product);
            var token = tokenService.GetToken(serviceAccount.Id, serviceAccount.Username, serviceAccount.IsServiceAccount);
            // Reconfigure
            await messageQueue.ReconfigureServerAsync(
                trace.GetTraceId(),
                server.Id,
                server.VmName,
                product.ProductShortName,
                product.ProductId,
                server.VmSize,
                token.Token,
                status == "standby" ? "CONFIGURE" : "RECONFIGURE"
            );
            // Update server status
            UpdateServerStatus(
                new ProvisioningStatusModel
                {
                    Id = server.Id,
                    Status = "Configuring",
                    Operation = "reconfigure",
                }
            );
        }

        /// <summary>
        /// Reboot a server
        /// </summary>
        /// <param name="id">The id server to be rebooted</param>
        /// <param name="username">The name of the user that initiated the operation</param>
        public async Task RebootServer(int id, string username)
        {
            var server = provisioningRepository.GetServer(id);
            if (server == null)
            {
                throw new NotFoundException("server", id);
            }
            else if (server.VmName == null)
            {
                throw new BadRequestException($"The vm name is not known for server {id}.");
            }
            else if (server.Ip == null)
            {
                throw new BadRequestException($"The vm ip is not known for server {id}.");
            }
            LogInfo("reboot", id, "Reboot server triggered by " + username);
            var status = provisioningRepository.GetServerStatus(id);
            //Check server status
            if (status != "ready")
            {
                var error = new InvalidServerStatusException(status);
                LogWarn("reboot", id, error.Message);
                throw error;
            }
            var product = productService.GetProductById(server.ProductId);
            //Reboot
            await messageQueue.RebootServerAsync(trace.GetTraceId(), id, server.VmName);
            // Update server status
            UpdateServerStatus(
                new ProvisioningStatusModel
                {
                    Id = server.Id,
                    Status = "Restarting",
                    Operation = "reboot",
                }
            );
        }

        /// <summary>
        /// Logs an info message to the provisioning log
        /// </summary>
        /// <param name="operation">The operation being performed</param>
        /// <param name="serverId">The server id</param>
        /// <param name="message">The message to log</param>
        public void LogInfo(string operation, int? serverId, string message)
        {
            Log("Info", operation, serverId, message);
        }

        /// <summary>
        /// Logs an warning message to the provisioning log
        /// </summary>
        /// <param name="operation">The operation being performed</param>
        /// <param name="serverId">The server id</param>
        /// <param name="message">The message to log</param>
        public void LogWarn(string operation, int? serverId, string message)
        {
            Log("Warn", operation, serverId, message);
        }

        /// <summary>
        /// Logs an error message to the provisioning log
        /// </summary>
        /// <param name="operation">The operation being performed</param>
        /// <param name="serverId">The server id</param>
        /// <param name="message">The message to log</param>
        public void LogError(string operation, int? serverId, string message)
        {
            Log("Error", operation, serverId, message);
        }

        /// <summary>
        /// Logs a message to the provisining log
        /// </summary>
        /// <param name="type">The type of message to log</param>
        /// <param name="operation">The operation being performed</param>
        /// <param name="serverId">The server id</param>
        /// <param name="message">The message to log</param>
        private void Log(string type, string operation, int? serverId, string message)
        {
            if (serverId != null)
            {
                provisioningRepository.UpdateProvisioningLog(
                    new ServerLogging
                    {
                        CreatedOn = timeProvider.GetUtcNow().UtcDateTime,
                        Type = type,
                        Id = (int)serverId,
                        Message = message,
                        Operation = operation,
                    }
                );
            }
        }

        /// <summary>
        /// Returns the creation time of a server or null,
        /// if there is no server for the product that the build record belongs to.
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <returns>The server creation time</returns>
        public DateTime? GetServerCreationTime(int buildRecordId)
        {
            return provisioningRepository.GetServerCreationTime(buildRecordId);
        }
    }
}
