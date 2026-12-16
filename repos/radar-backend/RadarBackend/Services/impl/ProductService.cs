using System.Linq.Expressions;
using RadarBackend.Configuration;
using RadarBackend.Exceptions.impl;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Jenkins;
using RadarBackend.Models.Local.Servers;
using RadarBackend.Models.Local.Taxonomy;
using RadarBackend.Models.Output.Servers;
using RadarBackend.Models.Output.Taxonomy;
using RadarBackend.Repositories;

namespace RadarBackend.Services.impl
{
    public class ProductService(
        IBuildSystemJobService buildSystemJobService,
        IComponentService componentService,
        IJenkinsService jenkinsService,
        IProductRepository productRepository,
        IIntegrationConfiguration configuration
    ) : IProductService
    {
        /// <summary>
        /// Returns the id of a product by it's short name.
        /// </summary>
        /// <param name="shortName">The product short name</param>
        /// <returns>The product id</returns>
        public int GetProductId(string shortName)
        {
            return productRepository.GetProductId(shortName);
        }

        /// <summary>
        /// Check if a product exists by id.
        /// </summary>
        /// <param name="productId">The product id</param>
        /// <returns>True if the product exists, else false</returns>
        public bool ProductExistsById(int productId)
        {
            return productRepository.ProductExistsById(productId);
        }

        /// <summary>
        /// Check if product exists by name.
        /// </summary>
        /// <param name="shortName">The product short name</param>
        /// <returns>True if the product exists, else false</returns>
        public bool ProductExistsByShortName(string shortName)
        {
            return productRepository.ProductExistsByShortName(shortName);
        }

        /// <summary>
        /// Create a new product
        /// </summary>
        /// <param name="product">The new product</param>
        /// <returns>The product id</returns>
        public int CreateProduct(Product product)
        {
            return productRepository.CreateProduct(product);
        }

        /// <summary>
        /// Get a list of products
        /// </summary>
        /// <param name="predicate">The filter to apply to the list of products</param>
        /// <returns>A list of products</returns>
        public IEnumerable<ProductDto> GetProducts(Expression<Func<FlatProduct, bool>> predicate)
        {
            return productRepository
                .GetProducts(predicate)
                .GroupBy(
                    p => ProductDto.Create(p),
                    (p, group) =>
                    {
                        p.Components = group.Where(c => c.Component != null).GroupBy(p => ComponentDto.Create(p), (c, _) => c);
                        p.ComponentConfigs = group
                            .Where(c => c.ComponentConfig != null)
                            .GroupBy(c => ComponentConfigDto.Create(c.ComponentConfig), (c, _) => c);
                        return p;
                    }
                );
        }

        /// <summary>
        /// Create all active products
        /// </summary>
        /// <returns>A list of Products</returns>
        public IEnumerable<Product> GetAllActiveProducts()
        {
            return productRepository.GetAllActiveProducts();
        }

        /// <summary>
        /// Get product by id
        /// </summary>
        /// <param name="id">The id of the product</param>
        /// <returns>A Product</returns>
        public Product GetProductById(int id)
        {
            return productRepository.GetProductById(id);
        }

        /// <summary>
        /// Get product by short name
        /// </summary>
        /// <param name="shortName">The short name of the product</param>
        /// <returns>A Product</returns>
        public ProductDto GetProductByShortName(string shortName)
        {
            return GetProducts(p => p.Product.ProductShortName == shortName).SingleOrDefault();
        }

        /// <summary>
        /// Update product
        /// </summary>
        /// <param name="product">The updated product</param>
        public void UpdateProduct(Product product)
        {
            productRepository.UpdateProduct(product);
        }

        /// <summary>
        /// Update Product Max VMSize
        /// </summary>
        /// <param name="sizeData">The product Id and MaxVMSize to update</param>
        /// <returns>True if successful, else false</returns>
        public void UpdateMaxVmSize(MaxVMSizeData sizeData)
        {
            productRepository.UpdateMaxVmSize(sizeData);
        }

        /// <summary>
        /// Create a Product and its components and jobs from database to server
        /// </summary>
        /// <param name="product">The product to be created</param>
        public void CreateJobsForProduct(Product product)
        {
            // create the folder if it doesn't exist, fail silently if the folder exists
            jenkinsService.CreateRootFolder(product.ProductShortName);
            // get list Components belonging to product
            var configs = componentService.getComponentConfigsByProductId(product.ProductId);
            foreach (var config in configs)
            {
                CreateJobsForComponent(config);
            }
        }

        /// <summary>
        /// Create a Component and its jobs from database to server
        /// </summary>
        /// <param name="config">The component config to be created</param>
        public void CreateJobsForComponent(ComponentConfig config)
        {
            var product = productRepository.GetProductById(config.ProductId);
            var productName = product.ProductShortName.Replace(' ', '_');
            var componentName = config.ShortName.Replace(' ', '_');
            // create the folder if it doesn't exist, fail silently if the folder exists
            jenkinsService.CreateFolder(product.ProductShortName, productName, componentName);
            // get list of jobs belonging to component
            var jobs = buildSystemJobService.GetFlatJobs(config.Id);
            foreach (var job in jobs)
            {
                var jenkinsPath = GetJenkinsPath(job.Job, productName, componentName);
                jenkinsService.CreatePath(product.ProductShortName, jenkinsPath, job.Instance);
            }
        }

        /// <summary>
        /// Create JenkinsPath out of a BuildSystemJob
        /// </summary>
        /// <param name="job">The job to be created</param>
        /// <param name="productName">Name of product</param>
        /// <param name="componentName">Name of component</param>
        /// <returns>JenkinsPath</returns>
        public JenkinsPath GetJenkinsPath(BuildSystemJob job, string productName, string componentName) =>
            new JenkinsPath
            {
                Id = job.Id,
                JobName = job.Name,
                Type = job.Type,
                ScmProvider = job.ScmProvider,
                ProductName = productName,
                ComponentName = componentName,
                ScmScriptPath = job.ScmScriptPath,
                ScmDiscovery = job.ScmDiscovery,
                ScmIncludes = job.ScmIncludes,
                ScmExcludes = job.ScmExcludes,
                Active = job.Active == 1,
                BuildForkTrust = job.BuildForkTrust,
                BuildOriginPRHead = job.BuildOriginPrhead,
                BuildOriginPRMerge = job.BuildOriginPrmerge,
                BuildForkPRHead = job.BuildForkPrhead,
                BuildForkPRMerge = job.BuildForkPrmerge,
                RepoName = job.RepoName,
                RepoOwner = job.RepoOwner,
                RemoteAuthToken = job.RemoteAuthToken,
                NoScmTriggerBranch = job.NoScmTriggerBranch,
                BranchBuildStrategy = job.BranchBuildStrategy,
            };

        /// <summary>
        /// Get a Product by long name
        /// </summary>
        /// <param name="longName">The Product long name</param>
        /// <returns>A Product</returns>
        public Product GetProductByLongName(string longName)
        {
            return productRepository.GetProductByLongName(longName);
        }

        /// <summary>
        /// Set the CanKeepNodeOnFailure flag for a product
        /// </summary>
        /// <param name="data">The ID of the product, and the CanKeepNodeOnFailure flag</param>
        /// <returns>void</returns>
        public void UpdateCanKeepNodeOnFailure(CanKeepNodeModel data)
        {
            productRepository.UpdateCanKeepNodeOnFailure(data);
        }

        /// <summary>
        /// Set the Active flag for a product
        /// </summary>
        /// <param name="data">The ID of the product, and the Active flag</param>
        /// <returns>void</returns>
        public void UpdateActiveFlag(ActiveFlagModel data)
        {
            productRepository.UpdateActiveFlag(data);
        }

        /// <summary>
        /// Get the server status for a product
        /// </summary>
        /// <param name="productId">The product id</param>
        /// <returns>The server status</returns>
        public string GetServerStatus(int productId)
        {
            return productRepository.GetServerStatus(productId);
        }

        /// <summary>
        /// Get the server object
        /// </summary>
        /// <param name="serverId">The server id</param>
        /// <returns>The server object</returns>
        public ServerDto GetServer(int serverId)
        {
            var server = GetServers(s => s.Server != null && s.Server.Id == serverId).SingleOrDefault();
            if (server == null)
            {
                throw new NotFoundException("server", serverId);
            }
            return server;
        }

        /// <summary>
        /// Get the server object
        /// </summary>
        /// <param name="productId">The product id</param>
        /// <returns>The server object</returns>
        public ServerDto GetServerByProduct(int productId)
        {
            var server = TryGetServer(productId);
            if (server == null)
            {
                throw new NotFoundException("server for product", productId);
            }
            return server;
        }

        /// <summary>
        /// Get the server object or null
        /// </summary>
        /// <param name="productId">The product id</param>
        /// <returns>The server object or null</returns>
        public ServerDto TryGetServer(int productId)
        {
            return GetServers(s => s.Product.ProductId == productId && s.Server != null && s.Server.Active).SingleOrDefault();
        }

        /// <summary>
        /// Get a collection of server objects
        /// </summary>
        /// <param name="predicate">The predicate to filter the query by</param>
        /// <returns>The collection of server objects</returns>
        public IEnumerable<ServerDto> GetServers(Expression<Func<FlatServer, bool>> predicate) =>
            productRepository
                .GetFlatServers(predicate)
                .GroupBy(
                    s => ServerDto.Create(s, configuration),
                    (server, group) =>
                    {
                        server.Logs = group
                            .Where(l => l.Log != null)
                            .Select(s => s.Log)
                            .Select(ServerLogDto.Create)
                            .OrderByDescending(l => l.Timestamp);
                        return server;
                    }
                );

        /// <summary>
        /// Get a collection of all server objects
        /// </summary>
        /// <returns>The collection of all server objects</returns>
        public IEnumerable<ServerDto> GetServers() => GetServers(s => true);

        /// <summary>
        /// Returns the number of servers associated with a product
        /// </summary>
        /// <param name="productId">The product id</param>
        /// <returns>The number of servers</returns>
        public int GetServerCount(int productId) => productRepository.GetServerCount(productId);

        /// <summary>
        /// Set the favorite status of a product for the current user
        /// </summary>
        /// <param name="productName">The product name</param>
        /// <param name="isFavorite">Whether the product is favorite</param>
        public void Favorite(string productName, bool isFavorite) => productRepository.Favorite(productName, isFavorite);
    }
}
