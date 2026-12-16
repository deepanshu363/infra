using NSubstitute;
using RadarBackend.Controllers;
using RadarBackend.Exceptions.impl;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Services;

namespace RadarTests.Controllers
{
    public class BuildSigningControllerTest
    {
        #region Tests
        private class TestBundle
        {
            public required IBuildService BuildService { get; set; }
            public required IBuildSigningService Service { get; set; }
            public required TimeProvider TimeProvider { get; set; }
            public required BuildSigningController Controller { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var service = Dependencies.GetInstance<IBuildSigningService>();
            var buildService = Dependencies.GetInstance<IBuildService>();
            var timeProvider = Dependencies.GetInstance<TimeProvider>();
            return new TestBundle
            {
                BuildService = buildService,
                Service = service,
                TimeProvider = timeProvider,
                Controller = new BuildSigningController(buildService, service, timeProvider),
            };
        }

        #region Unit Tests for Create
        [Test]
        public void CreateBuildNodeNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.Create(BuildSigningMocks.GetBuildSigningModel(3401, 8209)));
            Assert.AreEqual("The build node with id '8209' was not found.", ex.Message);
        }

        [Test]
        public void CreateSuccess()
        {
            var bundle = GetBundle();
            bundle.Controller.Create(BuildSigningMocks.GetBuildSigningModel(3401, 8201));
            bundle.Service.Received().CreateBuildSigning(Arg.Any<BuildSigning>());
            bundle.BuildService.Received().AssertBuildRecordExists(3401);
        }
        #endregion

        #endregion
    }
}
