using NSubstitute;
using RadarBackend.Controllers;
using RadarBackend.Exceptions.impl;
using RadarBackend.Mocks;
using RadarBackend.Models.Output.Build;
using RadarBackend.Models.Output.Servers;
using RadarBackend.Services;

namespace RadarTests.Controllers
{
    public class VersionControllerTest
    {
        private class TestBundle
        {
            public required IBuildService BuildService { get; set; }
            public required IProductService ProductService { get; set; }
            public required VersionController Controller { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var buildService = Dependencies.GetInstance<IBuildService>();
            var productService = Dependencies.GetInstance<IProductService>();
            return new TestBundle
            {
                BuildService = buildService,
                ProductService = productService,
                Controller = new VersionController(buildService, productService),
            };
        }

        #region Unit Tests for PipelineCommon GET

        [Test]
        public void GetPipelineCommonServerNotFound()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.PipelineCommon());
            JsonAssert.AreEqual("Server not found.", ex.Message);
        }

        [Test]
        public void GetPipelineCommonBuildNotFound()
        {
            var bundle = GetBundle();
            bundle.ProductService.GetServers().Returns([ServerMocks.GetServerDto(1501, 1801, "OrbitJenkins", "1.2.3.4")]);
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.PipelineCommon());
            JsonAssert.AreEqual("The build for template with version '1.2.3.4' was not found.", ex.Message);
        }

        [Test]
        public void GetPipelineCommonParameterNotFound()
        {
            var bundle = GetBundle();
            bundle.ProductService.GetServers().Returns([ServerMocks.GetServerDto(1501, 1801, "OrbitJenkins", "1.2.3.4")]);
            bundle.BuildService.GetBuildRecord("jenkins-templates", "1.2.3", 4, null, "Build").Returns(BuildMocks.GetBuildRecordDto());
            var ex = Assert.Throws<NotFoundException>(() => bundle.Controller.PipelineCommon());
            JsonAssert.AreEqual("The parameter for build with id '3401' was not found.", ex.Message);
        }

        [Test]
        public void GetPipelineCommonSuccess()
        {
            var bundle = GetBundle();
            bundle
                .ProductService.GetServers()
                .Returns([
                    ServerMocks.GetServerDto(1502, 1802, "OrbitJenkins", "0.0.0.0", new DateTime(2001, 1, 1)),
                    ServerMocks.GetServerDto(1501, 1801, "OrbitJenkins", "1.2.3.4", new DateTime(2002, 2, 2)),
                ]);
            bundle.BuildService.GetBuildRecord("jenkins-templates", "1.2.3", 4, null, "Build").Returns(BuildMocks.GetBuildRecordDto());
            bundle
                .BuildService.GetBuildParameters(3401)
                .Returns(
                    new BuildParameterDto[]
                    {
                        new BuildParameterDto { Name = "PIPELINE_COMMON_VERSION", Value = "Pipeline-common-1.1.1" },
                    }
                );
            var actual = bundle.Controller.PipelineCommon();
            JsonAssert.AreEqual("Pipeline-common-1.1.1", actual);
        }

        #endregion
    }
}
