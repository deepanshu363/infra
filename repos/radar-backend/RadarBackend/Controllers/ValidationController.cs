using System.ComponentModel.DataAnnotations;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using RadarBackend.Models.Local.Taxonomy;
using RadarBackend.Services;

namespace RadarBackend.Controllers
{
    /// <summary>
    /// Validation controller.
    /// </summary>
    [Authorize]
    [Route("api/[controller]")]
    [Produces("application/json")]
    public class ValidationController(IProductService productService, IComponentService componentService) : BaseController
    {
        /// <summary>
        /// Check if a product exists.
        /// </summary>
        /// <param name="productName">The product name.</param>
        /// <returns>
        /// True if the given product exists, false otherwise.
        /// </returns>
        [HttpGet("ProductNameValidation")]
        public Models.Local.Taxonomy.ValidationResult ProductNameValidation([Required] string productName) =>
            new Models.Local.Taxonomy.ValidationResult { IsValid = productService.ProductExistsByShortName(productName) };

        /// <summary>
        /// Check if a component exists.
        /// </summary>
        /// <param name="productName">The product name.</param>
        /// <param name="componentName">The component name.</param>
        /// <returns>
        /// True if the given component exists, false otherwise.
        /// </returns>
        [HttpGet("ComponentNameValidation")]
        public Models.Local.Taxonomy.ValidationResult ComponentNameValidation(
            [Required] string productName,
            [Required] string componentName
        )
        {
            var validation = new Models.Local.Taxonomy.ValidationResult { IsValid = true };
            var productId = productService.GetProductId(productName);
            if (productId == -1)
            {
                validation.IsValid = false;
            }
            var component = componentService.getComponentByProductIdAndName(productId, componentName);
            if (component == null)
            {
                validation.IsValid = false;
            }
            return validation;
        }

        /// <summary>
        /// Check if a version exists.
        /// </summary>
        /// <param name="productName">The product name.</param>
        /// <param name="componentName">The component name.</param>
        /// <param name="componentVersion">The component verison.</param>
        /// <returns>
        /// True if the given version exists, false otherwise.
        /// </returns>
        [HttpGet("ComponentVersionValidation")]
        public Models.Local.Taxonomy.ValidationResult ComponentVersionValidation(
            [Required] string productName,
            [Required] string componentName,
            [Required] string componentVersion
        )
        {
            var validation = new Models.Local.Taxonomy.ValidationResult { IsValid = true };
            var productId = productService.GetProductId(productName);
            if (productId == -1)
            {
                validation.IsValid = false;
            }
            var component = componentService.getComponentByProductIdAndNameAndVersion(productId, componentName, componentVersion);
            if (component == null)
            {
                validation.IsValid = false;
            }
            return validation;
        }
    }
}
