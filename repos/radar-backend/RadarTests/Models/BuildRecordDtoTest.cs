using RadarBackend.Configuration;
using RadarBackend.Mocks;
using RadarBackend.Models.Output.Build;

namespace RadarTests.Models
{
    public class BuildRecordDtoTest
    {
        [Test]
        public void AssertBuildRecordDtoNoServer()
        {
            var radarConfiguration = Dependencies.GetInstance<IRadarConfiguration>();
            var record = BuildMocks.GetFlatBuildRecord();
            var actual = BuildRecordDto.Create(record, radarConfiguration, null);
            var expected = BuildMocks.GetBuildRecordDto();
            expected.BuildURL = null;
            JsonAssert.AreEqual(expected, actual);
        }

        [Test]
        public void AssertBuildRecordDtoServerReprovisioned()
        {
            var radarConfiguration = Dependencies.GetInstance<IRadarConfiguration>();
            var record = BuildMocks.GetFlatBuildRecord();
            var actual = BuildRecordDto.Create(record, radarConfiguration, new DateTime(2020, 1, 1, 0, 0, 0, DateTimeKind.Utc));
            var expected = BuildMocks.GetBuildRecordDto();
            expected.BuildURL = null;
            JsonAssert.AreEqual(expected, actual);
        }

        [Test]
        public void AssertBuildRecordDtoWithUrl()
        {
            var radarConfiguration = Dependencies.GetInstance<IRadarConfiguration>();
            var record = BuildMocks.GetFlatBuildRecord();
            var actual = BuildRecordDto.Create(record, radarConfiguration, new DateTime(1999, 1, 1, 0, 0, 0, DateTimeKind.Utc));
            var expected = BuildMocks.GetBuildRecordDto();
            JsonAssert.AreEqual(expected, actual);
        }
    }
}
