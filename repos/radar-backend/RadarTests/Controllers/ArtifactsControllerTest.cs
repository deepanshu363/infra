using NSubstitute;
using RadarBackend.Controllers;
using RadarBackend.Mocks;
using RadarBackend.Services;

namespace RadarTests.Controllers
{
    public class ArtifactsControllerTest
    {
        private class TestBundle()
        {
            public required IArtifactsService Service { get; set; }
            public required ArtifactsController Controller { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var Service = Dependencies.GetInstance<IArtifactsService>();
            return new TestBundle() { Service = Service, Controller = new ArtifactsController(Service) };
        }

        [Test]
        public void GetArtifactsTest()
        {
            var bundle = GetBundle();
            var artifacts = ArtifactMocks.GetScannedArtifactsDto();
            var actual = bundle.Controller.Artifacts(3401);
            JsonAssert.AreEqual(artifacts, actual);
        }

        [Test]
        public void SetArtifactsTest()
        {
            var bundle = GetBundle();
            var model = ArtifactMocks.GetArtifactsModel();
            bundle.Controller.Artifacts(model);
            bundle.Service.Received().Set(model);
        }
    }
}
