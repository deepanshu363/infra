using System.Linq.Expressions;
using NSubstitute;
using RadarBackend.Configuration;
using RadarBackend.Exceptions.impl;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Servers;
using RadarBackend.Models.Local.Taxonomy;
using RadarBackend.Repositories;
using RadarBackend.Services;
using RadarBackend.Services.impl;

namespace RadarTests.Services
{
    public class ProductServiceTest
    {
        private class TestBundle
        {
            public required IBuildSystemJobService BuildSystemJobService { get; set; }
            public required IComponentService ComponentService { get; set; }
            public required IJenkinsService JenkinsService { get; set; }
            public required IProductRepository ProductRepository { get; set; }
            public required IIntegrationConfiguration IntegrationConfiguration { get; set; }
            public required ProductService Service { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var buildSystemJobService = Dependencies.GetInstance<IBuildSystemJobService>();
            var componentService = Dependencies.GetInstance<IComponentService>();
            var jenkinsService = Dependencies.GetInstance<IJenkinsService>();
            var productRepository = Dependencies.GetInstance<IProductRepository>();
            var integrationConfiguration = Dependencies.GetInstance<IIntegrationConfiguration>();
            return new TestBundle
            {
                BuildSystemJobService = buildSystemJobService,
                ComponentService = componentService,
                JenkinsService = jenkinsService,
                ProductRepository = productRepository,
                IntegrationConfiguration = integrationConfiguration,
                Service = new ProductService(
                    buildSystemJobService,
                    componentService,
                    jenkinsService,
                    productRepository,
                    integrationConfiguration
                ),
            };
        }

        #region Unit Tests for GetProductId

        [Test]
        public void GetProductIdTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetProductId("test product short name 1501");
            Assert.AreEqual(1501, actual);
        }

        #endregion

        #region Unit Tests for ProductExistsById

        [Test]
        public void ProductExistsByIdTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.ProductExistsById(1501);
            Assert.IsTrue(actual);
        }

        #endregion

        #region Unit Tests for ProductExistsByShortName

