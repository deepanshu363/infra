using RadarBackend.Exceptions.impl;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Taxonomy;
using RadarBackend.Repositories.impl;

namespace RadarTests.Repositories
{
    public class ProductRepositoryTest
    {
        #region ProductExistsById

        [Test]
        public void ProductExistsByIdSuccess()
        {
            var repo = Dependencies.GetInstance<ProductRepository>();
            var actual = repo.ProductExistsById(1501);
            Assert.IsTrue(actual);
        }

        [Test]
        public void ProductExistsByIdInactive()
        {
            var repo = Dependencies.GetInstance<ProductRepository>();
            var actual = repo.ProductExistsById(1503);
            Assert.IsFalse(actual);
        }

        [Test]
        public void ProductExistsByIdNotFound()
        {
            var repo = Dependencies.GetInstance<ProductRepository>();
            var actual = repo.ProductExistsById(0);
            Assert.IsFalse(actual);
        }

        #endregion

        #region ProductExistsByShortName

        [Test]
        public void ProductExistsByShortNameSuccess()
        {
            var repo = Dependencies.GetInstance<ProductRepository>();
            var actual = repo.ProductExistsByShortName("test product short name 1501");
            Assert.IsTrue(actual);
        }

        [Test]
        public void ProductExistsByShortNameInactive()
        {
            var repo = Dependencies.GetInstance<ProductRepository>();
            var actual = repo.ProductExistsByShortName("test product short name 1503");
            Assert.IsFalse(actual);
        }

        [Test]
        public void ProductExistsByShortNameNotFound()
        {
            var repo = Dependencies.GetInstance<ProductRepository>();
            var actual = repo.ProductExistsByShortName("invalid");
            Assert.IsFalse(actual);
        }

        #endregion

        #region ProductExistsByShortName

        [Test]
        public void CreateProductTest()
        {
            var repo = Dependencies.GetInstance<ProductRepository>();
            var actual = repo.CreateProduct(
                new Product { ProductShortName = "test product short name", ProductLongName = "test product long name" }
            );
            Assert.AreEqual(1504, actual);
        }

        #endregion

        #region GetProducts

        [Test]
        public void GetProductsVoidTest()
        {
            var repo = Dependencies.GetInstance<ProductRepository>();
            var actual = repo.GetProducts(_ => false);
            Assert.AreEqual(0, actual.Count());
        }

        [Test]
        public void GetProductsForConfigTest()
        {
            var repo = Dependencies.GetInstance<ProductRepository>();
            var actual = repo.GetProducts(f => f.ComponentConfig.Id == 1601);
            Assert.AreEqual(3, actual.Count());
        }

        [Test]
        public void GetProductsTest()
        {
            var repo = Dependencies.GetInstance<ProductRepository>();
            var actual = repo.GetProducts(f => f.Product.ProductShortName == "test product short name 1501");
            Assert.AreEqual(5, actual.Count());
        }

        #endregion


        #region GetAllActiveProducts

        [Test]
        public void GetAllActiveProducts()
        {
            var repo = Dependencies.GetInstance<ProductRepository>();
            var actual = repo.GetAllActiveProducts();
            Assert.AreEqual(2, actual.Count());
            Assert.AreEqual(new int[] { 1501, 1502 }, actual.Select(p => p.ProductId));
        }

        #endregion

        #region GetProductById

        [Test]
        public void GetProductByIdSuccess()
        {
            var repo = Dependencies.GetInstance<ProductRepository>();
            var actual = repo.GetProductById(1501);
            Assert.AreEqual(1501, actual.ProductId);
        }

        [Test]
        public void GetProductByIdInactive()
        {
            var repo = Dependencies.GetInstance<ProductRepository>();
            var actual = repo.GetProductById(1503);
            Assert.IsNull(actual);
        }

        [Test]
        public void GetProductByIdNotFound()
        {
            var repo = Dependencies.GetInstance<ProductRepository>();
            var actual = repo.GetProductById(0);
            Assert.IsNull(actual);
        }

        #endregion

        #region GetProductByShortName

        [Test]
        public void GetProductByShortNameSuccess()
        {
            var repo = Dependencies.GetInstance<ProductRepository>();
            var actual = repo.GetProductByShortName("test product short name 1501");
            Assert.AreEqual(1501, actual.ProductId);
        }

        [Test]
        public void GetProductByShortNameNotFound()
        {
            var repo = Dependencies.GetInstance<ProductRepository>();
            var actual = repo.GetProductByShortName("invalid");
            Assert.IsNull(actual);
        }

        #endregion

        #region GetProductId

        [Test]
        public void GetProductIdSuccess()
        {
            var repo = Dependencies.GetInstance<ProductRepository>();
            var actual = repo.GetProductId("test product short name 1501");
            Assert.AreEqual(1501, actual);
        }

        [Test]
        public void GetProductIdInactive()
        {
            var repo = Dependencies.GetInstance<ProductRepository>();
            var actual = repo.GetProductId("test product short name 1503");
            Assert.AreEqual(-1, actual);
        }

        [Test]
        public void GetProductIdNotFound()
        {
            var repo = Dependencies.GetInstance<ProductRepository>();
            var actual = repo.GetProductId("invalid");
            Assert.AreEqual(-1, actual);
        }

