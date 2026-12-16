using Microsoft.AspNetCore.Hosting.Server;
using Microsoft.Extensions.Logging;
using NSubstitute;
using NUnit.Framework.Internal;
using RadarBackend.Configuration;
using RadarBackend.Exceptions.impl;
using RadarBackend.Libraries;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Queue;
using RadarBackend.Repositories;
using RadarBackend.Services;
using RadarBackend.Services.impl;

namespace RadarTests.Services
{
    public class ProvisioningServiceTest
    {
        private class TestBundle
        {
            public required IApiUtils ApiUtils { get; set; }
            public required IBackendHelper BackendHelper { get; set; }
            public required IBuildService BuildService { get; set; }
            public required IFileUtils FileUtils { get; set; }
            public required IJenkinsService JenkinsService { get; set; }
            public required ILogger<ProvisioningService> Logger { get; set; }
            public required IMembershipService MembershipService { get; set; }
            public required IMessageQueue MessageQueue { get; set; }
            public required IProductService ProductService { get; set; }
            public required IProvisioningRepository ProvisioningRepository { get; set; }
            public required IRadarConfiguration RadarConfiguration { get; set; }
            public required IReverseProxyService ReverseProxyService { get; set; }
            public required ISystemService SystemService { get; set; }
            public required ITokenService TokenService { get; set; }
            public required ITrace Trace { get; set; }
            public required TimeProvider TimeProvider { get; set; }
            public required ProvisioningService Service { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var apiUtils = Dependencies.GetInstance<IApiUtils>();
            var backendHelper = Dependencies.GetInstance<IBackendHelper>();
            var logger = Dependencies.GetInstance<ILogger<ProvisioningService>>();
            var buildService = Dependencies.GetInstance<IBuildService>();
            var fileUtils = Dependencies.GetInstance<IFileUtils>();
            var jenkinsService = Dependencies.GetInstance<IJenkinsService>();
            var membershipService = Dependencies.GetInstance<IMembershipService>();
            var messageQueue = Dependencies.GetInstance<IMessageQueue>();
            var productService = Dependencies.GetInstance<IProductService>();
            var provisioningRepository = Dependencies.GetInstance<IProvisioningRepository>();
            var radarConfiguration = Dependencies.GetInstance<IRadarConfiguration>();
            var reverseProxyService = Dependencies.GetInstance<IReverseProxyService>();
            var systemService = Dependencies.GetInstance<ISystemService>();
            var tokenService = Dependencies.GetInstance<ITokenService>();
            var trace = Dependencies.GetInstance<ITrace>();
            var timeProvider = Dependencies.GetInstance<TimeProvider>();
            return new TestBundle
            {
                ApiUtils = apiUtils,
                BackendHelper = backendHelper,
                BuildService = buildService,
                JenkinsService = jenkinsService,
                FileUtils = fileUtils,
                Logger = logger,
                MembershipService = membershipService,
                MessageQueue = messageQueue,
                ProductService = productService,
                ProvisioningRepository = provisioningRepository,
                RadarConfiguration = radarConfiguration,
                ReverseProxyService = reverseProxyService,
                SystemService = systemService,
                TimeProvider = timeProvider,
                TokenService = tokenService,
                Trace = trace,
                Service = new ProvisioningService(
                    apiUtils,
                    backendHelper,
                    buildService,
                    jenkinsService,
                    logger,
                    fileUtils,
                    membershipService,
                    messageQueue,
                    productService,
                    provisioningRepository,
                    radarConfiguration,
                    reverseProxyService,
                    systemService,
                    tokenService,
                    trace,
                    timeProvider
                ),
            };
        }

        #region Unit Tests for Activate

        [Test]
        public async Task ActivateTest()
        {
            var bundle = GetBundle();
            await bundle.Service.Activate(1803, 1501, "test user name 1401");
            bundle.ProvisioningRepository.Received().DeleteServer(1804);
            bundle.ProvisioningRepository.Received().DeleteServer(1805);
            await bundle.MessageQueue.Received().DestroyServerAsync("test trace id", 1804, "test server vm name 1804");
            await bundle.MessageQueue.Received().DestroyServerAsync("test trace id", 1805, "test server vm name 1805");
            bundle.ReverseProxyService.Received().EvictProductFromCache("test product short name 1501");
            bundle.ProvisioningRepository.Received().Activate(1803);
        }

        #endregion

        #region Unit Tests for GetServer

        [Test]
        public void GetServerTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetServer(1801);
            JsonAssert.AreEqual(ServerMocks.GetServer(), actual);
        }

        #endregion

        #region Unit Tests for GetServerStatus

        [Test]
        public void GetServerStatusTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetServerStatus(1801);
            Assert.AreEqual("ready", actual);
        }

        #endregion

        #region Unit Tests for UpdateServerStatus

