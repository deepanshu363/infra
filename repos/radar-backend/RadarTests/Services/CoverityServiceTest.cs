using NSubstitute;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Repositories;
using RadarBackend.Services.impl;

namespace RadarTests.Services
{
    public class CoverityServiceTest
    {
        private class TestBundle
        {
            public required ICoverityRepository Repository { get; set; }
            public required CoverityService Service { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var repository = Dependencies.GetInstance<ICoverityRepository>();
            return new TestBundle { Repository = repository, Service = new CoverityService(repository) };
        }

        #region Unit Tests for SaveCoverityResult

        [Test]
        public void SaveCoverityResultTest()
        {
            var bundle = GetBundle();
            var result = new CoverityResult { CoverityResultId = 4801 };
            bundle.Repository.SaveCoverityResult(Arg.Any<CoverityResult>());
            bundle.Service.SaveCoverityResult(result);
            bundle.Repository.Received().SaveCoverityResult(result);
        }

        #endregion

        #region Unit Tests for GetCoverityResults

        [Test]
        public void GetCoverityResultsTest()
        {
            var bundle = GetBundle();
            bundle.Repository.GetCoverityResults(3410).Returns(CoverityMocks.GetFlatCoverityFailures());
            var actual = bundle.Service.GetCoverityResults(3410);
            JsonAssert.AreEqual(CoverityMocks.GetCoverityResultDtos(), actual);
        }

        #endregion

        #region Unit Tests for CoverityResultsExist

        [Test]
        public void CoverityResultsExists()
        {
            var bundle = GetBundle();
            bundle.Repository.CoverityResultsExist(3401, "32-bit").Returns(true);
            var actual = bundle.Service.CoverityResultsExist(3401, "32-bit");
            Assert.IsTrue(actual);
        }

        [Test]
        public void CoverityResultsDoesNotExist()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.CoverityResultsExist(3402, "32-bit");
            Assert.IsFalse(actual);
        }

        #endregion
    }
}
