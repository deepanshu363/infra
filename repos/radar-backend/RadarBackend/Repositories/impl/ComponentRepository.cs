using Microsoft.EntityFrameworkCore;
using RadarBackend.Data;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Navigation;
using RadarBackend.Models.Local.Taxonomy;
using RadarBackend.Security;

namespace RadarBackend.Repositories.impl
{
    public class ComponentRepository(BaseContext context, TimeProvider timeProvider, IClaimHandler claimHandler) : IComponentRepository
    {
        /// <summary>
        /// Get a Component by product id and short name
        /// </summary>
        /// <param name="productId">The id of the product</param>
        /// <param name="shortName">The Component short name</param>
        /// <returns>A Component</returns>
        public Component getComponentByProductIdAndName(int productId, string shortName)
        {
            return context
                .Components.AsNoTracking()
                .Include(c => c.ComponentConfig)
                .FirstOrDefault(c => c.ProductId == productId && c.ComponentConfig.ShortName.ToLower() == shortName.ToLower());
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
            return context
                .Components.AsNoTracking()
                .Include(c => c.ComponentConfig)
                .SingleOrDefault(c =>
                    c.ProductId == productId
                    && c.ComponentConfig.ShortName.ToLower() == shortName.ToLower()
                    && c.ComponentVersion.ToLower() == version.ToLower()
                );
        }

        /// <summary>
        /// Create a new component
        /// </summary>
        /// <param name="component">The new component</param>
        /// <returns>A Component</returns>
        public FlatComponent CreateNewComponent(Component component)
        {
            context.Components.Add(component);
            context.SaveChanges();
            //Return with updated id
            return new FlatComponent
            {
                Component = component,
                Config = context
                    .ComponentConfigs.Include(cc => cc.Components)
                    .Single(cc => cc.Components.Any(c => c.ComponentId == component.ComponentId)),
            };
        }

        /// <summary>
        /// Get Components by Product id
        /// </summary>
        /// <param name="productId">The product Id</param>
        /// <returns>A list of Components</returns>
        public IEnumerable<FlatComponent> GetComponentsByProductId(int productId)
        {
            return context
                .Components.AsNoTracking()
                .Include(c => c.ComponentConfig)
                .Where(c => c.ProductId == productId)
                .OrderBy(c => c.ComponentConfig.ShortName)
                .ThenBy(c => c.ComponentVersion)
                .Select(c => new FlatComponent { Component = c, Config = c.ComponentConfig });
        }

        /// <summary>
        /// Get all active Components
        /// </summary>
        /// <returns>A list of Components</returns>
        public IEnumerable<FlatComponent> GetAllActiveComponents()
        {
            return context
                .Components.AsNoTracking()
                .Include(c => c.ComponentConfig)
                .Where(c => c.Active == 1)
                .Select(c => new FlatComponent { Component = c, Config = c.ComponentConfig });
        }

        /// <summary>
        /// Get Components by id
        /// </summary>
        /// <param name="id">The component Id</param>
        /// <returns>A Component</returns>
        public Component getComponentById(int id)
        {
            // needs tracking as the object might be updated
            return context.Components.SingleOrDefault(c => c.ComponentId == id);
        }

        /// <summary>
        /// Get Components by short name
        /// </summary>
        /// <param name="shortName">The Component short name</param>
        /// <returns>A list of Components</returns>
        public IEnumerable<FlatComponent> GetComponentsByName(string shortName)
        {
            return context
                .Components.AsNoTracking()
                .Include(c => c.ComponentConfig)
                .Where(c => c.ComponentConfig.ShortName.ToLower() == shortName.ToLower())
                .Select(c => new FlatComponent { Component = c, Config = c.ComponentConfig });
        }

        /// <summary>
        /// Get a Component by short name and version
        /// </summary>
        /// <param name="shortName">The Component short name</param>
        /// <param name="version">The Component version</param>
        /// <returns>A Component</returns>
        public Component getComponentByNameAndVersion(string shortName, string version)
        {
            shortName = shortName?.ToLower();
            version = version?.ToLower();
            return context
                .Components.AsNoTracking()
                .Include(c => c.ComponentConfig)
                .SingleOrDefault(c => c.ComponentConfig.ShortName == shortName && c.ComponentVersion == version);
        }

