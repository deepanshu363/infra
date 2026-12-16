using RadarBackend.Controllers;
using RadarBackend.Exceptions.impl;
using RadarBackend.Mocks;
using RadarBackend.Services;

namespace RadarTests.Controllers
{
    public class ArtifactoryInstanceControllerTest
    {
        #region Unit Tests for GetAll

        [Test]
        public void GetAllTest()
        {
            var service = Dependencies.GetInstance<IArtifactoryInstanceService>();
            var controller = new ArtifactoryInstanceController(service);
            var actual = controller.GetAll();
            JsonAssert.AreEqual(ArtifactMocks.GetArtifactoryInstancesDto(), actual);
        }

        #endregion

        #region Unit Tests for GetByName

        [Test]
        public void GetByNameNotFoundTest()
        {
            var service = Dependencies.GetInstance<IArtifactoryInstanceService>();
            var controller = new ArtifactoryInstanceController(service);
            var ex = Assert.Throws<NotFoundException>(() => controller.GetByName("test"));
            Assert.AreEqual("Artifactory instance with name 'test' not found.", ex.Message);
        }

        [Test]
        public void GetByNameSuccessTest()
        {
            var service = Dependencies.GetInstance<IArtifactoryInstanceService>();
            var controller = new ArtifactoryInstanceController(service);
            var actual = controller.GetByName("test instance 1001");
            JsonAssert.AreEqual(ArtifactMocks.GetArtifactoryInstanceDto(), actual);
        }

        #endregion
    }
}
