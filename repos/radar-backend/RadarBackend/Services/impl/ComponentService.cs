using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Taxonomy;
using RadarBackend.Models.Output.Navigation;
using RadarBackend.Repositories;

namespace RadarBackend.Services.impl
{
    public class ComponentService(IProductRepository _productRepository, IComponentRepository _componentRepository) : IComponentService
    {
        /// <summary>
        /// Get the Component ID of the component with the given name/version
        /// </summary>
        /// <param name="componentName">The component name</param>
        /// <param name="componentVersion">The component version</param>
        /// <returns>The Component ID of the component with the given name/version, -1 if not found/error</returns>
        public int GetComponentID(string componentName, string componentVersion)
        {
            var component = _componentRepository.getComponentByNameAndVersion(componentName, componentVersion);
            if (component == null)
            {
                return -1;
            }
            return component.ComponentId;
        }

        /// <summary>
        /// Get the Component ID of the component with the given name/version
        /// </summary>
        /// <param name="productName">The product name</param>
        /// <param name="componentName">The component name</param>
        /// <param name="componentVersion">The component version</param>
        /// <returns>The Component ID of the component with the given name/version, -1 if not found/error</returns>
        public int GetComponentID(string productName, string componentName, string componentVersion)
        {
            var productId = _productRepository.GetProductId(productName);
            if (productId == -1)
            {
                return -1;
            }
            var component = _componentRepository.getComponentByProductIdAndNameAndVersion(productId, componentName, componentVersion);
            if (component == null)
            {
                return -1;
            }
            return component.ComponentId;
        }

        /// <summary>
        /// Get a Component by product id and name
        /// </summary>
        /// <param name="productId">The id of the product</param>
        /// <param name="shortName">The Component short name</param>
        /// <returns>A Component</returns>
        public Component getComponentByProductIdAndName(int productId, string shortName)
        {
            return _componentRepository.getComponentByProductIdAndName(productId, shortName);
        }

        /// <summary>
        /// Get a Component by product id, short name and version
        /// </summary>
        /// <param name="productId">The id of the product</param>
        /// <param name="shortName">The Component short name</param>
        /// <param name="version">The Component version</param>
        /// <returns>A Component</returns>
        public Component getComponentByProductIdAndNameAndVersion(int productId, string shortName, string version)
        {
            return _componentRepository.getComponentByProductIdAndNameAndVersion(productId, shortName, version);
        }

        /// <summary>
        /// Create a new component
        /// </summary>
        /// <param name="component">The new component</param>
        /// <returns>A Component</returns>
        public FlatComponent CreateNewComponent(Component component)
        {
            return _componentRepository.CreateNewComponent(component);
        }

        /// <summary>
        /// Get Components by Product id
        /// </summary>
        /// <param name="productId">The product Id</param>
        /// <returns>A list of Components</returns>
        public IEnumerable<FlatComponent> GetComponentsByProductId(int productId)
        {
            return _componentRepository.GetComponentsByProductId(productId);
        }

        /// <summary>
        /// Get all active Components
        /// </summary>
        /// <returns>A list of Components</returns>
        public IEnumerable<FlatComponent> GetAllActiveComponents()
        {
            return _componentRepository.GetAllActiveComponents();
        }

        /// <summary>
        /// Get Components by id
        /// </summary>
        /// <param name="id">The component Id</param>
        /// <returns>A Component</returns>
        public Component getComponentById(int id)
        {
            return _componentRepository.getComponentById(id);
        }

        /// <summary>
        /// Get Components by short name
        /// </summary>
        /// <param name="shortName">The Component short name</param>
        /// <returns>A list of Components</returns>
        public IEnumerable<FlatComponent> GetComponentsByName(string shortName)
        {
            return _componentRepository.GetComponentsByName(shortName);
        }

        /// <summary>
        /// Get a Component by short name and version
        /// </summary>
        /// <param name="shortName">The Component short name</param>
        /// <param name="version">The Component version</param>
        /// <returns>A Component</returns>
        public Component getComponentByNameAndVersion(string shortName, string version)
        {
            return _componentRepository.getComponentByNameAndVersion(shortName, version);
        }

        /// <summary>
        /// Update component
        /// </summary>
        /// <param name="component">The updated component</param>
        /// <returns>A Component</returns>
        public Component UpdateComponent(Component component)
        {
            return _componentRepository.UpdateComponent(component);
        }

