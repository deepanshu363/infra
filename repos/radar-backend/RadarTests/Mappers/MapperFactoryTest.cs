using NSubstitute;
using RadarBackend.Mappers.impl;
using RadarBackend.Services;

namespace RadarTests.Mappers
{
    public class MapperFactoryTest
    {
        [Test]
        public void CreateInstanceTest()
        {
            var serviceProvider = Substitute.For<IServiceProvider>();
            serviceProvider.GetService(typeof(EcmMapper)).Returns(new EcmMapper(Substitute.For<IBuildSystemsMappingService>()));
            var mapperFactory = new MapperFactory(serviceProvider);
            var mapper = mapperFactory.CreateInstance("EcmMapper");
            Assert.AreEqual(mapper.GetType(), typeof(EcmMapper));
        }
    }
}
