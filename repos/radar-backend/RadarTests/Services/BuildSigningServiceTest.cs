using NSubstitute;
using RadarBackend.Controllers;
using RadarBackend.Models.Entities;
using RadarBackend.Repositories;
using RadarBackend.Services;
using RadarBackend.Services.impl;

namespace RadarTests.Services
{
    class BuildSigningServiceTest
    {
        #region Tests
        private class TestBundle
        {
            public required IBuildSigningRepository Repository { get; set; }
            public required BuildSigningService Service { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var repo = Dependencies.GetInstance<IBuildSigningRepository>();
            return new TestBundle { Repository = repo, Service = new BuildSigningService(repo) };
        }

        #region Unit Tests for CreateBuildSigning
        [Test]
        public void CreateBuildSigningTest()
        {
            var bundle = GetBundle();
            Assert.DoesNotThrow(() => bundle.Service.CreateBuildSigning(new BuildSigning()));
            bundle.Repository.Received().createBuildSigning(Arg.Any<BuildSigning>());
        }
        #endregion
        #endregion
    }
}
