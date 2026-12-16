using NSubstitute;
using RadarBackend.Controllers;
using RadarBackend.Exceptions.impl;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Services;

namespace RadarTests.Controllers
{
    public class CoverityControllerTest
    {
        private class TestBundle
        {
            public required ICoverityService Service { get; set; }
            public required CoverityController Controller { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var coverityService = Dependencies.GetInstance<ICoverityService>();
            return new TestBundle { Service = coverityService, Controller = new CoverityController(coverityService) };
        }

        #region Tests
        #region Unit Tests for CoverityResults [POST]

        [Test]
        public void CoverityResultsAlreadyExists()
        {
            var bundle = GetBundle();
            bundle.Service.CoverityResultsExist(3401, "Default").Returns(true);
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.CoverityResults(CoverityMocks.GetCoverityModel()));
            Assert.AreEqual("Coverity results already exist for the specified build target 'Default'.", ex.Message);
        }

        [Test]
        public void CoverityResultsSuccess()
        {
            var bundle = GetBundle();
            bundle.Controller.CoverityResults(CoverityMocks.GetCoverityModel());
            bundle.Service.Received().SaveCoverityResult(Arg.Any<CoverityResult>());
        }

        #endregion

        #region Unit Tests for CoverityResults [GET]

        [Test]
        public void CoverityResultsReturnObjectTest()
        {
            var bundle = GetBundle();
            var results = CoverityMocks.GetCoverityResultDtos();
            bundle.Service.GetCoverityResults(3401).Returns(CoverityMocks.GetCoverityResultDtos());
            var actual = bundle.Controller.CoverityResults(3401);
            JsonAssert.AreEqual(results, actual);
        }

        #endregion

        #endregion Tests
    }
}
