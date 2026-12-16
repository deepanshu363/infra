using NSubstitute;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Repositories;
using RadarBackend.Services.impl;

namespace RadarTests.Services
{
    public class ArtifactoryInstanceServiceTest
    {
        #region Unit Tests for GetArtifactoryInstanceByName
        [Test]
        public void GetArtifactoryInstanceByNameSuccess()
        {
            var repository = Dependencies.GetInstance<IArtifactoryInstanceRepository>();
            var service = new ArtifactoryInstanceService(repository);
            var actual = service.GetArtifactoryInstanceByName("test instance 1001")!;
            JsonAssert.AreEqual(ArtifactMocks.GetArtifactoryInstanceDto(), actual);
            repository.Received().GetArtifactoryInstanceByName("test instance 1001");
        }

        [Test]
        public void GetArtifactoryInstanceByNameNotFound()
        {
            var repository = Dependencies.GetInstance<IArtifactoryInstanceRepository>();
            var service = new ArtifactoryInstanceService(repository);
            var actual = service.GetArtifactoryInstanceByName("invalid");
            Assert.IsNull(actual);
        }
        #endregion

        #region Unit Tests for GetArtifactoryInstanceByUrl
        [Test]
        public void GetArtifactoryInstanceByUrlTest()
        {
            var repository = Dependencies.GetInstance<IArtifactoryInstanceRepository>();
            var service = new ArtifactoryInstanceService(repository);
            var actual = service.GetArtifactoryInstanceByUrl("test url 1001")!;
            JsonAssert.AreEqual(ArtifactMocks.GetArtifactoryInstance(), actual);
            repository.Received().GetArtifactoryInstanceByUrl("test url 1001");
        }
        #endregion

        #region Unit Tests for GetActiveArtifactoryInstances
        [Test]
        public void GetActiveArtifactoryInstancesTest()
        {
            var repository = Dependencies.GetInstance<IArtifactoryInstanceRepository>();
            var service = new ArtifactoryInstanceService(repository);
            var actual = service.GetActiveArtifactoryInstances();
            JsonAssert.AreEqual(ArtifactMocks.GetArtifactoryInstancesDto(), actual);
            repository.Received().GetActiveArtifactoryInstances();
        }
        #endregion
    }
}
