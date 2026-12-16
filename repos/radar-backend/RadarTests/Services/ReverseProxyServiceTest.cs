using NSubstitute;
using RadarBackend.Configuration;
using RadarBackend.Libraries;
using RadarBackend.Services.impl;

namespace RadarTests.Services
{
    public class ReverseProxyServiceTest
    {
        private class TestBundle
        {
            public required IApiUtils ApiUtils { get; set; }
            public required IIntegrationConfiguration IntegrationConfiguration { get; set; }
            public required ReverseProxyService Service { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var apiUtils = Dependencies.GetInstance<IApiUtils>();
            var integrationConfiguration = Dependencies.GetInstance<IIntegrationConfiguration>();
            return new TestBundle
            {
                ApiUtils = apiUtils,
                IntegrationConfiguration = integrationConfiguration,
                Service = new ReverseProxyService(apiUtils, integrationConfiguration),
            };
        }

        [Test]
        public void SuccessfullyEvictProductFromCache()
        {
            var bundle = GetBundle();
            bundle.Service.EvictProductFromCache("DUMMY_PRODUCT");
            bundle.ApiUtils.Received().GenericGetRequestWithAuth("https://jenkins.example.com:9999/product/dummy_product/", "DUMMY_TOKEN");
        }

        [Test]
        public void FailEvictingProductFromCache()
        {
            var bundle = GetBundle();
            var ex = Assert.Throws<HttpRequestException>(() => bundle.Service.EvictProductFromCache("invalid"));
            Assert.AreEqual("Reverse proxy responded with HTTP status code 500.", ex.Message);
        }
    }
}