        /// <summary>
        /// Update component
        /// </summary>
        /// <param name="component">The updated component</param>
        /// <returns>A Component</returns>
        public Component UpdateComponent(Component component)
        {
            var componentToUpdate = context.Components.Single(c => c.ComponentId == component.ComponentId);
            componentToUpdate.ComponentVersion = component.ComponentVersion;
            componentToUpdate.ProductId = component.ProductId;
            componentToUpdate.Active = component.Active;
            componentToUpdate.UpdatedBy = component.UpdatedBy;
            componentToUpdate.UpdatedOn = timeProvider.GetUtcNow().UtcDateTime;
            componentToUpdate.NextBuildNumber = component.NextBuildNumber;
            context.SaveChanges();
            return componentToUpdate;
        }

        /// <summary>
        /// Get a Component by config id and version
        /// </summary>
        /// <param name="configId">The id of component config</param>
        /// <param name="version">The component version</param>
        /// <returns>A Component</returns>
        public Component getComponentByConfigIdAndVersion(int configId, string version)
        {
            // needs tracking as the object might be updated
            return context.Components.SingleOrDefault(c =>
                c.ComponentConfigId == configId && c.ComponentVersion.ToLower() == version.ToLower()
            );
        }

        /// <summary>
        /// Create a new component config
        /// </summary>
        /// <param name="componentConfig">The new component config</param>
        /// <returns>A Component config</returns>
        public ComponentConfig CreateNewComponentConfig(ComponentConfig componentConfig)
        {
            context.ComponentConfigs.Add(componentConfig);
            context.SaveChanges();
            //Return with updated id
            return componentConfig;
        }

        /// <summary>
        /// Update component Config
        /// </summary>
        /// <param name="componentConfig">The updated component config</param>
        /// <returns>A Component config</returns>
        public ComponentConfig UpdateComponentConfig(ComponentConfig componentConfig)
        {
            var componentConfigToUpdate = context.ComponentConfigs.Single(c => c.Id == componentConfig.Id);
            var whitelistExclusionsToRemove = context.ComponentConfigWhitelistingExclusions.Where(x =>
                x.ComponentConfigId == componentConfig.Id
            );
            context.ComponentConfigWhitelistingExclusions.RemoveRange(whitelistExclusionsToRemove);
            componentConfigToUpdate.ShortName = componentConfig.ShortName;
            componentConfigToUpdate.LongName = componentConfig.LongName;
            componentConfigToUpdate.ProductId = componentConfig.ProductId;
            componentConfigToUpdate.UpdatedBy = componentConfig.UpdatedBy;
            componentConfigToUpdate.UpdatedOn = timeProvider.GetUtcNow().UtcDateTime;
            componentConfigToUpdate.WhitelistingPromotionState = componentConfig.WhitelistingPromotionState;
            componentConfigToUpdate.Active = componentConfig.Active;
            componentConfigToUpdate.WhitelistingExclusions = componentConfig.WhitelistingExclusions;

            context.SaveChanges();
            return componentConfigToUpdate;
        }

        /// <summary>
        /// Update components to match the updated Config
        /// </summary>
        /// <param name="componentConfig">The updated component config</param>
        /// <returns>true if success, else false</returns>
        public void UpdateComponentsByConfig(ComponentConfig componentConfig)
        {
            var componentsToUpdate = context.Components.Where(c => c.ComponentConfigId == componentConfig.Id).ToList();
            componentsToUpdate.ForEach(c =>
            {
                c.ProductId = componentConfig.ProductId;
                c.UpdatedBy = componentConfig.UpdatedBy;
                c.UpdatedOn = timeProvider.GetUtcNow().UtcDateTime;
            });
            context.SaveChanges();
        }

        /// <summary>
        /// Get Component config by id
        /// </summary>
        /// <param name="id">The component config Id</param>
        /// <returns>A Component config</returns>
        public ComponentConfig getComponentConfigById(int id)
        {
            return context.ComponentConfigs.Include(c => c.WhitelistingExclusions).AsNoTracking().SingleOrDefault(c => c.Id == id);
        }

        /// <summary>
        /// Get a Component Config by product id and short name
        /// </summary>
        /// <param name="productId">The id of the product</param>
        /// <param name="shortName">The Component short name</param>
        /// <returns>A Component config</returns>
        public ComponentConfig getComponentConfigByProductIdAndName(int productId, string shortName)
        {
            return context
                .ComponentConfigs.AsNoTracking()
                .SingleOrDefault(c => c.ProductId == productId && c.ShortName.ToLower() == shortName.ToLower());
        }

