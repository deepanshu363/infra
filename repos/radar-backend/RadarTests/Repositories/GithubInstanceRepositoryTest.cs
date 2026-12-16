using RadarBackend.Repositories.impl;

namespace RadarTests.Repositories
{
    public class GithubInstanceRepositoryTest()
    {
        #region Get
        [Test]
        public void TestGetByNameSuccess()
        {
            var repo = Dependencies.GetInstance<GithubInstanceRepository>();
            var instance = repo.Get("test instance 1101")!;
            Assert.AreEqual(1101, instance.Id);
        }

        [Test]
        public void TestGetByNameInactive()
        {
            var repo = Dependencies.GetInstance<GithubInstanceRepository>();
            var instance = repo.Get("test instance 1103");
            Assert.IsNull(instance);
        }

        [Test]
        public void TestGetByNameNotFound()
        {
            var repo = Dependencies.GetInstance<GithubInstanceRepository>();
            var instance = repo.Get("will not find");
            Assert.IsNull(instance);
        }
        #endregion

        #region GetAll
        [Test]
        public void GetAllSuccess()
        {
            var repo = Dependencies.GetInstance<GithubInstanceRepository>();
            var instances = repo.GetAll();
            Assert.AreEqual(2, instances.Count());
        }
        #endregion

        #region GetById
        [Test]
        public void TestGetByIdSuccess()
        {
            var repo = Dependencies.GetInstance<GithubInstanceRepository>();
            var instance = repo.Get(1101)!;
            Assert.AreEqual(1101, instance.Id);
        }

        [Test]
        public void TestGetByIdInactive()
        {
            var repo = Dependencies.GetInstance<GithubInstanceRepository>();
            var instance = repo.Get(1103);
            Assert.IsNull(instance);
        }

        [Test]
        public void TestGetByIdNotFound()
        {
            var repo = Dependencies.GetInstance<GithubInstanceRepository>();
            var instance = repo.Get(0);
            Assert.IsNull(instance);
        }
        #endregion
    }
}
