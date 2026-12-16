using RadarBackend.Configuration;
using RadarBackend.Controllers;
using RadarBackend.Models.Output.Proxy;
using RadarBackend.Services;

namespace RadarTests.Controllers
{
    public class ProxyControllerTest
    {
        [Test]
        public void GetSettingsTest()
        {
            var artifactoryService = Dependencies.GetInstance<IArtifactoryInstanceService>();
            var githubInstanceService = Dependencies.GetInstance<IGithubInstanceService>();
            var configurationService = Dependencies.GetInstance<INetworkConfiguration>();
            var controller = new ProxyController(artifactoryService, configurationService, githubInstanceService);
            var actual = controller.Settings();
            var expected = new ProxySettingsDto
            {
                ProxyHost = "proxy.example.com",
                ProxyPort = 9090,
                NoProxy = new List<string> { "1102.example.com", "test domain 1001", "test domain 1002", "test domain 1003" },
            };
            JsonAssert.AreEqual(expected, actual);
        }
    }
}