        /// <summary>
        /// Get Components by config id
        /// </summary>
        /// <param name="configId">The component config Id</param>
        /// <returns>A list of Components</returns>
        public IEnumerable<FlatComponent> GetComponentsByConfigId(int configId)
        {
            return context
                .Components.AsNoTracking()
                .Include(c => c.ComponentConfig)
                .Where(c => c.ComponentConfigId == configId)
                .Select(c => new FlatComponent { Component = c, Config = c.ComponentConfig });
        }

        /// <summary>
        /// Get active Component configs by Product id
        /// </summary>
        /// <param name="productId">The product Id</param>
        /// <returns>A list of Component configs</returns>
        public IEnumerable<ComponentConfig> getComponentConfigsByProductId(int productId)
        {
            return context
                .ComponentConfigs.AsNoTracking()
                .Where(c => c.ProductId == productId && c.Active)
                .OrderBy(c => c.ShortName)
                .ToList();
        }

        /// <summary>
        /// Get a Component by product id and long name
        /// </summary>
        /// <param name="productId">The id of the product</param>
        /// <param name="longName">The Component long name</param>
        /// <returns>A Component</returns>
        public ComponentConfig getComponentConfigByProductIdAndLongName(int productId, string longName)
        {
            return context
                .ComponentConfigs.AsNoTracking()
                .SingleOrDefault(c => c.ProductId == productId && c.LongName.ToLower() == longName.ToLower());
        }

        /// <summary>
        /// Get a Component config by product name and short name
        /// </summary>
        /// <param name="productName">The name of the product</param>
        /// <param name="shortName">The Component short name</param>
        /// <returns>A Component config</returns>
        public ComponentConfig? GetComponentConfig(string productName, string shortName)
        {
            return context.ComponentConfigs.SingleOrDefault(c =>
                c.Active
                && c.Product.Active == 1
                && c.Product.ProductShortName == productName
                && c.ShortName.ToLower() == shortName.ToLower()
            );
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
            return context
                .Components.AsNoTracking()
                .Include(c => c.ComponentConfig)
                .SingleOrDefault(c =>
                    c.Active == 1
                    && c.ComponentConfig.Active
                    && c.Product.Active == 1
                    && c.Product.ProductShortName == productName
                    && c.ComponentConfig.ShortName.ToLower() == shortName.ToLower()
                    && c.ComponentVersion == version
                );
        }

        /// <summary>
        /// Get a Component ID by product name, short name and version
        /// </summary>
        /// <param name="productName">The name of the product</param>
        /// <param name="shortName">The Component short name</param>
        /// <param name="version">The Component version</param>
        /// <returns>A Component ID</returns>
        public int GetComponentId(string productName, string shortName, string version)
        {
            var component = GetComponent(productName, shortName, version);
            if (component == null)
            {
                return -1;
            }
            return component.ComponentId;
        }

        /// <summary>
        /// Get a collection of products, component configs and components,
        /// including empty products and empty component configs,
        /// to be grouped for display in the navigation menu of radar client.
        /// </summary>
        /// <returns>A collection of flat products, component configs and components</returns>
        public IEnumerable<FlatNavigationNode> GetComponentsForNavigation()
        {
            var UserId = claimHandler.GetLoggedInUserId();
            return (
                from Product in context.Products.AsNoTracking()
                join Favorite in context.Favorites.AsNoTracking()
                    on new { Product.ProductId, UserId } equals new { Favorite.ProductId, Favorite.UserId }
                    into Join0
                from Favorite in Join0.DefaultIfEmpty()
                join ComponentConfigs in context.ComponentConfigs.AsNoTracking()
                    on Product.ProductId equals ComponentConfigs.ProductId
                    into Join1
                from ComponentConfig in Join1.DefaultIfEmpty()
                join Components in context.Components.AsNoTracking() on ComponentConfig.Id equals Components.ComponentConfigId into Join2
                from Component in Join2.DefaultIfEmpty()

                where
                    Product.Active == 1
                    && (Component == null || Component.Active == 1)
                    && (ComponentConfig == null || ComponentConfig.Active == true)
                select new FlatNavigationNode
                {
                    Product = Product,
                    Component = ComponentConfig,
                    Version = Component,
                    Favorite = Favorite != null,
                }
            ).ToList();
        }

        /// <summary>
        /// Get config by component id
        /// </summary>
        /// <param name="id">The component id</param>
        /// <returns>A component config</returns>
        public ComponentConfig? GetConfigByComponentId(int id)
        {
            return context
                .ComponentConfigs.AsNoTracking()
                .Include(cc => cc.Components)
                .SingleOrDefault(cc => cc.Components.Any(c => c.ComponentId == id));
        }
    }
}
