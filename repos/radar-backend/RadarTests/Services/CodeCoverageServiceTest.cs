using NSubstitute;
using RadarBackend.Exceptions.impl;
using RadarBackend.Mocks;
using RadarBackend.Repositories;
using RadarBackend.Services.impl;

namespace RadarTests.Services
{
    public class CodeCoverageServiceTest
    {
        private class TestBundle
        {
            public required ICodeCoverageRepository CodeCoverageRepository { get; set; }
            public required CodeCoverageService Service { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var codeCoverageRepository = Dependencies.GetInstance<ICodeCoverageRepository>();
            return new TestBundle
            {
                CodeCoverageRepository = codeCoverageRepository,
                Service = new CodeCoverageService(codeCoverageRepository),
            };
        }

        #region Unit Tests for SaveCodeCoverageResult

        [Test]
        public void SaveCodeCoverageResultSuccessTest()
        {
            var bundle = GetBundle();
            var model = CodeCoverageMocks.GetModel();
            bundle.Service.SaveCodeCoverageResult(model);
            bundle.CodeCoverageRepository.Received().SaveCodeCoverageResult(model, 5801);
        }

        [Test]
        public void SaveCodeCoverageToolNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Service.SaveCodeCoverageResult(CodeCoverageMocks.GetModel("invalid")));
            Assert.AreEqual("The coverage tool with name 'invalid' was not found.", ex.Message);
        }

        #endregion

        #region Unit Tests for GetCodeCoverageResults

        [Test]
        public void GetCodeCoverageResultsForBuildTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetCodeCoverageResults(3401);
            JsonAssert.AreEqual(CodeCoverageMocks.GetResultDtos(), actual);
        }

        #endregion
    }
}
