using System.Linq.Expressions;
using Microsoft.EntityFrameworkCore;
using RadarBackend.Data;
using RadarBackend.Exceptions.impl;
using RadarBackend.Helpers;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Servers;
using RadarBackend.Models.Local.Taxonomy;
using RadarBackend.Security;
using RadarBackend.Services;
using RadarBackend.Services.impl;

namespace RadarBackend.Repositories.impl
{
    public class ProductRepository(BaseContext context, TimeProvider timeProvider, IClaimHandler claimHandler) : IProductRepository
    {
        /// <summary>
        /// Check if a product exists by id.
        /// </summary>
        /// <param name="productId">The product id</param>
        /// <returns>True if the product exists, else false</returns>
        public bool ProductExistsById(int productId)
        {
            return context.Products.AsNoTracking().Any(p => p.Active == 1 && p.ProductId == productId);
        }

        /// <summary>
        /// Check if product exists by name.
        /// </summary>
        /// <param name="shortName">The product short name</param>
        /// <returns>True if the product exists, else false</returns>
        public bool ProductExistsByShortName(string shortName)
        {
            return context.Products.AsNoTracking().Any(p => p.Active == 1 && p.ProductShortName == shortName);
        }

        /// <summary>
        /// Create a new product
        /// </summary>
        /// <param name="product">The new product</param>
        /// <returns>The product id</returns>
        public int CreateProduct(Product product)
        {
            context.Products.Add(product);
            context.SaveChanges();
            // Return the new id
            return product.ProductId;
        }

        /// <summary>
        /// Get a list of products
        /// </summary>
        /// <param name="predicate">The filter to apply to the list of products</param>
        /// <returns>A list of products</returns>
        public IEnumerable<FlatProduct> GetProducts(Expression<Func<FlatProduct, bool>> predicate)
        {
            return (
                from Product in context.Products.AsNoTracking()
                join ComponentConfig in context.ComponentConfigs.AsNoTracking().Include(c => c.WhitelistingExclusions).AsSplitQuery()
                    on Product.ProductId equals ComponentConfig.ProductId
                    into Join1
                from ComponentConfig in Join1.DefaultIfEmpty()
                join Component in context.Components.AsNoTracking() on ComponentConfig.Id equals Component.ComponentConfigId into Join2
                from Component in Join2.DefaultIfEmpty()
                join Server in context.Servers.AsNoTracking().Include(s => s.StatusNavigation)
                    on Product.ProductId equals Server.ProductId
                    into Join3
                from Server in Join3.DefaultIfEmpty()
                where Server == null || Server.Active == true
                select new FlatProduct
                {
                    Product = Product,
                    Component = Component,
                    ComponentConfig = ComponentConfig,
                    ServerIp = Server != null ? Server.Ip : null,
                    ServerStatus = Server != null ? Server.StatusNavigation.Status : null,
                }
            )
                // apply predicate before loading the results into memory
                .Where(predicate)
                .ToList();
        }

        /// <summary>
        /// Create all active products
        /// </summary>
        /// <returns>A list of Products</returns>
        public IEnumerable<Product> GetAllActiveProducts()
        {
            return context.Products.AsNoTracking().Where(p => p.Active == 1).ToList();
        }

        /// <summary>
        /// Get product by id
        /// </summary>
        /// <param name="id">The id of the product</param>
        /// <returns>A Product</returns>
        public Product GetProductById(int id)
        {
            return context.Products.AsNoTracking().SingleOrDefault(p => p.Active == 1 && p.ProductId == id);
        }

        /// <summary>
        /// Get product by short name
        /// </summary>
        /// <param name="shortName">The short name of the product</param>
        /// <returns>A Product</returns>
        public Product GetProductByShortName(string shortName)
        {
            return context.Products.AsNoTracking().SingleOrDefault(p => p.ProductShortName == shortName);
        }

        /// <summary>
        /// Get product ID by short name
        /// </summary>
        /// <param name="shortName">The short name of the product</param>
        /// <returns>A Product ID</returns>
        public int GetProductId(string shortName)
        {
            var product = context.Products.AsNoTracking().SingleOrDefault(p => p.Active == 1 && p.ProductShortName == shortName);
            return product?.ProductId ?? -1;
        }

        /// <summary>
        /// Update product
        /// </summary>
        /// <param name="product">The new product</param>
        /// <returns>A Product</returns>
        public void UpdateProduct(Product product)
        {
            var updatedProduct = context.Products.Single(p => p.ProductId == product.ProductId);
            updatedProduct.ProductShortName = product.ProductShortName;
            updatedProduct.ProductLongName = product.ProductLongName;
            updatedProduct.Active = product.Active;
            updatedProduct.UpdatedBy = product.UpdatedBy;
            updatedProduct.UpdatedOn = timeProvider.GetUtcNow().UtcDateTime;
            context.SaveChanges();
        }

