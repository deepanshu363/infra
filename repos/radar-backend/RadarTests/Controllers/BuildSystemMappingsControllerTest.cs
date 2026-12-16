using RadarBackend.Controllers;
using RadarBackend.Exceptions.impl;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Services;

namespace RadarTests.Controllers
{
    public class BuildSystemMappingsControllerTest
    {
        #region Unit Tests for GetBuildSystemMapping

        [Test]
        public void GetBuildSystemsMappingSuccess()
        {
            var service = Dependencies.GetInstance<IBuildSystemsMappingService>();
            var controller = new BuildSystemMappingsController(service);
            var actual = controller.GetBuildSystemMapping("test value 1201", "test name 1301");
            JsonAssert.AreEqual(BuildSystemMappingMocks.GetBuildSystemMappingDto(), actual);
        }

        [Test]
        public void GetBuildSystemsMappingNoValue()
        {
            var service = Dependencies.GetInstance<IBuildSystemsMappingService>();
            var controller = new BuildSystemMappingsController(service);
            var actual = Assert.Throws<BadRequestException>(() => controller.GetBuildSystemMapping(string.Empty, "test system"));
            Assert.AreEqual("The 'value' property is missing from the request.", actual.Message);
        }

        [Test]
        public void GetBuildSystemsMappingNoSystem()
        {
            var service = Dependencies.GetInstance<IBuildSystemsMappingService>();
            var controller = new BuildSystemMappingsController(service);
            var actual = Assert.Throws<BadRequestException>(() => controller.GetBuildSystemMapping("test value", string.Empty));
            Assert.AreEqual("The 'buildSystemName' property is missing from the request.", actual.Message);
        }

        [Test]
        public void GetBuildSystemsMappingNotFound()
        {
            var service = Dependencies.GetInstance<IBuildSystemsMappingService>();
            var controller = new BuildSystemMappingsController(service);
            var actual = Assert.Throws<NotFoundException>(() => controller.GetBuildSystemMapping("test value", "test system"));
            Assert.AreEqual("The mapping 'test value' for 'test system' build system was not found.", actual.Message);
        }

        #endregion
    }
}
