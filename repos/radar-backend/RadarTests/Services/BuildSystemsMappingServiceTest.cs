using NSubstitute;
using RadarBackend.Models.Entities;
using RadarBackend.Repositories;
using RadarBackend.Services.impl;

namespace RadarTests.Services
{
    [TestFixture]
    public class BuildSystemsMappingServiceTest
    {
        #region GetBuildSystemMapping

        [Test]
        public void TestGetBuildSystemMappingSuccess()
        {
            var repo = Dependencies.GetInstance<IBuildSystemsMappingRepository>();
            var service = new BuildSystemsMappingService(repo);
            var actual = service.GetBuildSystemsMapping("test value 1201", "test name 1301")!;
            Assert.AreEqual("test product 1201", actual.ProductName);
            Assert.AreEqual("test component 1201", actual.ComponentName);
            Assert.AreEqual(1301, actual.BuildSystemId);
            repo.Received().GetBuildSystemsMapping("test value 1201", "test name 1301");
        }

        [Test]
        public void TestGetBuildSystemMappingNotFound()
        {
            var repo = Dependencies.GetInstance<IBuildSystemsMappingRepository>();
            var service = new BuildSystemsMappingService(repo);
            var actual = service.GetBuildSystemsMapping("no value", "no name");
            Assert.IsNull(actual);
            repo.Received().GetBuildSystemsMapping("no value", "no name");
        }

        #endregion
    }
}
