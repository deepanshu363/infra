using NSubstitute;
using RadarBackend.Controllers;
using RadarBackend.Mocks;
using RadarBackend.Models.Local.Jenkins;
using RadarBackend.Services;

namespace RadarTests.Controllers
{
    class ServerControllerTest
    {
        private class TestBundle
        {
            public required IServiceProvider ServiceProvider { get; set; }
            public required IServerService ServerService { get; set; }
            public required ServerController Controller { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var serviceProvider = Dependencies.GetInstance<IServiceProvider>();
            var serverService = Dependencies.GetInstance<IServerService>();
            return new TestBundle
            {
                ServerService = serverService,
                ServiceProvider = serviceProvider,
                Controller = new ServerController(serverService, serviceProvider),
            };
        }

        #region Unit Tests for RunScript

        [Test]
        public void RunScriptSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.RunScript(ServerMocks.GetServerScriptModel());
            JsonAssert.AreEqual(
                new JenkinsResponse
                {
                    error = null,
                    result = "OK",
                    productId = 1501,
                },
                actual
            );
        }

        #endregion

        #region Unit Tests for GetScripts
        [Test]
        public void GetScriptsSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.GetScripts();
            JsonAssert.AreEqual(JenkinsMocks.GetScriptDtos(), actual);
            bundle.ServerService.Received().GetAllScripts();
        }

        #endregion

        #region Unit Tests for  BulkRunScript

        [Test]
        public void BulkRunScriptSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Controller.BulkRunScript(ServerMocks.GetServersScriptModel());
            var expected = new List<JenkinsResponse>
            {
                new JenkinsResponse
                {
                    error = null,
                    productId = 1501,
                    result = "OK",
                },
                new JenkinsResponse
                {
                    error = null,
                    productId = 1502,
                    result = "OK",
                },
            };
            JsonAssert.AreEqual(expected, actual.OrderBy(i => i.productId));
        }

        #endregion
    }
}
