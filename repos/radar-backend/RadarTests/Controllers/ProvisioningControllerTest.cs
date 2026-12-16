using System;
using NSubstitute;
using RadarBackend.Controllers;
using RadarBackend.Exceptions.impl;
using RadarBackend.Libraries;
using RadarBackend.Mocks;
using RadarBackend.Models.Local.Provision;
using RadarBackend.Security;
using RadarBackend.Services;

namespace RadarTests.Controllers
{
    public class ProvisioningControllerTest
    {
        private class TestBundle
        {
            public required IBackgroundWorker BackgroundWorker { get; set; }
            public required IClaimHandler ClaimHandler { get; set; }
            public required IProductService ProductService { get; set; }
            public required IProvisioningService ProvisioningService { get; set; }
            public required ProvisioningController Controller { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var backgroundWorker = Dependencies.GetInstance<IBackgroundWorker>();
            var claimHandler = Dependencies.GetInstance<IClaimHandler>();
            var productService = Dependencies.GetInstance<IProductService>();
            var provisioningService = Dependencies.GetInstance<IProvisioningService>();
            return new TestBundle
            {
                BackgroundWorker = backgroundWorker,
                ClaimHandler = claimHandler,
                ProductService = productService,
                ProvisioningService = provisioningService,
                Controller = new ProvisioningController(backgroundWorker, claimHandler, productService, provisioningService),
            };
        }

        #region Unit Tests for Server [Get]

        [Test]
        public void ServerTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.Server(1801);
            JsonAssert.AreEqual(ServerMocks.GetServerDto(), actual);
        }

        #endregion

        #region Unit Tests for Success [POST]

        [Test]
        public void SuccessTest()
        {
            var bundle = GetBundle();
            var model = ServerMocks.GetProvisioningStatusModel();
            bundle.Controller.Success(model);
            bundle.ProvisioningService.Received().UpdateServerStatus(model);
        }

        #endregion

        #region Unit Tests for Error [POST]

        [Test]
        public void ErrorLogTest()
        {
            var bundle = GetBundle();
            bundle.Controller.Error(ServerMocks.GetProvisioningLogModel());
            bundle
                .ProvisioningService.Received()
                .UpdateServerStatus(Arg.Is<ProvisioningStatusModel>(m => m.Id == 3201 && m.Status == "Error"));
        }

        #endregion

        #region Unit Tests for Templates [GET]

        [Test]
        public void GetTemplatesTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.Templates();
            JsonAssert.AreEqual(ServerMocks.GetTemplates(), actual);
        }

        #endregion

        #region Unit Tests for Destroy [POST]

        [Test]
        public async Task DestroyTest()
        {
            var bundle = GetBundle();
            await bundle.Controller.Destroy(new ActionByServerId { ServerId = 1801 });
            await bundle.ProvisioningService.Received().DestroyServer(1801, "test user name 1401");
        }

        #endregion

        #region Unit Tests for BulkDestroy [POST]

        [Test]
        public void BulkDestroyTest()
        {
            var bundle = GetBundle();
            bundle.Controller.BulkDestroy(new ActionByServerIds { ServerIds = [1801, 1802] });
            bundle.BackgroundWorker.Received(2).Enqueue(Arg.Any<Func<IServiceProvider, Task>>());
        }

        #endregion

        #region Unit Tests for Reboot [POST]

        [Test]
        public async Task RebootTest()
        {
            var bundle = GetBundle();
            await bundle.Controller.Reboot(new ActionByServerId { ServerId = 1801 });
            await bundle.ProvisioningService.Received().RebootServer(1801, "test user name 1401");
        }

        #endregion

        #region Unit Tests for BulkReboot [POST]

        [Test]
        public void BulkRebootTest()
        {
            var bundle = GetBundle();
            bundle.Controller.BulkReboot(new ActionByServerIds { ServerIds = [1801, 1802] });
            bundle.BackgroundWorker.Received(2).Enqueue(Arg.Any<Func<IServiceProvider, Task>>());
        }

        #endregion

        #region Unit Tests for Reconfigure [POST]

        [Test]
        public async Task ReconfigureTest()
        {
            var bundle = GetBundle();
            await bundle.Controller.Reconfigure(new ActionByServerId { ServerId = 1801 });
            await bundle.ProvisioningService.Received().ReconfigureServer(1801, "test user name 1401");
        }

        #endregion

        #region Unit Tests for BulkReconfigure [POST]

        [Test]
        public void BulkReconfigureTest()
        {
            var bundle = GetBundle();
            bundle.Controller.BulkReconfigure(new ActionByServerIds { ServerIds = [1801, 1802] });
            bundle.BackgroundWorker.Received(2).Enqueue(Arg.Any<Func<IServiceProvider, Task>>());
        }

        #endregion

        #region Unit Tests for Provision [POST]

        [Test]
        public async Task ProvisionTest()
        {
            var bundle = GetBundle();
            var actual = await bundle.Controller.Provision(ServerMocks.GetProvisionProductModel());
            JsonAssert.AreEqual(ServerMocks.GetServerDto(), actual);
        }

        #endregion

        #region Unit Tests for GetActiveVMs [GET]

        [Test]
        public void ProvisionerGetActiveVMsSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.GetActiveVMs();
            JsonAssert.AreEqual(ServerMocks.GetVmNames(), actual);
        }

        #endregion

    }
}
