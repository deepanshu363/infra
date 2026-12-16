using RadarBackend.Repositories.impl;

namespace RadarTests.Repositories
{
    [TestFixture]
    public class BuildSystemMappingRepositoryTest()
    {
        #region GetBuildSystemsMapping
        [Test]
        public void TestGetBuildSystemsMappingSuccess()
        {
            var repo = Dependencies.GetInstance<BuildSystemsMappingRepository>();
            var instance = repo.GetBuildSystemsMapping("Test value 1201", "TEST NAME 1301")!;
            Assert.AreEqual("test product 1201", instance.ProductName);
            Assert.AreEqual("test component 1201", instance.ComponentName);
        }

        [Test]
        public void TestGetBuildSystemsMappingNotFound()
        {
            var mapping = Dependencies.GetInstance<BuildSystemsMappingRepository>();
            var instance = mapping.GetBuildSystemsMapping("no value", "no buildSystemName");
            Assert.IsNull(instance);
        }
        #endregion
    }
}
