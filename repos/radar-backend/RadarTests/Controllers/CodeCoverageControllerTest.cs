using NSubstitute;
using RadarBackend.Controllers;
using RadarBackend.Mocks;
using RadarBackend.Services;

namespace RadarTests.Controllers
{
    public class CodeCoverageControllerTest
    {
        private class TestBundle
        {
            public required IBuildService BuildService { get; set; }
            public required ICodeCoverageService CodeCoverageService { get; set; }
            public required CodeCoverageController Controller { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var buildService = Dependencies.GetInstance<IBuildService>();
            var codeCoverageService = Dependencies.GetInstance<ICodeCoverageService>();
            return new TestBundle
            {
                BuildService = buildService,
                CodeCoverageService = codeCoverageService,
                Controller = new CodeCoverageController(buildService, codeCoverageService),
            };
        }

        #region Unit Tests for CodeCoverageResults [GET]

        [Test]
        public void GetCodeCoverageResults()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.CodeCoverageResults(3401);
            JsonAssert.AreEqual(CodeCoverageMocks.GetResultDtos(), actual);
            bundle.BuildService.Received().AssertBuildRecordExists(3401);
        }

        #endregion

        #region Unit Tests for CodeCoverageResults [POST]

        [Test]
        public void PostCodeCoverageResultSuccess()
        {
            var bundle = GetBundle();
            var model = CodeCoverageMocks.GetModel();
            bundle.Controller.CodeCoverageResults(model);
            bundle.CodeCoverageService.Received().SaveCodeCoverageResult(model);
            bundle.BuildService.Received().AssertBuildRecordExists(3401);
        }

        #endregion
    }
}
