using System.Linq.Expressions;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Servers;
using RadarBackend.Models.Local.Taxonomy;

namespace RadarBackend.Repositories
{
    public interface IProductRepository
    {
        bool ProductExistsById(int productId);
        bool ProductExistsByShortName(string shortName);
        IEnumerable<FlatProduct> GetProducts(Expression<Func<FlatProduct, bool>> predicate);
        IEnumerable<Product> GetAllActiveProducts();
        Product GetProductById(int id);
        Product GetProductByShortName(string shortName);
        Product GetProductByLongName(string longName);
        string GetServerStatus(int productId);
        int GetProductId(string shortName);
        int CreateProduct(Product product);
        void UpdateProduct(Product product);
        void UpdateMaxVmSize(MaxVMSizeData sizeData);
        void UpdateCanKeepNodeOnFailure(CanKeepNodeModel data);
        IEnumerable<FlatServer> GetFlatServers(Expression<Func<FlatServer, bool>> predicate);
        int GetProductIdByServerId(int id);
        IEnumerable<Server> GetServers(int productId);
        int GetServerCount(int productId);
        void Favorite(string productName, bool isFavorite);
        void UpdateActiveFlag(ActiveFlagModel data);
    }
}
