using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Repositories;
using RadarBackend.Services.impl;

namespace RadarTests.Services
{
    public class GithubInstanceServiceTest
    {
        #region Unit Tests for get by id

        [Test]
        public void GetByIdTest()
        {
            var repository = Dependencies.GetInstance<IGithubInstanceRepository>();
            var service = new GithubInstanceService(repository);
            var actual = service.Get(1101);
            JsonAssert.AreEqual(GithubMocks.GetInstance(), actual);
        }
        #endregion

        #region Unit Tests for get by name
        [Test]
        public void GetByNameTest()
        {
            var repository = Dependencies.GetInstance<IGithubInstanceRepository>();
            var service = new GithubInstanceService(repository);
            var actual = service.Get("test instance 1101");
            JsonAssert.AreEqual(GithubMocks.GetInstance(), actual);
        }
        #endregion

        #region Unit Tests for get all

        [Test]
        public void GetAllTest()
        {
            var repository = Dependencies.GetInstance<IGithubInstanceRepository>();
            var service = new GithubInstanceService(repository);
            var actual = service.GetAll();
            JsonAssert.AreEqual(GithubMocks.GetGithubInstancesDto(), actual);
        }

        #endregion
    }
}
