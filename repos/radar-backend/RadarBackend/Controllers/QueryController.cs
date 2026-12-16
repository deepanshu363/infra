using System.ComponentModel.DataAnnotations;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using RadarBackend.Models.Local.Taxonomy;
using RadarBackend.Models.Output.Taxonomy;
using RadarBackend.Services;

namespace RadarBackend.Controllers
{
    /// <summary>
    /// Query controller.
    /// </summary>
    [Authorize]
    [Route("api/[controller]")]
    [Produces("application/json")]
    public class QueryController(IProductService _productService, IComponentService _componentService) : BaseController
    {
        /// <summary>
        /// Get the list of all products and associated components.
        /// </summary>
        /// <returns>The list of all products.</returns>
        [HttpGet("Products")]
        public IEnumerable<ProductDto> Products()
        {
            return _productService.GetProducts(p => p.Product.Active == 1);
        }

        /// <summary>
        /// Get the list of all components.
        /// </summary>
        /// <returns>The list of all components</returns>
        [HttpGet("Components")]
        public IEnumerable<ComponentDto> Components()
        {
            var components = _componentService.GetAllActiveComponents();
            return components.Select(c => ComponentDto.Create(c));
        }

        /// <summary>
        /// Get the id of the a product.
        /// </summary>
        /// <param name="productName">The name of the product.</param>
        /// <returns>The id of the product.</returns>
        [HttpGet("ProductID")]
        public IntQueryResult ProductID([Required] string productName) =>
            new IntQueryResult { Result = _productService.GetProductId(productName) };

        /// <summary>
        /// Get the id of a component.
        /// </summary>
        /// <param name="productName">The name of the product.</param>
        /// <param name="componentName">The name of the component.</param>
        /// <param name="componentVersion">The version of the component.</param>
        /// <returns>The id of the component.</returns>
        [HttpGet("ComponentID")]
        public IntQueryResult ComponentID([Required] string componentName, [Required] string componentVersion, string? productName = null)
        {
            var result = new IntQueryResult();
            // Get the component
            var component = _componentService.getComponentByNameAndVersion(componentName, componentVersion);
            if (component == null || component.Active != 1)
            {
                result.Result = -1;
                return result;
            }
            result.Result = component.ComponentId;
            return result;
        }

        /// <summary>
        /// Get the short name of a component.
        /// </summary>
        /// <param name="componentId">The component id.</param>
        /// <returns>The short name of the component.</returns>
        [HttpGet("ComponentShortName")]
        public StringQueryResult ComponentShortName([Required] int componentId)
        {
            var result = new StringQueryResult { Result = "Not Found" };
            var config = _componentService.GetConfigByComponentId(componentId);
            if (config != null)
            {
                result.Result = config.ShortName;
            }
            return result;
        }

        /// <summary>
        /// Get the long name of a component.
        /// </summary>
        /// <param name="componentId">The component id.</param>
        /// <returns>The long name of the component.</returns>
        [HttpGet("ComponentLongName")]
        public StringQueryResult ComponentLongName([Required] int componentId)
        {
            var result = new StringQueryResult { Result = "Not Found" };
            var config = _componentService.GetConfigByComponentId(componentId);
            if (config != null)
            {
                result.Result = config.LongName;
            }
            return result;
        }

        /// <summary>
        /// Get the version of a component.
        /// </summary>
        /// <param name="componentId">The component id.</param>
        /// <returns>The component version.</returns>
        [HttpGet("ComponentVersionAsString")]
        public StringQueryResult ComponentVersionAsString([Required] int componentId)
        {
            var result = new StringQueryResult { Result = "Not Found" };
            var component = _componentService.getComponentById(componentId);
            if (component != null)
            {
                result.Result = component.ComponentVersion;
            }
            return result;
        }

        /// <summary>
        /// Get the long name of a product.
        /// </summary>
        /// <param name="productId">The product id.</param>
        /// <returns>The long name of the product.</returns>
        [HttpGet("ProductLongName")]
        public StringQueryResult ProductLongName([Required] int productId)
        {
            var result = new StringQueryResult { Result = "Not Found" };
            var product = _productService.GetProductById(productId);
            if (product != null)
            {
                result.Result = product.ProductLongName;
            }
            return result;
        }

        /// <summary>
        /// Get the short name of a product.
        /// </summary>
        /// <param name="productId">The product id.</param>
        /// <returns>The short name of the product.</returns>
        [HttpGet("ProductShortName")]
        public StringQueryResult ProductShortName([Required] int productId)
        {
            var result = new StringQueryResult { Result = "Not Found" };
            var product = _productService.GetProductById(productId);
            if (product != null)
            {
                result.Result = product.ProductShortName;
            }
            return result;
        }

        /// <summary>
        /// Get the list of versions for a component.
        /// </summary>
        /// <param name="componentName">The component name.</param>
        /// <returns>The list of versions.</returns>
        [HttpGet("ComponentVersions")]
        public IEnumerable<string> ComponentVersions([Required] string componentName)
        {
            var components = _componentService.GetComponentsByName(componentName);
            var versions = components.Select(c => c.Component.ComponentVersion).ToList();
            return versions;
        }
    }
}
