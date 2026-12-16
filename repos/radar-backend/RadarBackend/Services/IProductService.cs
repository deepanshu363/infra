using System.Linq.Expressions;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Jenkins;
using RadarBackend.Models.Local.Servers;
using RadarBackend.Models.Local.Taxonomy;
using RadarBackend.Models.Output.Servers;
using RadarBackend.Models.Output.Taxonomy;

namespace RadarBackend.Services
{
    public interface IProductService
    {
        int GetProductId(string shortName);
        bool ProductExistsByShortName(string shortName);
        bool ProductExistsById(int productId);
        int CreateProduct(Product product);
        IEnumerable<ProductDto> GetProducts(Expression<Func<FlatProduct, bool>> predicate);
        IEnumerable<Product> GetAllActiveProducts();
        Product GetProductById(int id);
        ProductDto GetProductByShortName(string shortName);
        void UpdateProduct(Product product);
        void UpdateMaxVmSize(MaxVMSizeData sizeData);
        void CreateJobsForProduct(Product product);
        void CreateJobsForComponent(ComponentConfig component);
        JenkinsPath GetJenkinsPath(BuildSystemJob job, string productName, string componentName);
        Product GetProductByLongName(string longName);
        void UpdateCanKeepNodeOnFailure(CanKeepNodeModel data);
        void UpdateActiveFlag(ActiveFlagModel data);
        string GetServerStatus(int productId);
        ServerDto GetServer(int serverId);
        ServerDto GetServerByProduct(int productId);
        ServerDto TryGetServer(int productId);
        IEnumerable<ServerDto> GetServers();
        IEnumerable<ServerDto> GetServers(Expression<Func<FlatServer, bool>> predicate);
        int GetServerCount(int productId);
        void Favorite(string productName, bool isFavorite);
    }
}
