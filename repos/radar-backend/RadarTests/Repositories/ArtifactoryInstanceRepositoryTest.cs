using RadarBackend.Repositories.impl;

namespace RadarTests.Repositories
{
    public class ArtifactoryInstanceRepositoryTest()
    {
        #region GetArtifactoryInstanceByName
        [Test]
        public void TestGetByNameSuccess()
        {
            var repo = Dependencies.GetInstance<ArtifactoryInstanceRepository>();
            var instance = repo.GetArtifactoryInstanceByName("test instance 1001")!;
            Assert.AreEqual(1001, instance.Id);
        }

        [Test]
        public void TestGetByNameInactive()
        {
            var repo = Dependencies.GetInstance<ArtifactoryInstanceRepository>();
            var instance = repo.GetArtifactoryInstanceByName("test instance 1003");
            Assert.IsNull(instance);
        }

        [Test]
        public void TestGetByNameNotFound()
        {
            var repo = Dependencies.GetInstance<ArtifactoryInstanceRepository>();
            var instance = repo.GetArtifactoryInstanceByName("will not find");
            Assert.IsNull(instance);
        }
        #endregion

        #region GetArtifactoryInstanceByUrl
        [Test]
        public void TestGetByUrlSuccess()
        {
            var repo = Dependencies.GetInstance<ArtifactoryInstanceRepository>();
            var instance = repo.GetArtifactoryInstanceByUrl("test url 1001/")!;
            Assert.AreEqual(1001, instance.Id);
        }

        [Test]
        public void TestGetByUrlInactive()
        {
            var repo = Dependencies.GetInstance<ArtifactoryInstanceRepository>();
            var instance = repo.GetArtifactoryInstanceByUrl("test url 1003/");
            Assert.IsNull(instance);
        }

        [Test]
        public void TestGetByUrlNotFound()
        {
            var repo = Dependencies.GetInstance<ArtifactoryInstanceRepository>();
            var instance = repo.GetArtifactoryInstanceByUrl("will not find");
            Assert.IsNull(instance);
        }
        #endregion

        #region GetActiveArtifactoryInstances
        [Test]
        public void GetActiveArtifactoryInstancesSuccess()
        {
            var repo = Dependencies.GetInstance<ArtifactoryInstanceRepository>();
            var instances = repo.GetActiveArtifactoryInstances();
            Assert.AreEqual(2, instances.Count());
        }
        #endregion
    }
}
