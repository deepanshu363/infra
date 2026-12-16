using NSubstitute;
using RadarBackend.Configuration;
using RadarBackend.Controllers;
using RadarBackend.Exceptions.impl;
using RadarBackend.Libraries;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local;
using RadarBackend.Models.Local.Provision;
using RadarBackend.Models.Local.Taxonomy;
using RadarBackend.Models.Output;
using RadarBackend.Queue;
using RadarBackend.Security;
using RadarBackend.Services;

namespace RadarTests.Controllers
{
    public class ProductControllerTest
    {
        private class TestBundle
        {
            public required IBackendHelper BackendHelper { get; set; }
            public required IClaimHandler ClaimHandler { get; set; }
            public required IJenkinsService JenkinsService { get; set; }
            public required IMembershipService MembershipService { get; set; }
            public required IMessageQueue MessageQueue { get; set; }

            public required INotificationService NotificationService { get; set; }
            public required IProductService ProductService { get; set; }
            public required IProvisioningService ProvisioningService { get; set; }
            public required IRadarConfiguration RadarConfiguration { get; set; }
            public required IReverseProxyService ReverseProxyService { get; set; }
            public required ISystemService SystemService { get; set; }
            public required ITokenService TokenService { get; set; }
            public required ITrace Trace { get; set; }
            public required TimeProvider TimeProvider { get; set; }
            public required ProductController Controller { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var backendHelper = Dependencies.GetInstance<IBackendHelper>();
            var claimHandler = Dependencies.GetInstance<IClaimHandler>();
            var jenkinsService = Dependencies.GetInstance<IJenkinsService>();
            var membershipService = Dependencies.GetInstance<IMembershipService>();
            var messageQueue = Dependencies.GetInstance<IMessageQueue>();
            var notificationService = Dependencies.GetInstance<INotificationService>();
            var productService = Dependencies.GetInstance<IProductService>();
            var provisioningService = Dependencies.GetInstance<IProvisioningService>();
            var radarConfiguration = Dependencies.GetInstance<IRadarConfiguration>();
            var reverseProxyService = Dependencies.GetInstance<IReverseProxyService>();
            var systemService = Dependencies.GetInstance<ISystemService>();
            var tokenService = Dependencies.GetInstance<ITokenService>();
            var trace = Dependencies.GetInstance<ITrace>();
            var timeProvider = Dependencies.GetInstance<TimeProvider>();
            return new TestBundle
            {
                BackendHelper = backendHelper,
                ClaimHandler = claimHandler,
                JenkinsService = jenkinsService,
                MembershipService = membershipService,
                MessageQueue = messageQueue,
                NotificationService = notificationService,
                ProductService = productService,
                ProvisioningService = provisioningService,
                RadarConfiguration = radarConfiguration,
                ReverseProxyService = reverseProxyService,
                SystemService = systemService,
                TokenService = tokenService,
                Trace = trace,
                TimeProvider = timeProvider,
                Controller = new ProductController(
                    backendHelper,
                    claimHandler,
                    jenkinsService,
                    membershipService,
                    messageQueue,
                    notificationService,
                    productService,
                    provisioningService,
                    radarConfiguration,
                    reverseProxyService,
                    systemService,
                    tokenService,
                    trace,
                    timeProvider
                ),
            };
        }

        #region Unit Tests for Create

        [Test]
        public void CreateSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.Create(ProductMocks.GetCreateModel());
            JsonAssert.AreEqual(new IdDto { Id = 1504 }, actual);
        }

        [Test]
        public void CreateProductNameExistsTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<AlreadyExistsException>(() =>
                bundle.Controller.Create(ProductMocks.GetCreateModel("test product short name 1501"))
            );
            Assert.AreEqual("The product with short name 'test product short name 1501' already exists.", ex.Message);
        }

