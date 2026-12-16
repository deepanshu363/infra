using System.ComponentModel.DataAnnotations;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using RadarBackend.Attributes;
using RadarBackend.Exceptions.impl;
using RadarBackend.Filters;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local;
using RadarBackend.Models.Local.Docker;
using RadarBackend.Models.Local.Security;
using RadarBackend.Models.Output;
using RadarBackend.Models.Output.Docker;
using RadarBackend.Security;
using RadarBackend.Services;
using Swashbuckle.AspNetCore.Annotations;

namespace RadarBackend.Controllers
{
    /// <summary>
    /// Docker image controller.
    /// </summary>
    [Authorize]
    [Route("api/[controller]")]
    [Produces("application/json")]
    public class DockerImageController(
        IClaimHandler claimHandler,
        IDockerImageService dockerImageService,
        IProductService productService,
        INotificationService notificationService,
        TimeProvider timeProvider
    ) : BaseController
    {
        /// <summary>
        /// Get the list of Docker images.
        /// </summary>
        /// <param name="productName">The product short name. Returns all images if not specified.</param>
        /// <returns>List of Docker images.</returns>
        [HttpGet("Images")]
        [ProducesResponseType(typeof(IEnumerable<DockerImageDto>), 200)]
        [SwaggerResponse(404, "Product not found.", typeof(ErrorResponse))]
        public IEnumerable<DockerImageDto> Images(string? productName = null)
        {
            if (productName == null)
            {
                return dockerImageService.GetImages(d => true);
            }
            if (!productService.ProductExistsByShortName(productName))
            {
                throw new NotFoundException("product", productName);
            }
            return dockerImageService.GetImages(d => productName == d.Product.ProductShortName || d.DockerImage.ProductId == null);
        }

        /// <summary>
        /// Get all Docker nodes.
        /// </summary>
        /// <returns>List of Docker nodes.</returns>
        [HttpGet("Nodes")]
        public IEnumerable<DockerNodeDto> Nodes() => dockerImageService.GetNodes();

        /// <summary>
        /// Create a new Docker image.
        /// </summary>
        /// <param name="model">The docker image to create.</param>
        /// <returns> The created docker image.</returns>
        [HttpPost("Create")]
        [ValidateModelFilter]
        [DuplicateFilter("image or label")]
        [ProductAction(AuthorizationArgumentsType.ProductNameInModel, "ProductName")]
        [ProducesResponseType(typeof(DockerImageDto), 200)]
        [SwaggerResponse(400, "Model validation failed.", typeof(ErrorResponse))]
        [SwaggerResponse(409, "Image or label exists.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Product or node not found.", typeof(ErrorResponse))]
        public DockerImageDto Create([Required] CreateDockerImageModel model)
        {
            // Get the docker node and product to validate the model.
            var node = dockerImageService.GetNodeByKey(model.NodeKey);
            var productId = !string.IsNullOrEmpty(model.ProductName) ? productService.GetProductId(model.ProductName) : -1;

            // Check if the information given can be processed
            dockerImageService.ValidateModel(model, node, productId);

            var currentUserId = claimHandler.GetLoggedInUserId();
            var newDockerImage = new DockerImage
            {
                ProductId = productId,
                Image = dockerImageService.NormalizeDockerImagePath(model.Image),
                DockerLabels = dockerImageService.ParseLabels(model, 0),
                Node = node.Id,
                Is64Bit = model.Is64Bit,
                CreatedBy = currentUserId,
                CreatedOn = timeProvider.GetUtcNow().UtcDateTime,
                UpdatedBy = currentUserId,
                UpdatedOn = timeProvider.GetUtcNow().UtcDateTime,
            };
            return dockerImageService.CreateImage(newDockerImage);
        }

        /// <summary>
        /// Update an existing Docker image.
        /// </summary>
        /// <param name="model">The Docker image to update.</param>
        /// <returns>The updated docker image.</returns>
        [HttpPost("Update")]
        [ValidateModelFilter]
        [DuplicateFilter("image or label")]
        [ProductAction(AuthorizationArgumentsType.DockerImageIdInModel, "Id")]
        [ProducesResponseType(typeof(DockerImageDto), 200)]
        [SwaggerResponse(400, "Model validation failed.", typeof(ErrorResponse))]
        [SwaggerResponse(409, "Image or label exists.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Product or node not found.", typeof(ErrorResponse))]
        public DockerImageDto Update([Required] UpdateDockerImageModel model)
        {
            // Getting a dockernode and product to verify productName and Nodekey
            var node = dockerImageService.GetNodeByKey(model.NodeKey);
            var productId = !string.IsNullOrEmpty(model.ProductName) ? productService.GetProductId(model.ProductName) : -1;

            // Check if the information given can be processed
            dockerImageService.ValidateModel(model, node, productId);
            var existingDockerImage = dockerImageService.GetImage(model.Id);
            if (existingDockerImage == null)
            {
                throw new NotFoundException("docker image", model.Id);
            }
            var existingLabels = dockerImageService.GetLabels(model.Id);
            var currentUserId = claimHandler.GetLoggedInUserId();
            var updatedDockerImage = new DockerImage
            {
                Id = model.Id,
                Image = dockerImageService.NormalizeDockerImagePath(model.Image),
                DockerLabels = dockerImageService.ParseLabels(model, model.Id),
                Node = node.Id,
                ProductId = productId,
                Is64Bit = model.Is64Bit,
                UpdatedBy = currentUserId,
                UpdatedOn = timeProvider.GetUtcNow().UtcDateTime,
            };

            var updatedDto = dockerImageService.UpdateImage(updatedDockerImage);
            if (productId > 0)
            {
                notificationService.Notify(
                    productId,
                    "Docker Config Change",
                    new
                    {
                        model.ProductName,
                        Username = claimHandler.GetLoggedInUsername(),
                        OldImage = existingDockerImage.Image,
                        OldLabels = existingLabels,
                        NewImage = updatedDockerImage.Image,
                        NewLabels = model.Labels,
                    }
                );
            }

            return updatedDto;
        }

        /// <summary>
        /// Delete a Docker image.
        /// </summary>
        /// <param name="model">Docker image to delete.</param>
        [HttpPost("Delete")]
        [ValidateModelFilter]
        [ProductAction(AuthorizationArgumentsType.DockerImageIdInModel, "Id")]
        [ProducesResponseType(204)]
        [SwaggerResponse(404, "Image not found.", typeof(ErrorResponse))]
        public void Delete([Required] DeleteByIdModel model)
        {
            var existingDockerImage = dockerImageService.GetImage(model.Id);
            if (existingDockerImage == null)
            {
                throw new NotFoundException("docker image", model.Id);
            }
            var existingLabels = dockerImageService.GetLabels(model.Id);
            dockerImageService.DeleteImage(model.Id);
            if (existingDockerImage.ProductId != null)
            {
                var product = productService.GetProductById((int)existingDockerImage.ProductId);
                notificationService.Notify(
                    (int)existingDockerImage.ProductId,
                    "Docker Config Deleted",
                    new
                    {
                        ProductName = product.ProductShortName,
                        Username = claimHandler.GetLoggedInUsername(),
                        DockerImage = existingDockerImage.Image,
                        DockerLabels = existingLabels,
                    }
                );
            }
        }
    }
}
