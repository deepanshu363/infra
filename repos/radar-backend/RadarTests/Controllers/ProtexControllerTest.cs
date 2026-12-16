using NSubstitute;
using RadarBackend.Controllers;
using RadarBackend.Mocks;
using RadarBackend.Services;

namespace RadarTests.Controllers
{
    public class ProtexControllerTest
    {
        private class TestBundle
        {
            public required IProtexService ProtexService { get; set; }
            public required IBuildService BuildService { get; set; }
            public required ProtexController Controller { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var protexService = Dependencies.GetInstance<IProtexService>();
            var buildService = Dependencies.GetInstance<IBuildService>();
            return new TestBundle
            {
                ProtexService = protexService,
                BuildService = buildService,
                Controller = new ProtexController(protexService, buildService),
            };
        }

        #region ProtexResults
        [Test]
        public void ProtexResultsPostSuccessfulTest()
        {
            var bundle = GetBundle();
            var model = ProtexMocks.GetModel();
            bundle.Controller.ProtexResults(model);
            bundle.BuildService.Received().AssertBuildRecordExists(3401);
            bundle.ProtexService.Received().SaveProtexResult(model);
        }

        [Test]
        public void GetProtexResultsTest()
        {
            var bundle = GetBundle();
            bundle.ProtexService.GetProtexResults(3401).Returns(ProtexMocks.GetProtexResultDtos());
            var actual = bundle.Controller.ProtexResults(3401);
            JsonAssert.AreEqual(ProtexMocks.GetProtexResultDtos(), actual);
        }
        #endregion
    }
}