        [Test]
        public void CreateProductLongNameExistsTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<AlreadyExistsException>(() =>
                bundle.Controller.Create(ProductMocks.GetCreateModel(null, "test product long name 1501"))
            );
            Assert.AreEqual("The product with long name 'test product long name 1501' already exists.", ex.Message);
        }

        [Test]
        public void CreateInvalidValuesTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.Create(ProductMocks.GetCreateModel("invalid")));
            Assert.AreEqual("Short name is incorrect. oops", ex.Message);
        }

        [Test]
        public void CreateInvalidCharacterUnderscoreTest()
        {
            var bundle = GetBundle();
            var model = ProductMocks.GetCreateModel();
            model.ShortName = "test_test";
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.Create(model));
            Assert.AreEqual("Short name is incorrect. Please use spaces instead of _", ex.Message);
        }

        [Test]
        public void CreateInvalidShortNameTest()
        {
            var bundle = GetBundle();
            var model = ProductMocks.GetCreateModel();
            model.ShortName = "ADMIN";
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.Create(model));
            Assert.AreEqual("Invalid product name.", ex.Message);
        }

        [Test]
        public void CreateInvalidLongNameTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BadRequestException>(() =>
                bundle.Controller.Create(ProductMocks.GetCreateModel("test product short name 1504", "invalid"))
            );
            Assert.AreEqual("Long name is incorrect. oops", ex.Message);
        }

        #endregion

        #region Unit Tests for createJobsForProduct
        [Test]
        public void CreateJobsForProductTest()
        {
            var bundle = GetBundle();
            bundle.Controller.CreateJobsForProduct(new ActionByProductIdModel { ProductId = 1504 });
            bundle.ProductService.Received().CreateJobsForProduct(Arg.Is<Product>(p => p.ProductId == 1504));
        }

        [Test]
        public void CreateJobsForProductNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() =>
                bundle.Controller.CreateJobsForProduct(new ActionByProductIdModel { ProductId = 0 })
            );
            Assert.AreEqual("The product with id '0' was not found.", ex.Message);
        }

        [Test]
        public void CreateJobsForProductInvalidServerStatus()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<InvalidServerStatusException>(() =>
                bundle.Controller.CreateJobsForProduct(new ActionByProductIdModel { ProductId = 1503 })
            );
            Assert.AreEqual("The operation cannot be completed because the server is at status 'invalid'.", ex.Message);
        }

        #endregion

        #region Unit Tests for getProductsBySolutionId


        [Test]
        public void GetProductsBySolutionIdSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.GetProductsBySolutionId();
            JsonAssert.AreEqual(ProductMocks.GetProductDtos(), actual);
        }

        #endregion

        #region Unit Tests for GetProductByShortName


        [Test]
        public void GetProductByShortNameSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.GetProductByShortName("test product short name 1501");
            JsonAssert.AreEqual(ProductMocks.GetProductDto(), actual);
        }

        [Test]
        public void GetProductByShortNameNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.GetProductByShortName("invalid"));
            Assert.AreEqual("The product with name 'invalid' was not found.", ex.Message);
        }

        #endregion

        #region Unit Tests for Update

        [Test]
        public void UpdateProductNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.ThrowsAsync<NotFoundException>(() => bundle.Controller.Update(ProductMocks.GetUpdateModel(0)));
            Assert.AreEqual("The product with id '0' was not found.", ex.Message);
        }

        [Test]
        public void UpdateProductNameExistsTest()
        {
            var bundle = GetBundle();
            var ex = Assert.ThrowsAsync<AlreadyExistsException>(() =>
                bundle.Controller.Update(ProductMocks.GetUpdateModel(1502, "test product short name 1501"))
            );
            Assert.AreEqual("The product with short name 'test product short name 1501' already exists.", ex.Message);
        }

        [Test]
        public void UpdateProductLongNameExistsTest()
        {
            var bundle = GetBundle();
            var ex = Assert.ThrowsAsync<AlreadyExistsException>(() =>
                bundle.Controller.Update(ProductMocks.GetUpdateModel(1502, "test product short name 1502", "test product long name 1501"))
            );
            Assert.AreEqual("The product with long name 'test product long name 1501' already exists.", ex.Message);
        }

        [Test]
        public void UpdateFailedValidationTest()
        {
            var bundle = GetBundle();
            var ex = Assert.ThrowsAsync<BadRequestException>(() => bundle.Controller.Update(ProductMocks.GetUpdateModel(1501, "invalid")));
            Assert.AreEqual("Short name is incorrect. oops", ex.Message);
        }

        [Test]
        public void UpdateProductInvalidServerStatus()
        {
            var bundle = GetBundle();
            var ex = Assert.ThrowsAsync<InvalidServerStatusException>(() =>
                bundle.Controller.Update(ProductMocks.GetUpdateModel(1503, "test product short name 1503", "test product short name 1503"))
            );
            Assert.AreEqual("The operation cannot be completed because the server is at status 'invalid'.", ex.Message);
        }

        [Test]
        public void RenameProductNoUserWarningTest()
        {
            var bundle = GetBundle();
            var model = ProductMocks.GetUpdateModel();
            model.ShortName = "UPDATED";
            var ex = Assert.ThrowsAsync<ConflictException>(() => bundle.Controller.Update(model));
            Assert.AreEqual("The product cannot be updated as the user has not been warned of restart", ex.Message);
        }

        [Test]
        public async Task UpdateProductSuccess()
        {
            var bundle = GetBundle();
            await bundle.Controller.Update(ProductMocks.GetUpdateModel(1501, null, "new long name"));
            bundle.JenkinsService.DidNotReceive().FolderExists(Arg.Any<string>(), Arg.Any<string>());
            bundle.JenkinsService.DidNotReceive().RenameFolder(Arg.Any<string>(), Arg.Any<string>(), Arg.Any<string>());
            bundle.NotificationService.Received().Notify(1501, "Product Name Change", Arg.Any<object>());
        }

        [Test]
        public async Task UpdateProductSuccessWithRename()
        {
            var bundle = GetBundle();
            var model = ProductMocks.GetUpdateModel(1501, "new short name", "new long name", true);
            await bundle.Controller.Update(model);
            bundle.JenkinsService.Received().RenameFolder("test product short name 1501", "test_product_short_name_1501", "new short name");
            bundle.ReverseProxyService.Received().EvictProductFromCache("test product short name 1501");
            bundle.ProvisioningService.Received().UpdateServerStatus(Arg.Any<ProvisioningStatusModel>());
            await bundle
                .MessageQueue.Received()
                .ReconfigureServerAsync(
                    "test trace id",
                    1801,
                    "test vm name",
                    "new short name",
                    1501,
                    "test vm size",
                    "MOCK_TOKEN",
                    "RENAME"
                );
            await bundle.ProvisioningService.DidNotReceive().DestroyServer(Arg.Any<int>(), Arg.Any<string>());
            bundle.NotificationService.Received().Notify(1501, "Product Name Change", Arg.Any<object>());
        }

        #endregion

        #region Unit Tests for Server

        [Test]
        public void GetServerSuccess()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.Server(1501);
            JsonAssert.AreEqual(ServerMocks.GetServerDto(), actual);
        }

        #endregion

        #region Unit Tests for UpdateMaxVmSize

        [Test]
        public void UpdateVmSizeProductNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.UpdateMaxVmSize(ProductMocks.GetMockVmSizeData(0)));
            Assert.AreEqual("The product with id '0' was not found.", ex.Message);
        }

        [Test]
        public void UpdateVmSizeInvalidValue()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BadRequestException>(() =>
                bundle.Controller.UpdateMaxVmSize(ProductMocks.GetMockVmSizeData(1501, "invalid"))
            );
            Assert.AreEqual("Invalid VM size 'invalid' selected.", ex.Message);
        }

        [Test]
        public void UpdateVmSizeSuccess()
        {
            var bundle = GetBundle();
            bundle.Controller.UpdateMaxVmSize(ProductMocks.GetMockVmSizeData());
            bundle.ProductService.Received().UpdateMaxVmSize(Arg.Any<MaxVMSizeData>());
        }

        #endregion

        #region Unit Tests for Servers

        [Test]
        public void ServersSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.Servers();
            JsonAssert.AreEqual(ServerMocks.GetServerDtos(), actual);
        }

        #endregion

        #region Unit Tests for UpdateCanKeepNodeOnFailure

        [Test]
        public void UpdateCanKeepNodeProductNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() =>
                bundle.Controller.UpdateCanKeepNodeOnFailure(new CanKeepNodeModel { ProductID = 0, CanKeepNodeOnFailure = true })
            );
            Assert.AreEqual("The product with id '0' was not found.", ex.Message);
        }

        [Test]
        public void UpdateCanKeepNodeSuccess()
        {
            var bundle = GetBundle();
            bundle.Controller.UpdateCanKeepNodeOnFailure(new CanKeepNodeModel { ProductID = 1501, CanKeepNodeOnFailure = true });
            bundle.ProductService.Received().UpdateCanKeepNodeOnFailure(Arg.Is<CanKeepNodeModel>(m => m.CanKeepNodeOnFailure == true));
        }

        #endregion

        #region Unit Tests for DisableProduct

        [Test]
        public async Task DisableProductTest()
        {
            var bundle = GetBundle();
            await bundle.Controller.Disable(ProductMocks.GetActionByProductIdModel());
            bundle.ProductService.Received().UpdateActiveFlag(Arg.Is<ActiveFlagModel>(m => m.Active == 0 && m.ProductID == 1501));
            await bundle.ProvisioningService.Received().DestroyServer(1803, "test user name 1401");
            await bundle.ProvisioningService.Received().DestroyServer(1804, "test user name 1401");
            await bundle.ProvisioningService.Received().DestroyServer(1805, "test user name 1401");
        }

        #endregion

        #region Unit Tests for UpdateActiveFlag

        [Test]
        public async Task UpdateActiveFlagTest()
        {
            var bundle = GetBundle();
            var payload = ProductMocks.GetActiveFlagModel();
            await bundle.Controller.UpdateActiveFlag(payload);
            bundle.ProductService.Received().UpdateActiveFlag(payload);
            await bundle.ProvisioningService.Received().DestroyServer(1803, "test user name 1401");
            await bundle.ProvisioningService.Received().DestroyServer(1804, "test user name 1401");
            await bundle.ProvisioningService.Received().DestroyServer(1805, "test user name 1401");
        }

        #endregion

        #region Unit Tests for Favorite

        [Test]
        public void FavoriteProductNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.Favorite(ProductMocks.GetFavoriteModel("invalid")));
            Assert.AreEqual("The product with name 'invalid' was not found.", ex.Message);
        }

        [Test]
        public void FavoriteSuccess()
        {
            var bundle = GetBundle();
            bundle.Controller.Favorite(ProductMocks.GetFavoriteModel());
            bundle.ProductService.Received().Favorite("test product short name 1501", true);
        }

        #endregion
    }
}
