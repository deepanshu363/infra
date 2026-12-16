using NSubstitute;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Repositories;
using RadarBackend.Services.impl;

namespace RadarTests.Services
{
    public class VerDirServiceTest
    {
        private class TestBundle
        {
            public required IVerDirRepository Repository { get; set; }
            public required VerDirService Service { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var repository = Dependencies.GetInstance<IVerDirRepository>();
            return new TestBundle { Repository = repository, Service = new VerDirService(repository) };
        }

        #region Unit Tests for VerDirResultsExist
        [Test]
        public void VerDirResultsExistSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.VerdirResultsExist(3401);
            Assert.IsTrue(actual);
            bundle.Repository.Received().VerdirResultsExist(3401);
        }
        #endregion

        #region Unit Tests for SaveVerDirResult

        [Test]
        public void SaveVerDirResultTest()
        {
            var bundle = GetBundle();
            var result = new VerDirResult { BuildRecordId = 3401, Status = "test status" };
            bundle.Service.SaveVerdirResult(result);
            bundle.Repository.Received().SaveVerdirResult(result);
        }

        #endregion

        #region Unit Tests for GetVerDirResults

        [Test]
        public void GetVerDirResultsTest()
        {
            var bundle = GetBundle();
            bundle.Repository.GetVerdirResults(3401).Returns(VerDirMocks.GetFlatVerdirFailures());
            var actual = bundle.Service.GetVerdirResults(3401);
            JsonAssert.AreEqual(VerDirMocks.GetVerdirResultDtos(), actual);
        }

        #endregion
    }
}
