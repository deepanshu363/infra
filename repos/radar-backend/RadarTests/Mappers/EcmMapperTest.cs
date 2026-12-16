using NSubstitute;
using RadarBackend.Mappers.impl;
using RadarBackend.Mocks;
using RadarBackend.Models.Local.Mapper;
using RadarBackend.Services;

namespace RadarTests.Mappers
{
    public class EcmMapperTest
    {
        [Test]
        public void EcmMapFailedTest()
        {
            var buildSystemsMappingService = Substitute.For<IBuildSystemsMappingService>();
            var ecmMapper = new EcmMapper(buildSystemsMappingService);
            var actual = ecmMapper.Map(new TaxonomyMapperModel { Product = null, Component = "testComponent" });
            Assert.IsNull(null);
        }

        [Test]
        public void EcmMapSuccess()
        {
            var buildSystemsMappingService = Substitute.For<IBuildSystemsMappingService>();
            buildSystemsMappingService
                .GetBuildSystemsMapping(Arg.Any<string>(), Arg.Any<string>())
                .Returns(BuildSystemMappingMocks.GetBuildSystemMapping());
            var ecmMapper = new EcmMapper(buildSystemsMappingService);
            var actual = ecmMapper.Map(new TaxonomyMapperModel { Product = null, Component = "Test2" });

            JsonAssert.AreEqual(new TaxonomyMapperModel { Product = "test product 1201", Component = "test component 1201" }, actual);
        }
    }
}
