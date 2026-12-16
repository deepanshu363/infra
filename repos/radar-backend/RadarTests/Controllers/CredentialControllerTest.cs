using Amazon.SecretsManager;
using Microsoft.Extensions.Logging;
using NSubstitute;
using RadarBackend.Controllers;
using RadarBackend.Exceptions.impl;
using RadarBackend.Mocks;
using RadarBackend.Models.Local.Credential;
using RadarBackend.Services;

namespace RadarTests.Controllers
{
    public class CredentialControllerTest
    {
        private class TestBundle
        {
            public required ICredentialConfigService Service { get; set; }
            public required ILogger<CredentialController> Logger { get; set; }
            public required CredentialController Controller { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var service = Dependencies.GetInstance<ICredentialConfigService>();
            var logger = Dependencies.GetInstance<ILogger<CredentialController>>();
            return new TestBundle
            {
                Service = service,
                Logger = logger,
                Controller = new CredentialController(service, logger),
            };
        }

        [Test]
        public async Task GetAllTest()
        {
            var bundle = GetBundle();
            var actual = await bundle.Controller.All(1501);
            JsonAssert.AreEqual(CredentialConfigMocks.GetCredentialDtos(), actual);
        }

        [Test]
        public async Task CreateAwsErrorTest()
        {
            var bundle = GetBundle();
            bundle
                .Service.When(x => x.Create(Arg.Any<JenkinsCredentialModel>()))
                .Do(x =>
                {
                    throw new AmazonSecretsManagerException("AWS Error test one");
                });
            var ex = Assert.ThrowsAsync<BadRequestException>(async () => await bundle.Controller.Create(CredentialConfigMocks.GetModel()));
            Assert.AreEqual("AWS Error test one", ex.Message);
            bundle.Logger.Received().LogError(Arg.Any<AmazonSecretsManagerException>(), "Failed to create credential");
        }

        [Test]
        public async Task CreateSuccessTest()
        {
            var bundle = GetBundle();
            var model = CredentialConfigMocks.GetModel();
            await bundle.Controller.Create(model);
            await bundle.Service.Received().Create(model);
        }

        [Test]
        public async Task UpdateAwsErrorTest()
        {
            var bundle = GetBundle();
            bundle
                .Service.When(x => x.Update(Arg.Any<JenkinsCredentialModel>()))
                .Do(x =>
                {
                    throw new AmazonSecretsManagerException("AWS Error test one");
                });
            var ex = Assert.ThrowsAsync<BadRequestException>(async () => await bundle.Controller.Update(CredentialConfigMocks.GetModel()));
            Assert.AreEqual("AWS Error test one", ex.Message);
            bundle.Logger.Received().LogError(Arg.Any<AmazonSecretsManagerException>(), "Failed to update credential");
        }

        [Test]
        public async Task UpdateSuccessTest()
        {
            var model = CredentialConfigMocks.GetModel();
            var bundle = GetBundle();
            await bundle.Controller.Update(model);
            await bundle.Service.Received().Update(model);
        }

        [Test]
        public async Task DeleteAwsErrorTest()
        {
            var bundle = GetBundle();
            bundle
                .Service.When(x => x.Delete(Arg.Any<JenkinsCredentialModel>()))
                .Do(x =>
                {
                    throw new AmazonSecretsManagerException("AWS Error test one");
                });
            var ex = Assert.ThrowsAsync<BadRequestException>(async () => await bundle.Controller.Delete(CredentialConfigMocks.GetModel()));
            Assert.AreEqual("AWS Error test one", ex.Message);
            bundle.Logger.Received().LogError(Arg.Any<AmazonSecretsManagerException>(), "Failed to delete credential");
        }

        [Test]
        public async Task DeleteSuccessTest()
        {
            var bundle = GetBundle();
            var model = CredentialConfigMocks.GetModel();
            await bundle.Controller.Delete(model);
            await bundle.Service.Delete(model);
        }
    }
}
