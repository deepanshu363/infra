using NSubstitute;
using RadarBackend.Exceptions.impl;
using RadarBackend.Mocks;
using RadarBackend.Models.Local.Artifact;
using RadarBackend.Repositories;
using RadarBackend.Services;
using RadarBackend.Services.impl;

namespace RadarTests.Services
{
    [TestFixture]
    public class ArtifactsServiceTest
    {
        private class TestBundle()
        {
            public required IBuildService BuildService { get; set; }
            public required IArtifactsRepository ArtifactsRepository { get; set; }
            public required ArtifactsService Service { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var buildService = Dependencies.GetInstance<IBuildService>();
            var artifactsRepo = Dependencies.GetInstance<IArtifactsRepository>();
            return new TestBundle()
            {
                BuildService = buildService,
                ArtifactsRepository = artifactsRepo,
                Service = new ArtifactsService(buildService, artifactsRepo),
            };
        }

        [Test]
        public void GetArtifactsNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Service.Get(123));
            Assert.AreEqual("No artifacts were found for the requested build.", ex.Message);
        }

        [Test]
        public void GetSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.Get(3401);
            var expected = ArtifactMocks.GetScannedArtifactsDto();
            JsonAssert.AreEqual(expected, actual);
            bundle.BuildService.Received().AssertBuildRecordExists(3401);
        }

        [Test]
        public void SetNotFoundTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BuildNotFoundException>(() => bundle.Service.Set(ArtifactMocks.GetArtifactsModel(4701, 123)));
            Assert.AreEqual("The build record with id '123' was not found.", ex.Message);
        }

        [Test]
        public void SetDuplicatePathErrorTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BadRequestException>(() =>
                bundle.Service.Set(
                    new ArtifactsModel
                    {
                        BuildRecordId = 3401,
                        Files = new List<ArtifactsFile>
                        {
                            new ArtifactsFile { Checksum = "abc1", Path = "/path/to/file" },
                            new ArtifactsFile { Checksum = "abc2", Path = "/path/to/file" },
                        },
                    }
                )
            );
            Assert.AreEqual("Can't add multiple artifacts with the same path.", ex.Message);
        }

        [Test]
        public void SetScanStartedErrorTest()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BadRequestException>(() =>
                bundle.Service.Set(
                    new ArtifactsModel
                    {
                        BuildRecordId = 3401,
                        Files = new List<ArtifactsFile>
                        {
                            new ArtifactsFile { Checksum = "abc", Path = "/path/to/file1" },
                            new ArtifactsFile { Checksum = "abc", Path = "/path/to/file2" },
                        },
                    }
                )
            );
            Assert.AreEqual("Can't add artifact records after the av scan has started.", ex.Message);
        }

        [Test]
        public void SetSuccessTest()
        {
            var bundle = GetBundle();
            var model = new ArtifactsModel
            {
                BuildRecordId = 3405,
                Files = new List<ArtifactsFile>
                {
                    new ArtifactsFile { Checksum = "abc", Path = "/path/to/file" },
                },
            };
            bundle.Service.Set(model);
            bundle.ArtifactsRepository.Received().Set(model);
        }
    }
}