        [Test]
        public void ProductExistsByShortNameTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.ProductExistsByShortName("test product short name 1501");
            Assert.IsTrue(actual);
        }

        #endregion

        #region Unit Tests for CreateProduct
        [Test]
        public void CreateNewProductSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.CreateProduct(ProductMocks.GetProduct(0));
            Assert.AreEqual(1504, actual);
            bundle.ProductRepository.Received().CreateProduct(Arg.Any<Product>());
        }

        #endregion

        #region Unit Tests for GetProducts

        [Test]
        public void GetProductsSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetProducts(p => true);
            JsonAssert.AreEqual(ProductMocks.GetProductDtos(), actual);
        }

        #endregion

        #region Unit Tests for GetAllActiveProducts

        [Test]
        public void GetAllActiveProductsSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetAllActiveProducts();
            JsonAssert.AreEqual(ProductMocks.GetProducts(), actual);
        }

        #endregion

        #region Unit Tests for GetProductById
        [Test]
        public void GetProductByIdSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetProductById(1501);
            JsonAssert.AreEqual(1501, actual.ProductId);
        }

        #endregion

        #region Unit Tests for GetProductByShortName

        [Test]
        public void GetProductByShortNameSuccessTest()
        {
            var bundle = GetBundle();
            var repo = Substitute.For<IProductRepository>();
            repo.GetProducts(Arg.Any<Expression<Func<FlatProduct, bool>>>()).Returns(ProductMocks.GetFlatProducts());
            var actual = bundle.Service.GetProductByShortName("test short name");
            JsonAssert.AreEqual(ProductMocks.GetProductDto(), actual);
        }

        #endregion

        #region Unit Tests for UpdateProduct

        [Test]
        public void UpdateProductSuccessTest()
        {
            var bundle = GetBundle();
            var product = ProductMocks.GetProduct();
            bundle.Service.UpdateProduct(product);
            bundle.ProductRepository.Received().UpdateProduct(product);
        }

        #endregion

        #region Unit Tests for UpdateMaxVmSize
        [Test]
        public void UpdateMaxVmSize()
        {
            var bundle = GetBundle();
            var payload = new MaxVMSizeData { ProductID = 1501, MaxVMSize = "large" };
            bundle.Service.UpdateMaxVmSize(payload);
            bundle.ProductRepository.Received().UpdateMaxVmSize(payload);
        }
        #endregion

        #region Unit Tests for GetProductByLongName
        [Test]
        public void GetProductByLongNameSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetProductByLongName("test product long name 1501");
            JsonAssert.AreEqual(1501, actual.ProductId);
        }

        #endregion

        #region Unit Tests for UpdateCanKeepNodeOnFailure
        [Test]
        public void UpdateCanKeepNodeOnFailureTest()
        {
            var bundle = GetBundle();
            var payload = new CanKeepNodeModel { CanKeepNodeOnFailure = true, ProductID = 1501 };
            bundle.Service.UpdateCanKeepNodeOnFailure(payload);
            bundle.ProductRepository.Received().UpdateCanKeepNodeOnFailure(payload);
        }
        #endregion

        #region Unit Tests for UpdateActiveFlag
        [Test]
        public void UpdateActiveFlagTest()
        {
            var bundle = GetBundle();
            var payload = ProductMocks.GetActiveFlagModel();
            bundle.Service.UpdateActiveFlag(payload);
            bundle.ProductRepository.Received().UpdateActiveFlag(payload);
        }
        #endregion

        #region Unit Tests for GetServerStatus

        [Test]
        public void GetServerStatusTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetServerStatus(1501);
            Assert.AreEqual("ready", actual);
        }

        #endregion

        #region Unit Tests for GetServer

        [Test]
        public void GetServerSuccess()
        {
            var bundle = GetBundle();
            bundle.ProductRepository.GetFlatServers(Arg.Any<Expression<Func<FlatServer, bool>>>()).Returns(ServerMocks.GetFlatServers());
            var actual = bundle.Service.GetServer(1801);
            var expected = ServerMocks.GetServerDto();
            JsonAssert.AreEqual(expected, actual);
        }

        [Test]
        public void GetServerNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Service.GetServer(0));
            Assert.AreEqual("The server with id '0' was not found.", ex.Message);
        }

        #endregion

        #region Unit Tests for GetServerByProduct

        [Test]
        public void GetServerByProductSuccess()
        {
            var bundle = GetBundle();
            bundle.ProductRepository.GetFlatServers(Arg.Any<Expression<Func<FlatServer, bool>>>()).Returns(ServerMocks.GetFlatServers());
            var actual = bundle.Service.GetServerByProduct(1501);
            var expected = ServerMocks.GetServerDto();
            JsonAssert.AreEqual(expected, actual);
        }

        [Test]
        public void GetServerByProductNotFound()
        {
            var bundle = GetBundle();
            var productRepository = Substitute.For<IProductRepository>();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Service.GetServerByProduct(0));
            Assert.AreEqual("The server for product with id '0' was not found.", ex.Message);
        }

        #endregion

        #region Unit Tests for GetServers

        [Test]
        public void GetServersTest()
        {
            var bundle = GetBundle();
            bundle.ProductRepository.GetFlatServers(Arg.Any<Expression<Func<FlatServer, bool>>>()).Returns(ServerMocks.GetFlatServers());
            var actual = bundle.Service.GetServers();
            JsonAssert.AreEqual(ServerMocks.GetServerDtos(), actual);
        }

        #endregion

        #region Unit Tests for Favorite
        [Test]
        public void Favorite()
        {
            var bundle = GetBundle();
            bundle.Service.Favorite("test product short name 1501", true);
            bundle.ProductRepository.Received().Favorite("test product short name 1501", true);
        }
        #endregion
    }
}