        #endregion

        #region UpdateProduct

        [Test]
        public void UpdateProductSuccess()
        {
            var repo = Dependencies.GetInstance<ProductRepository>();
            var product = ProductMocks.GetProduct();
            product.ProductShortName = "updated short name";
            product.ProductLongName = "updated long name";
            product.UpdatedBy = 1401;
            repo.UpdateProduct(product);
            var actual = repo.GetProductById(1501);
            Assert.AreEqual("updated short name", actual.ProductShortName);
            Assert.AreEqual("updated long name", actual.ProductLongName);
            Assert.AreEqual(1401, actual.UpdatedBy);
        }

        #endregion

        #region UpdateMaxVmSize

        [Test]
        public void UpdateMaxVmSizeSuccess()
        {
            var repo = Dependencies.GetInstance<ProductRepository>();
            repo.UpdateMaxVmSize(new MaxVMSizeData { ProductID = 1501, MaxVMSize = "large" });
            var actual = repo.GetProductById(1501);
            Assert.AreEqual("large", actual.MaxVmsize);
        }

        #endregion

        #region GetProductByLongName

        [Test]
        public void GetProductByLongNameSuccess()
        {
            var repo = Dependencies.GetInstance<ProductRepository>();
            var actual = repo.GetProductByLongName("TEST product long name 1501");
            Assert.AreEqual(1501, actual.ProductId);
        }

        [Test]
        public void GetProductByLongNameNotFound()
        {
            var repo = Dependencies.GetInstance<ProductRepository>();
            var actual = repo.GetProductByLongName("invalid");
            Assert.IsNull(actual);
        }

        #endregion

        #region UpdateCanKeepNodeOnFailure

        [Test]
        public void UpdateCanKeepNodeOnFailureSuccess()
        {
            var repo = Dependencies.GetInstance<ProductRepository>();
            repo.UpdateCanKeepNodeOnFailure(new CanKeepNodeModel { ProductID = 1501, CanKeepNodeOnFailure = true });
            var actual = repo.GetProductById(1501);
            Assert.IsTrue(actual.CanKeepNodeOnFailure);
        }

        #endregion

        #region Unit Tests for UpdateActiveFlag

        [Test]
        public void UpdateActiveFlagSuccess()
        {
            var repo = Dependencies.GetInstance<ProductRepository>();
            repo.UpdateActiveFlag(new ActiveFlagModel { ProductID = 1501, Active = 0 });
            repo.UpdateActiveFlag(new ActiveFlagModel { ProductID = 1501, Active = 1 });
            var actual = repo.GetProductById(1501);
            Assert.AreEqual(1, actual.Active);
        }

        #endregion


        #region Unit Tests for UpdateActiveFlagFailure
        [Test]
        public void UpdateActiveFlagFailure()
        {
            var repo = Dependencies.GetInstance<ProductRepository>();
            var invalidModel = new ActiveFlagModel { ProductID = -1, Active = 1 };
            var exception = Assert.Throws<NotFoundException>(() =>
            {
                repo.UpdateActiveFlag(invalidModel);
            });
        }

        #endregion

        #region GetServerStatus

        [Test]
        public void GetServerStatusSuccess()
        {
            var repo = Dependencies.GetInstance<ProductRepository>();
            var actual = repo.GetServerStatus(1501);
            Assert.AreEqual("ready", actual);
        }

        [Test]
        public void GetServerStatusNotFound()
        {
            var repo = Dependencies.GetInstance<ProductRepository>();
            var actual = repo.GetServerStatus(0);
            Assert.AreEqual("none", actual);
        }

        #endregion


        #region GetFlatServers

        [Test]
        public void GetFlatServersVoidTest()
        {
            var repo = Dependencies.GetInstance<ProductRepository>();
            var actual = repo.GetFlatServers(_ => false);
            Assert.AreEqual(0, actual.Count());
        }

        [Test]
        public void GetFlatServersWithStatusTest()
        {
            var repo = Dependencies.GetInstance<ProductRepository>();
            var actual = repo.GetFlatServers(f => f.Status.Status == "ready");
            Assert.AreEqual(2, actual.Count());
        }

        [Test]
        public void GetFlatServerTest()
        {
            var repo = Dependencies.GetInstance<ProductRepository>();
            var actual = repo.GetFlatServers(f => f.Server.Id == 1801);
            Assert.AreEqual(1, actual.Count());
        }

        #endregion

        #region GetProductIdByServerId

        [Test]
        public void GetProductIdByServerIdSuccess()
        {
            var repo = Dependencies.GetInstance<ProductRepository>();
            var actual = repo.GetProductIdByServerId(1801);
            Assert.AreEqual(1501, actual);
        }

        [Test]
        public void GetProductIdByServerIdNotFound()
        {
            var repo = Dependencies.GetInstance<ProductRepository>();
            var actual = repo.GetProductIdByServerId(0);
            Assert.AreEqual(0, actual);
        }

        #endregion

        #region GetServers

        [Test]
        public void GetServersSuccess()
        {
            var repo = Dependencies.GetInstance<ProductRepository>();
            var actual = repo.GetServers(1501);
            Assert.AreEqual(1, actual.Count());
        }

        #endregion
    }
}
