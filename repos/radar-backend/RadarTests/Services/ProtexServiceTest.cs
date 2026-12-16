using NSubstitute;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.KPI;
using RadarBackend.Models.Output.Protex;
using RadarBackend.Repositories;
using RadarBackend.Services.impl;

namespace RadarTests.Services
{
    public class ProtexServiceTest
    {
        private class TestBundle
        {
            public required IProtexRepository Repository { get; set; }

            public required ProtexService Service { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var protexRepository = Dependencies.GetInstance<IProtexRepository>();
            return new TestBundle { Repository = protexRepository, Service = new ProtexService(protexRepository) };
        }

        [Test]
        public void SaveProtexResultTest()
        {
            var bundle = GetBundle();
            bundle.Repository.SaveProtexResult(Arg.Any<ProtexModel>());
            bundle.Service.SaveProtexResult(ProtexMocks.GetModel());
            bundle.Repository.Received().SaveProtexResult(Arg.Is<ProtexModel>(m => m.BuildRecordId == 3401));
        }

        [Test]
        public void GetProtexResultsTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.GetProtexResults(3403);
            var expected = new List<ProtexResultDto> { ProtexMocks.GetProtexResultDto(4503, 3403) };
            JsonAssert.AreEqual(expected, actual);
            JsonAssert.AreEqual(1, actual.Count());
        }
    }
}
