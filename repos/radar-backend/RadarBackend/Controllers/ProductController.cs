using System.ComponentModel.DataAnnotations;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using RadarBackend.Attributes;
using RadarBackend.Configuration;
using RadarBackend.Exceptions.impl;
using RadarBackend.Filters;
using RadarBackend.Helpers;
using RadarBackend.Libraries;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local;
using RadarBackend.Models.Local.Provision;
using RadarBackend.Models.Local.Security;
using RadarBackend.Models.Local.Taxonomy;
using RadarBackend.Models.Output;
using RadarBackend.Models.Output.Servers;
using RadarBackend.Models.Output.Taxonomy;
using RadarBackend.Queue;
using RadarBackend.Security;
using RadarBackend.Services;
using Swashbuckle.AspNetCore.Annotations;

namespace RadarBackend.Controllers
{
    /// <summary>
    /// Product controller.
    /// </summary>
    [Authorize]
    [Route("api/[controller]")]
    [Produces("application/json")]
    public class ProductController(
        IBackendHelper backendHelper,
        IClaimHandler claimHandler,
        IJenkinsService jenkinsService,
        IMembershipService membershipService,
        IMessageQueue messageQueue,
        INotificationService notificationService,
        IProductService productService,
        IProvisioningService provisioningService,
        IRadarConfiguration radarConfiguration,
        IReverseProxyService reverseProxyService,
        ISystemService systemService,
        ITokenService tokenService,
        ITrace trace,
        TimeProvider timeProvider
    ) : BaseController
    {
        /// <summary>
        /// Create a new product.
        /// </summary>
        /// <param name="model">The product model.</param>
        [HttpPost("Create")]
        [AllowEveryone]
        [ValidateModelFilter]
        public IdDto Create([Required] CreateProductModel model)
        {
            model.LongName = model.LongName.Trim();
            model.ShortName = model.ShortName.Trim();
            var productNameExists = productService.GetProductByShortName(model.ShortName);
            if (productNameExists != null)
            {
                throw new AlreadyExistsException("product", model.ShortName, "short name");
            }
            var productLongNameExists = productService.GetProductByLongName(model.LongName);
            if (productLongNameExists != null)
            {
                throw new AlreadyExistsException("product", model.LongName, "long name");
            }
            //Validate naming
            string namingValidationError = ValidateProductValues(model);
            if (!string.IsNullOrEmpty(namingValidationError))
            {
                throw new BadRequestException(namingValidationError);
            }
            var productAdminUser = membershipService.GetUser(claimHandler.GetLoggedInUsername());
            int currentUserId = claimHandler.GetLoggedInUserId();
            var id = productService.CreateProduct(
                new Product
                {
                    ProductShortName = model.ShortName,
                    ProductLongName = model.LongName,
                    Active = 1,
                    CreatedBy = currentUserId,
                    CreatedOn = timeProvider.GetUtcNow().UtcDateTime,
                    MaxVmsize = "small",
                    CanKeepNodeOnFailure = false,
                    CostCenter = productAdminUser?.CostCenter,
                    BusinessGroup = productAdminUser?.BusinessGroup,
                    BusinessUnit = productAdminUser?.BusinessUnit,
                }
            );
            var radarUser = membershipService.GetUser("radar");
            membershipService.AddUsersToProduct(new int[] { currentUserId }, id, radarUser.Id);
            return new IdDto { Id = id };
        }

        /// <summary>
        /// Obsolete. Use GetAllProducts()
        /// </summary>
        [HttpGet("GetProductsBySolutionId")]
        [Obsolete("Use GetAllProducts instead.")]
        public IEnumerable<ProductDto> GetProductsBySolutionId()
        {
            return GetAllProducts();
        }

        /// <summary>
        /// Get all products.
        /// </summary>
        /// <returns>The list of products.</returns>
        [HttpGet("GetAllProducts")]
        public IEnumerable<ProductDto> GetAllProducts()
        {
            return productService.GetProducts(p => true);
        }

        /// <summary>
        /// Get a product by short name.
        /// </summary>
        /// <returns>The product.</returns>
        [HttpGet("GetProductByShortName")]
        public ProductDto GetProductByShortName([Required] string shortName)
        {
            var product = productService.GetProductByShortName(shortName);
            if (product == null)
            {
                throw new NotFoundException("product", shortName);
            }
            return product;
        }

        /// <summary>
        /// Update a product.
        /// </summary>
        /// <param name="model">The product model.</param>
        [HttpPost("Update")]
        [ValidateModelFilter]
        [ProducesResponseType(204)]
        [ProductAction(AuthorizationArgumentsType.ProductIdInModel, "Id")]
        public async Task Update([Required] UpdateProductModel model)
        {
            model.ShortName = model.ShortName.Trim();
            model.LongName = model.LongName.Trim();
            var productExists = ObjectHelper.ShallowClone(productService.GetProductById(model.Id));
            if (productExists == null)
            {
                throw new NotFoundException("product", model.Id);
            }
            var productNameExists = productService.GetProductByShortName(model.ShortName);
            if (productNameExists != null && productNameExists.ProductID != model.Id)
            {
                throw new AlreadyExistsException("product", model.ShortName, "short name");
            }
            var productLongNameExists = productService.GetProductByLongName(model.LongName);
            if (productLongNameExists != null && productLongNameExists.ProductId != model.Id)
            {
                throw new AlreadyExistsException("product", model.LongName, "long name");
            }
            // Validate naming
            string namingValidationError = ValidateProductValues(model);
            if (!string.IsNullOrEmpty(namingValidationError))
            {
                throw new BadRequestException(namingValidationError);
            }
            var status = productService.GetServerStatus(productExists.ProductId);

            //Check if the server exists
            if (status != "none" && status != "ready")
            {
                throw new InvalidServerStatusException(status);
            }
            //Check if server exists and user been warned of server restart on rename
            if (status != "none" && model.User_warned != true && model.ShortName != productExists.ProductShortName)
            {
                throw new ConflictException("The product cannot be updated as the user has not been warned of restart");
            }

            if (status == "ready" && productExists.ProductShortName != model.ShortName)
            {
                string oldFolderName = productExists.ProductShortName.Replace(" ", "_");
                string newFolderName = model.ShortName;
                if (jenkinsService.FolderExists(productExists.ProductShortName, oldFolderName))
                {
                    jenkinsService.RenameFolder(productExists.ProductShortName, oldFolderName, newFolderName);
                }
            }

            var updatedProduct = new Product
            {
                ProductId = model.Id,
                ProductShortName = model.ShortName,
                ProductLongName = model.LongName,
                UpdatedBy = claimHandler.GetLoggedInUserId(),
                UpdatedOn = timeProvider.GetUtcNow().UtcDateTime,
                Active = 1,
            };

            // update database
            productService.UpdateProduct(updatedProduct);

            // if product name changed, evict the old product name
            // from the cache on the reverse proxy server, and change name on server
            if (status == "ready" && productExists.ProductShortName != model.ShortName)
            {
                var server = productService.GetServerByProduct(productExists.ProductId);
                reverseProxyService.EvictProductFromCache(productExists.ProductShortName);

                provisioningService.LogInfo("renaming", server.ServerId, "Renaming server to " + model.ShortName);
                provisioningService.UpdateServerStatus(
                    new ProvisioningStatusModel
                    {
                        Id = server.ServerId,
                        Operation = "renaming",
                        Status = "Configuring",
                    }
                );

                // Get the radar token for the product
                var user = membershipService.GetServiceAccountForProduct(updatedProduct);
                var token = tokenService.GetToken(user.Id, user.Username, true);

                // Call to the provisioner
                await messageQueue.ReconfigureServerAsync(
                    trace.GetTraceId(),
                    server.ServerId,
                    server.VMName,
                    model.ShortName,
                    model.Id,
                    server.VMSize,
                    token.Token,
                    "RENAME"
                );
            }
            if (
                productExists.ProductShortName != updatedProduct.ProductShortName
                || productExists.ProductLongName != updatedProduct.ProductLongName
            )
            {
                notificationService.Notify(
                    model.Id,
                    "Product Name Change",
                    new
                    {
                        Username = claimHandler.GetLoggedInUsername(),
                        OldProductShortName = productExists.ProductShortName,
                        OldProductLongName = productExists.ProductLongName,
                        NewProductShortName = updatedProduct.ProductShortName,
                        NewProductLongName = updatedProduct.ProductLongName,
                    }
                );
            }
        }

        /// <summary>
        /// Validates product values
        /// </summary>
        /// <param name="model">The product model to validate</param>
        /// <returns>An error message or empty string if success</returns>
        private string ValidateProductValues(CreateProductModel model)
        {
            string error = backendHelper.validateAgainstTaxonomyNameRegEx(model.ShortName);
            if (!string.IsNullOrEmpty(error))
            {
                return "Short name is incorrect. " + error;
            }
            if (model.ShortName.Trim().ToUpperInvariant() == "ADMIN")
            {
                return "Invalid product name.";
            }
            if (model.ShortName.Contains("_"))
            {
                return "Short name is incorrect. Please use spaces instead of _";
            }
            error = backendHelper.validateAgainstTaxonomyNameRegEx(model.LongName);
            if (!string.IsNullOrEmpty(error))
            {
                return "Long name is incorrect. " + error;
            }
            return string.Empty;
        }

        /// <summary>
        /// Get a server by product id.
        /// </summary>
        /// <param name="productId">The product id</param>
        /// <returns>The server object.</returns>
        [HttpGet("Server")]
        public ServerDto Server([Required] int productId) => productService.GetServerByProduct(productId);

        /// <summary>
        /// Update the max vm size for a product.
        /// </summary>
        /// <param name="model">The max size model.</param>
        [HttpPost("UpdateMaxVmSize")]
        [ProducesResponseType(204)]
        public void UpdateMaxVmSize([Required] MaxVMSizeData model)
        {
            if (!productService.ProductExistsById(model.ProductID))
            {
                throw new NotFoundException("product", model.ProductID);
            }
            var vmSizes = systemService.GetEnumeratesByDomain(int.Parse(radarConfiguration.ValidVmSizeValuesDomain));
            var selectedVmSize = vmSizes.SingleOrDefault(v => v.Text.ToLower().Trim() == model.MaxVMSize.ToLower());
            if (selectedVmSize == null)
            {
                throw new BadRequestException($"Invalid VM size '{model.MaxVMSize}' selected.");
            }
            productService.UpdateMaxVmSize(model);
        }

        /// <summary>
        /// Create jobs for an existing product on the build server.
        /// </summary>
        /// <param name="model">The product id model</param>
        [HttpPost("CreateJobsForProduct")]
        [ProducesResponseType(204)]
        [ProductAction(AuthorizationArgumentsType.ProductIdInModel, "ProductId")]
        public void CreateJobsForProduct([Required] ActionByProductIdModel model)
        {
            var product = productService.GetProductById(model.ProductId);
            if (product == null)
            {
                throw new NotFoundException("product", model.ProductId);
            }
            var status = productService.GetServerStatus(model.ProductId);
            if (status != "configuring")
            {
                throw new InvalidServerStatusException(status);
            }
            productService.CreateJobsForProduct(product);
        }

        /// <summary>
        /// Get all active servers.
        /// </summary>
        /// <returns>The list of servers.</returns>
        [HttpGet("Servers")]
        public IEnumerable<ServerDto> Servers() => productService.GetServers();

        /// <summary>
        /// Update the "can keep node on failure" flag for a product.
        /// </summary>
        /// <param name="model">The node data model.</param>
        [HttpPost("UpdateCanKeepNodeOnFailure")]
        [ValidateModelFilter]
        [ProducesResponseType(204)]
        public void UpdateCanKeepNodeOnFailure([Required] CanKeepNodeModel model)
        {
            if (!productService.ProductExistsById(model.ProductID))
            {
                throw new NotFoundException("product", model.ProductID);
            }
            productService.UpdateCanKeepNodeOnFailure(model);
        }

        /// <summary>
        /// Update the Active flag for a product.
        /// </summary>
        /// <param name="model">The product active flag data model.</param>
        [HttpPost("UpdateActiveFlag")]
        [ValidateModelFilter]
        [ProducesResponseType(204)]
        public async Task UpdateActiveFlag([Required] ActiveFlagModel model)
        {
            var servers = productService.GetServers(s => s.Product.ProductId == model.ProductID);
            foreach (var server in servers)
            {
                await provisioningService.DestroyServer(server.ServerId, claimHandler.GetLoggedInUsername());
            }
            productService.UpdateActiveFlag(model);
        }

        /// <summary>
        /// Disables a product.
        /// </summary>
        /// <param name="model">The product id.</param>
        [HttpPost("Disable")]
        [ValidateModelFilter]
        [ProducesResponseType(204)]
        [ProductAction(AuthorizationArgumentsType.ProductIdInModel, "ProductId")]
        public async Task Disable([Required] ActionByProductIdModel model)
        {
            if (!productService.ProductExistsById(model.ProductId))
            {
                throw new NotFoundException("product", model.ProductId);
            }
            await UpdateActiveFlag(new ActiveFlagModel { ProductID = model.ProductId, Active = 0 });
        }

        /// <summary>
        /// Add or remove a product in the list of favorites for the current user.
        /// </summary>
        /// <param name="model">The favorite model</param>
        [AllowEveryone]
        [ValidateModelFilter]
        [HttpPost("Favorite")]
        [ProducesResponseType(204)]
        [SwaggerResponse(404, "Product not found", typeof(ErrorResponse))]
        public void Favorite([Required] FavoriteModel model)
        {
            if (!productService.ProductExistsByShortName(model.ProductName))
            {
                throw new NotFoundException("product", model.ProductName);
            }
            productService.Favorite(model.ProductName, model.IsFavorite);
        }
    }
}