        /// <summary>
        /// Create a new component config
        /// </summary>
        /// <param name="componentConfig">The new component config</param>
        /// <returns>A Component Config</returns>
        public ComponentConfig CreateNewComponentConfig(ComponentConfig componentConfig)
        {
            return _componentRepository.CreateNewComponentConfig(componentConfig);
        }

        /// <summary>
        /// Update component config
        /// </summary>
        /// <param name="componentConfig">The updated component config</param>
        /// <returns>A Component Config</returns>
        public ComponentConfig UpdateComponentConfig(ComponentConfig componentConfig)
        {
            var config = _componentRepository.UpdateComponentConfig(componentConfig);
            //update components
            _componentRepository.UpdateComponentsByConfig(config);
            return config;
        }

        /// <summary>
        /// Get Component config by id
        /// </summary>
        /// <param name="id">The component config Id</param>
        /// <returns>A Component config</returns>
        public ComponentConfig getComponentConfigById(int id)
        {
            return _componentRepository.getComponentConfigById(id);
        }

        /// <summary>
        /// Get a Component config by product id and name
        /// </summary>
        /// <param name="productId">The id of the product</param>
        /// <param name="shortName">The Component short name</param>
        /// <returns>A Component config</returns>
        public ComponentConfig getComponentConfigByProductIdAndName(int productId, string shortName)
        {
            return _componentRepository.getComponentConfigByProductIdAndName(productId, shortName);
        }

        /// <summary>
        /// Get Components by config id
        /// </summary>
        /// <param name="configId">The component config Id</param>
        /// <returns>A list of Components</returns>
        public IEnumerable<FlatComponent> GetComponentsByConfigId(int configId)
        {
            return _componentRepository.GetComponentsByConfigId(configId);
        }

        /// <summary>
        /// Get Component configs by Product id
        /// </summary>
        /// <param name="productId">The product Id</param>
        /// <returns>A list of Component configs</returns>
        public IEnumerable<ComponentConfig> getComponentConfigsByProductId(int productId)
        {
            return _componentRepository.getComponentConfigsByProductId(productId);
        }

        /// <summary>
        /// Get a Component by product id and long name
        /// </summary>
        /// <param name="productId">The id of the product</param>
        /// <param name="longName">The Component long name</param>
        /// <returns>A Component</returns>
        public ComponentConfig getComponentConfigByProductIdAndLongName(int productId, string longName)
        {
            return _componentRepository.getComponentConfigByProductIdAndLongName(productId, longName);
        }

        /// <summary>
        /// Get a Component config by product name and short name
        /// </summary>
        /// <param name="productName">The name of the product</param>
        /// <param name="shortName">The Component short name</param>
        /// <returns>A Component config</returns>
        public ComponentConfig? GetComponentConfig(string productName, string shortName)
        {
            return _componentRepository.GetComponentConfig(productName, shortName);
        }

        /// <summary>
        /// Get a Component by product name, short name and version
        /// </summary>
        /// <param name="productName">The name of the product</param>
        /// <param name="shortName">The Component short name</param>
        /// <param name="version">The Component version</param>
        /// <returns>A Component</returns>
        public Component? GetComponent(string productName, string shortName, string version)
        {
            return _componentRepository.GetComponent(productName, shortName, version);
        }

        /// <summary>
        /// Get a list of products, component configs and components,
        /// including empty products and empty component configs,
        /// grouped for display in the navigation menu of radar client
        /// </summary>
        /// <returns>The navigation tree for the client</returns>
        public IEnumerable<ProductNodeDto> GetComponentsForNavigation()
        {
            return _componentRepository
                .GetComponentsForNavigation()
                .GroupBy(
                    product => ProductNodeDto.Create(product.Product, product.Favorite),
                    (p, group1) =>
                    {
                        p.children = group1
                            .Where(c => c.Component != null)
                            .GroupBy(
                                component => ComponentNodeDto.Create(component.Component),
                                (c, group2) =>
                                {
                                    c.children = group2
                                        .Where(v => v.Version != null)
                                        .Select(v => VersionNodeDto.Create(v.Version))
                                        .OrderBy(i => i.longName);
                                    return c;
                                }
                            )
                            .OrderBy(i => i.longName);
                        return p;
                    }
                )
                .OrderBy(i => i.longName);
        }

        /// <summary>
        /// Get config by component id
        /// </summary>
        /// <param name="id">The component id</param>
        /// <returns>A component config</returns>
        public ComponentConfig? GetConfigByComponentId(int id)
        {
            return _componentRepository.GetConfigByComponentId(id);
        }
    }
}