        /// <summary>
        /// Set the max VMSize allowed for a product
        /// </summary>
        /// <param name="sizeData">The ID of the product, and its' max allowed size</param>
        /// <returns>void</returns>
        public void UpdateMaxVmSize(MaxVMSizeData sizeData)
        {
            var updatedProduct = context.Products.Single(p => p.Active == 1 && p.ProductId == sizeData.ProductID);
            updatedProduct.MaxVmsize = sizeData.MaxVMSize.ToLower();
            context.SaveChanges();
        }

        /// <summary>
        /// Get a Product by long name
        /// </summary>
        /// <param name="longName">The Product long name</param>
        /// <returns>A Product</returns>
        public Product GetProductByLongName(string longName)
        {
            return context.Products.AsNoTracking().SingleOrDefault(p => p.ProductLongName.ToLower() == longName.ToLower());
        }

        /// <summary>
        /// Set the CanKeepNodeOnFailure flag for a product
        /// </summary>
        /// <param name="data">The ID of the product, and the CanKeepNodeOnFailure flag</param>
        /// <returns>void</returns>
        public void UpdateCanKeepNodeOnFailure(CanKeepNodeModel data)
        {
            var product = context.Products.Single(p => p.Active == 1 && p.ProductId == data.ProductID);
            product.CanKeepNodeOnFailure = data.CanKeepNodeOnFailure;
            context.SaveChanges();
        }

        /// <summary>
        /// Set the Active flag for a product
        /// </summary>
        /// <param name="data">The ID of the product, and the Active flag</param>
        /// <returns>void</returns>
        public void UpdateActiveFlag(ActiveFlagModel data)
        {
            var product = context.Products.SingleOrDefault(p => p.ProductId == data.ProductID);
            if (product == null)
            {
                throw new NotFoundException("product", data.ProductID);
            }
            product.Active = data.Active;
            context.SaveChanges();
        }

        /// <summary>
        /// Get the server status for a product
        /// </summary>
        /// <param name="productId">The product id</param>
        /// <returns>The server status</returns>
        public string GetServerStatus(int productId)
        {
            var server = context
                .Servers.AsNoTracking()
                .Include(s => s.StatusNavigation)
                .SingleOrDefault(s => s.ProductId == productId && s.Active);
            if (server != null)
            {
                return server.StatusNavigation.Status.Trim().ToLower();
            }
            return "none";
        }

        /// <summary>
        /// Get a collection of flat server objects
        /// </summary>
        /// <param name="predicate">The predicate to filter the query by</param>
        /// <returns>The collection of flat server objects</returns>
        public IEnumerable<FlatServer> GetFlatServers(Expression<Func<FlatServer, bool>> predicate)
        {
            return (
                from Server in context.Servers.AsNoTracking()
                join Product in context.Products.AsNoTracking() on Server.ProductId equals Product.ProductId
                join Log in context.ServerLoggings.AsNoTracking() on Server.Id equals Log.Id into Join
                from Log in Join.DefaultIfEmpty()
                join Status in context.ServerStatuses.AsNoTracking() on Server.Status equals Status.Id
                where Product.Active == 1
                select new FlatServer
                {
                    Log = Log,
                    Product = Product,
                    Server = Server,
                    Status = Status,
                }
            )
                .Where(predicate)
                .ToList();
        }

        /// <summary>
        /// Get the product id by server id
        /// </summary>
        /// <param name="id">The server id</param>
        /// <returns>The product id</returns>
        public int GetProductIdByServerId(int id)
        {
            var server = context.Servers.AsNoTracking().SingleOrDefault(s => s.Id == id);
            if (server == null)
            {
                return 0;
            }
            return server.ProductId;
        }

        /// <summary>
        /// Get all the servers for a product.
        /// </summary>
        /// <param name="productId">The product id</param>
        /// <returns>The product servers</returns>
        public IEnumerable<Server> GetServers(int productId)
        {
            return context.Servers.AsNoTracking().Where(s => s.ProductId == productId).ToList();
        }

        /// <summary>
        /// Returns the number of servers associated with a product
        /// </summary>
        /// <param name="productId">The product id</param>
        /// <returns>The number of servers</returns>
        public int GetServerCount(int productId)
        {
            return context.Servers.AsNoTracking().Count(s => s.ProductId == productId);
        }

        /// <summary>
        /// Set the favorite status of a product for the current user
        /// </summary>
        /// <param name="productName">The product name</param>
        /// <param name="isFavorite">Whether the product is favorite</param>
        public void Favorite(string productName, bool isFavorite)
        {
            var userId = claimHandler.GetLoggedInUserId();
            var productId = GetProductId(productName);
            var favorite = context.Favorites.AsNoTracking().SingleOrDefault(f => f.ProductId == productId && f.UserId == userId);
            if (favorite != null && !isFavorite)
            {
                context.Favorites.Remove(favorite);
            }
            if (favorite == null && isFavorite)
            {
                context.Favorites.Add(new Favorite { ProductId = productId, UserId = userId });
            }
            context.SaveChanges();
        }
    }
}