        [Test]
        public void UpdateServerStatusNullModel()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BadRequestException>(() => bundle.Service.UpdateServerStatus(null));
            Assert.AreEqual("Provisioning data received is null or you have a syntax error.", ex.Message);
        }

        [Test]
        public void UpdateServerStatusNoServer()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Service.UpdateServerStatus(ProvisioningMocks.GetStatus(0)));
            Assert.AreEqual("The server with id '0' was not found.", ex.Message);
        }

        [Test]
        public void UpdateServerStatusSuccess()
        {
            var bundle = GetBundle();
            bundle.Service.UpdateServerStatus(ProvisioningMocks.GetStatus());
            bundle.ProvisioningRepository.Received().UpdateServerStatus(1801, "test ip address", "test vm name", "test status");
            bundle
                .ProvisioningRepository.Received()
                .UpdateProvisioningLog(Arg.Is<ServerLogging>(s => s.Message == "Updating Status to : test status"));
            bundle
                .ProvisioningRepository.Received()
                .UpdateProvisioningLog(Arg.Is<ServerLogging>(s => s.Message == "Updating IP address to : test ip address"));
            bundle
                .ProvisioningRepository.Received()
                .UpdateProvisioningLog(Arg.Is<ServerLogging>(s => s.Message == "Updating VM name to : test vm name"));
        }

        #endregion

        #region Unit Tests for GetServerStatus

        [Test]
        public void GetVmTemplatesTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetVmTemplates();
            JsonAssert.AreEqual(ServerMocks.GetTemplates(), actual);
        }

        #endregion

        #region Unit Tests for DestroyServer

        [Test]
        public async Task DestroyServerSuccess()
        {
            var bundle = GetBundle();
            await bundle.Service.DestroyServer(1801, "test user name 1401");
            var product = bundle.ProductService.GetProductById(1501);
            bundle.ProvisioningRepository.Received().DeleteServer(1801);
            bundle.BuildService.Received().CancelAllBuildsForProduct(product);
            bundle.ApiUtils.Received().NpsFreeLease(BuildRecordMocks.GetBuildRecord().BuildRecordId);
            await bundle.MessageQueue.Received().DestroyServerAsync("test trace id", 1801, "test server vm name 1801");
        }

        [Test]
        public void DestroyServerNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.ThrowsAsync<NotFoundException>(() => bundle.Service.DestroyServer(0, "test user name 1401"));
            Assert.AreEqual("The server with id '0' was not found.", ex.Message);
        }

        [Test]
        public void DestroyServerVmNameNotKnown()
        {
            var bundle = GetBundle();
            var ex = Assert.ThrowsAsync<BadRequestException>(() => bundle.Service.DestroyServer(1802, "test user name 1401"));
            Assert.AreEqual("The server cannot be destroyed as the VM name is not known yet. Try again later.", ex.Message);
        }

        [Test]
        public async Task DestroyServerSuccessNoNpsLeases()
        {
            var bundle = GetBundle();
            await bundle.Service.DestroyServer(1806, "test user name 1401");
            var product = bundle.ProductService.GetProductById(1502);
            bundle.ProvisioningRepository.Received().DeleteServer(1806);
            bundle.BuildService.Received().CancelAllBuildsForProduct(product);
            bundle.ApiUtils.DidNotReceive().NpsFreeLease(Arg.Any<int>());
            await bundle.MessageQueue.Received().DestroyServerAsync("test trace id", 1806, "test server vm name 1806");
        }

        #endregion

        #region Unit Tests for CreateServer

        [Test]
        public void CreateServerSuccess()
        {
            var bundle = GetBundle();
            var server = new Server { Id = 1801 };
            bundle.Service.CreateServer(server);
            bundle.ProvisioningRepository.Received().CreateServer(server);
        }

        #endregion

        #region Unit Tests for ProvisionServer

        [Test]
        public async Task ProvisionServerSuccess()
        {
            var bundle = GetBundle();
            await bundle.Service.ProvisionServer(ServerMocks.GetProvisionProductModel(1501), "test user name 1401");
            await bundle
                .MessageQueue.Received()
                .ProvisionServerAsync(
                    "test trace id",
                    1801,
                    "orbit-jenkins-testproductshortname1501-20000101000000",
                    "test product short name 1501",
                    1501,
                    "small",
                    "MOCK_TOKEN",
                    "PROVISION",
                    "test template name",
                    "test released version",
                    true
                );
        }

        [Test]
        public void ProvisionProductNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.ThrowsAsync<NotFoundException>(() =>
                bundle.Service.ProvisionServer(ServerMocks.GetProvisionProductModel(0), "test user name 1401")
            );
            Assert.AreEqual("The product with id '0' was not found.", ex.Message);
        }

        [Test]
        public void ProvisionInvalidTemplateTest()
        {
            var bundle = GetBundle();
            var model = ServerMocks.GetProvisionProductModel();
            model.TemplateVersion = "0.0.0.0";
            var ex = Assert.ThrowsAsync<BadRequestException>(() => bundle.Service.ProvisionServer(model, "test user name 1401"));
            Assert.AreEqual("Requested template 'test template name 0.0.0.0' is not valid.", ex.Message);
        }

        [Test]
        public void ProvisionInvalidVmSizeTest()
        {
            var bundle = GetBundle();
            var ex = Assert.ThrowsAsync<BadRequestException>(() =>
                bundle.Service.ProvisionServer(ServerMocks.GetProvisionProductModel(1501, "invalid"), "test user name 1401")
            );
            Assert.AreEqual("Invalid vm size 'invalid'.", ex.Message);
        }

        [Test]
        public void ProvisionVmSizeTooBig()
        {
            var bundle = GetBundle();
            var model = ServerMocks.GetProvisionProductModel(1501, "large");
            var ex = Assert.ThrowsAsync<BadRequestException>(() => bundle.Service.ProvisionServer(model, "test user name 1401"));
            Assert.AreEqual("The maximum VM size allowed for this product is 'medium'.", ex.Message);
        }

        [Test]
        public void ProvisionExistingServerNotReadyTest()
        {
            var bundle = GetBundle();
            var ex = Assert.ThrowsAsync<InvalidServerStatusException>(() =>
                bundle.Service.ProvisionServer(ServerMocks.GetProvisionProductModel(1503), "test user name 1401")
            );
            Assert.AreEqual("The operation cannot be completed because the server is at status 'invalid'.", ex.Message);
        }

        #endregion

        #region Unit Tests for GetActiveVMs

        [Test]
        public void GetActiveVMsSuccess()
        {
            var bundle = GetBundle();
            var expected = new List<string> { "test vm name 1", "test vm name 2" };
            bundle.ProvisioningRepository.GetActiveVMs().Returns(expected);
            var actual = bundle.Service.GetActiveVMs();
            JsonAssert.AreEqual(expected, actual);
        }

        #endregion

        #region Unit Tests for ReconfigureServer

        [Test]
        public async Task ReconfigureServer()
        {
            var bundle = GetBundle();
            await bundle.Service.ReconfigureServer(1801, "test user name 1401");
            await bundle
                .MessageQueue.Received()
                .ReconfigureServerAsync(
                    "test trace id",
                    1801,
                    "test server vm name 1801",
                    "test product short name 1501",
                    1501,
                    "test server vm size 1801",
                    "MOCK_TOKEN",
                    "RECONFIGURE"
                );
        }

        [Test]
        public void ReconfigureServerNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.ThrowsAsync<NotFoundException>(() => bundle.Service.ReconfigureServer(0, "test user name 1401"));
            Assert.AreEqual("The server with id '0' was not found.", ex.Message);
        }

        [Test]
        public void ReconfigureServerStatusNotReadyTest()
        {
            var bundle = GetBundle();
            var ex = Assert.ThrowsAsync<InvalidServerStatusException>(() => bundle.Service.ReconfigureServer(1804, "test user name 1401"));
            Assert.AreEqual("The operation cannot be completed because the server is at status 'configuring'.", ex.Message);
        }

        #endregion

        #region Unit Tests for RebootServer

        [Test]
        public async Task RebootServerSuccess()
        {
            var bundle = GetBundle();
            await bundle.Service.RebootServer(1801, "test user name 1401");
            await bundle.MessageQueue.Received().RebootServerAsync("test trace id", 1801, "test server vm name 1801");
        }

        [Test]
        public void RebootNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.ThrowsAsync<NotFoundException>(() => bundle.Service.RebootServer(0, "test user name 1401"));
            Assert.AreEqual("The server with id '0' was not found.", ex.Message);
        }

        [Test]
        public void RebootInvalidServerStatusTest()
        {
            var bundle = GetBundle();
            var ex = Assert.ThrowsAsync<InvalidServerStatusException>(() => bundle.Service.RebootServer(1803, "test user name 1401"));
            Assert.AreEqual("The operation cannot be completed because the server is at status 'invalid'.", ex.Message);
            bundle
                .ProvisioningRepository.Received()
                .UpdateProvisioningLog(
                    Arg.Is<ServerLogging>(l =>
                        l.Operation == "reboot"
                        && l.Id == 1803
                        && l.Message == "The operation cannot be completed because the server is at status 'invalid'."
                    )
                );
        }

        #endregion

        #region Unit Tests for GetServerCreationTime

        [Test]
        public void GetServerCreationTimeTest()
        {
            var bundle = GetBundle();
            var date = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc);
            var actual = bundle.Service.GetServerCreationTime(3401);
            Assert.AreEqual(date, actual);
        }

        #endregion
    }
}
