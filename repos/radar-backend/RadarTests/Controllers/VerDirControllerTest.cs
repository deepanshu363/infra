using NSubstitute;
using RadarBackend.Controllers;
using RadarBackend.Exceptions.impl;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Output.Verdir;
using RadarBackend.Services;

namespace RadarTests.Controllers
{
    public class VerDirControllerTest
    {
        #region Tests
        private class TestBundle
        {
            public required IVerDirService Service { get; set; }
            public required VerDirController Controller { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var service = Dependencies.GetInstance<IVerDirService>();
            return new TestBundle { Service = service, Controller = new VerDirController(service) };
        }

        #region Unit Tests for VerDirResults POST

        [Test]
        public void VerDirResultsAlreadyExists()
        {
            var bundle = GetBundle();
            bundle.Service.VerdirResultsExist(3401).Returns(true);
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.VerDirResults(VerDirMocks.GetVerDirModel()));
            Assert.AreEqual("VerDir results already exists for the specified build.", ex.Message);
        }

        [Test]
        public void VerDirResultsNoFailures()
        {
            var bundle = GetBundle();
            var data = VerDirMocks.GetVerDirModel();
            data.FailureList = null;
            var ex = Assert.Throws<BadRequestException>(() => bundle.Controller.VerDirResults(data));
            Assert.AreEqual("FailureCount is non-zero but FailuresList is missing from payload.", ex.Message);
        }

        [Test]
        public void SaveVerDirResultsSuccess()
        {
            var bundle = GetBundle();
            bundle.Controller.VerDirResults(VerDirMocks.GetVerDirModel());
            bundle.Service.Received().SaveVerdirResult(Arg.Any<VerDirResult>());
        }

        #endregion

        #region Unit Tests for VerDirResults GET

        [Test]
        public void GetVerDirResultsSuccess()
        {
            var bundle = GetBundle();
            var results = new List<VerdirResultDto> { new VerdirResultDto { VerdirId = 234 } };
            bundle.Service.GetVerdirResults(3401).Returns(results);
            var actual = bundle.Controller.VerDirResults(3401);
            JsonAssert.AreEqual(results, actual);
        }

        #endregion

        #endregion Tests
    }
}
