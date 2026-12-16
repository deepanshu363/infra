using NSubstitute;
using RadarBackend.Aws;
using RadarBackend.Exceptions.impl;
using RadarBackend.Models.Entities;
using RadarBackend.Services;
using RadarBackend.Services.impl;

namespace RadarTests.Services
{
    public class AvScanServiceTest
    {
        private class TestBundle
        {
            public required IAwsBatchJob AwsBatchJob { get; set; }
            public required IBuildConfigurationService BuildConfigurationService { get; set; }
            public required IBuildService BuildService { get; set; }
            public required IComponentService ComponentService { get; set; }
            public required IProductService ProductService { get; set; }
            public required AvScanService Service { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var awsBatchJob = Dependencies.GetInstance<IAwsBatchJob>();
            var buildConfigurationService = Dependencies.GetInstance<IBuildConfigurationService>();
            var buildService = Dependencies.GetInstance<IBuildService>();
            var componentService = Dependencies.GetInstance<IComponentService>();
            var productService = Dependencies.GetInstance<IProductService>();
            return new TestBundle
            {
                AwsBatchJob = awsBatchJob,
                BuildConfigurationService = buildConfigurationService,
                BuildService = buildService,
                ComponentService = componentService,
                ProductService = productService,
                Service = new AvScanService(awsBatchJob, buildConfigurationService, buildService, componentService, productService),
            };
        }

        [Test]
        public void TriggerBuildNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<BuildNotFoundException>(() => bundle.Service.TriggerScan(0));
            Assert.AreEqual("The build record with id '0' was not found.", ex.Message);
        }

        [Test]
        public void TriggerNoUrl()
        {
            var bundle = GetBundle();
            bundle
                .BuildService.GetBuildRecordByBuildRecordId(3401)
                .Returns(new BuildRecord { BuildArtifactArtifactory = new BuildArtifactArtifactory { } });
            var ex = Assert.Throws<BadRequestException>(() => bundle.Service.TriggerScan(3401));
            Assert.AreEqual("The build does not contain an Artifactory URL.", ex.Message);
        }

        [Test]
        public void TriggerInvalidStatus()
        {
            var bundle = GetBundle();
            bundle
                .BuildService.GetBuildRecordByBuildRecordId(3401)
                .Returns(
                    new BuildRecord
                    {
                        AvScanStatus = "Successful",
                        BuildArtifactArtifactory = new BuildArtifactArtifactory { ArtifactoryUrl = "http://example.com" },
                    }
                );
            var ex = Assert.Throws<BadRequestException>(() => bundle.Service.TriggerScan(3401));
            Assert.AreEqual("Invalid av scan status 'Successful' for build.", ex.Message);
        }

        [Test]
        public void TriggerInvalidPromotionState()
        {
            var bundle = GetBundle();
            bundle
                .BuildService.GetBuildRecordByBuildRecordId(3401)
                .Returns(
                    new BuildRecord
                    {
                        AvScanStatus = "Failed",
                        BuildArtifactArtifactory = new BuildArtifactArtifactory { ArtifactoryUrl = "http://example.com" },
                        ComponentId = 1701,
                        ProductId = 1501,
                        BuildMilestoneNavigation = new BuildMilestone { PromotionState = 10 },
                    }
                );
            bundle.AwsBatchJob.AvScan(123, 345, "test product short name", "test component short name", "0.0.0").Returns("test job id");
            var ex = Assert.Throws<BadRequestException>(() => bundle.Service.TriggerScan(3401));
            Assert.AreEqual("The build must be at promotion state 20 or higher to trigger the av scan.", ex.Message);
        }

        [Test]
        public void TriggerSuccess()
        {
            var bundle = GetBundle();
            bundle
                .BuildService.GetBuildRecordByBuildRecordId(3401)
                .Returns(
                    new BuildRecord
                    {
                        AvScanStatus = "Failed",
                        BuildArtifactArtifactory = new BuildArtifactArtifactory { ArtifactoryUrl = "http://example.com" },
                        ComponentId = 1701,
                        ProductId = 1501,
                        BuildMilestoneNavigation = new BuildMilestone { PromotionState = 420 },
                    }
                );
            var jobId = bundle.Service.TriggerScan(3401);
            Assert.AreEqual("test job id", jobId);
            bundle.BuildService.Received().SetAvScanJobId(3401, "test job id");
            bundle.BuildService.Received().UpdateAvScanStatus(3401, "Submitted", 1, string.Empty);
        }
    }
}
