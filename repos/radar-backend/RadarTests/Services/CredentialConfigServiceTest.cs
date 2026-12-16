using System.Collections;
using NSubstitute;
using RadarBackend.Aws;
using RadarBackend.Exceptions.impl;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Credential;
using RadarBackend.Models.Output.Credential;
using RadarBackend.Repositories;
using RadarBackend.Services;
using RadarBackend.Services.impl;

namespace RadarTests.Services
{
    public class CredentialConfigServiceTest
    {
        private class TestBundle
        {
            public required IAwsSecretService AwsSecretService { get; set; }
            public required ICredentialConfigRepository Repository { get; set; }
            public required IProductService ProductService { get; set; }
            public required CredentialConfigService Service { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var awsSecretService = Dependencies.GetInstance<IAwsSecretService>();
            var repository = Dependencies.GetInstance<ICredentialConfigRepository>();
            var productService = Dependencies.GetInstance<IProductService>();
            return new TestBundle
            {
                AwsSecretService = awsSecretService,
                Repository = repository,
                ProductService = productService,
                Service = new CredentialConfigService(awsSecretService, repository, productService),
            };
        }

        private static readonly Func<CredentialConfigService, JenkinsCredentialModel, Task<CredentialDto>> createAction = (
            service,
            model
        ) => service.Create(model);
        private static readonly Func<CredentialConfigService, JenkinsCredentialModel, Task<CredentialDto>> updateAction = (
            service,
            model
        ) => service.Update(model);
        private static readonly Func<CredentialConfigService, JenkinsCredentialModel, Task<CredentialDto>> deleteAction = (
            service,
            model
        ) => service.Delete(model);
        private static readonly Action<IAwsSecretService, JenkinsCredentialModel> createCheck = (service, model) => service.Create(model);
        private static readonly Action<IAwsSecretService, JenkinsCredentialModel> updateCheck = (service, model) => service.Update(model);
        private static readonly Action<IAwsSecretService, JenkinsCredentialModel> deleteCheck = (service, model) => service.Delete(model);

        class BasicTestCases : IEnumerable
        {
            public IEnumerator GetEnumerator()
            {
                yield return new object[] { createAction };
                yield return new object[] { updateAction };
                yield return new object[] { deleteAction };
            }
        }

        class CustomTestCases : IEnumerable
        {
            public readonly CredentialDto credential = new CredentialDto
            {
                Id = "test id",
                Type = "usernamePassword",
                Username = "test user",
                Description = "test description",
                Available = true,
                Custom = true,
                Optional = true,
            };

            public IEnumerator GetEnumerator()
            {
                yield return new object[] { createAction, createCheck, credential };
                yield return new object[] { updateAction, updateCheck, credential };
                yield return new object[] { deleteAction, deleteCheck, null };
            }
        }

        class ConfiguredTestCases : IEnumerable
        {
            public IEnumerator GetEnumerator()
            {
                yield return new object[]
                {
                    createAction,
                    createCheck,
                    new CredentialDto
                    {
                        Id = "test id",
                        Type = "usernamePassword",
                        Username = "test user",
                        Description = "test description 3",
                        Available = true,
                        Custom = false,
                        Optional = false,
                        Access = "test access",
                    },
                };
                yield return new object[]
                {
                    updateAction,
                    updateCheck,
                    new CredentialDto
                    {
                        Id = "test id",
                        Type = "usernamePassword",
                        Username = "test user",
                        Description = "test description 3",
                        Available = true,
                        Custom = false,
                        Optional = false,
                        Access = "test access",
                    },
                };
                yield return new object[]
                {
                    deleteAction,
                    deleteCheck,
                    new CredentialDto
                    {
                        Id = "test id",
                        Type = "usernamePassword",
                        Username = null,
                        Description = "test description 2",
                        Available = false,
                        Custom = false,
                        Optional = false,
                        Access = "test access",
                    },
                };
            }
        }

        [Test]
        public async Task GetAllTest()
        {
            var bundle = GetBundle();
            bundle
                .AwsSecretService.Get(1501)
                .Returns(
                    new List<JenkinsCredentialModel>
                    {
                        new JenkinsCredentialModel
                        {
                            Id = "configured credential 1",
                            Description = "test description 1",
                            ProductId = 1501,
                            Secret = null,
                            Type = "usernamePassword",
                            Username = "test user 1",
                        },
                        new JenkinsCredentialModel
                        {
                            Id = "custom credential",
                            Description = "test custom description",
                            ProductId = 1501,
                            Secret = null,
                            Type = "usernamePassword",
                            Username = "test custom user",
                        },
                    }
                );
            bundle
                .Repository.Get()
                .Returns(
                    new List<CredentialConfig>
                    {
                        new CredentialConfig
                        {
                            Id = "configured credential 1",
                            Type = "usernamePassword",
                            Description = "test description 1",
                            Access = "test access 1",
                            Optional = false,
                        },
                        new CredentialConfig
                        {
                            Id = "configured credential 2",
                            Type = "sshUserPrivateKey",
                            Description = "test description 2",
                            Access = "test access 2",
                            Optional = true,
                        },
                    }
                );
            var expected = new List<CredentialDto>
            {
                new CredentialDto
                {
                    Id = "custom credential",
                    Type = "usernamePassword",
                    Description = "test custom description",
                    Custom = true,
                    Optional = true,
                    Available = true,
                    Username = "test custom user",
                },
                new CredentialDto
                {
                    Id = "configured credential 1",
                    Type = "usernamePassword",
                    Description = "test description 1",
                    Access = "test access 1",
                    Custom = false,
                    Optional = false,
                    Available = true,
                    Username = "test user 1",
                },
                new CredentialDto
                {
                    Id = "configured credential 2",
                    Type = "sshUserPrivateKey",
                    Description = "test description 2",
                    Access = "test access 2",
                    Custom = false,
                    Optional = true,
                    Available = false,
                },
            };
            var actual = await bundle.Service.Get(1501);
            JsonAssert.AreEqual(expected, actual);
        }

        [Test, TestCaseSource(typeof(CustomTestCases))]
        public async Task TestCreateCustomSuccess(
            Func<CredentialConfigService, JenkinsCredentialModel, Task<CredentialDto>> action,
            Action<IAwsSecretService, JenkinsCredentialModel> check,
            CredentialDto expected
        )
        {
            var bundle = GetBundle();
            var model = new JenkinsCredentialModel
            {
                Id = "test id",
                Type = "usernamePassword",
                Username = "test user",
                ProductId = 1501,
                Description = "test description",
            };
            var actual = await action(bundle.Service, model);
            JsonAssert.AreEqual(expected, actual);
            check(bundle.AwsSecretService.Received(), model);
        }

        [Test, TestCaseSource(typeof(ConfiguredTestCases))]
        public async Task TestCreateConfiguredSuccess(
            Func<CredentialConfigService, JenkinsCredentialModel, Task<CredentialDto>> action,
            Action<IAwsSecretService, JenkinsCredentialModel> check,
            CredentialDto expected
        )
        {
            var bundle = GetBundle();
            bundle
                .Repository.Get("test id")
                .Returns(
                    new CredentialConfig
                    {
                        Access = "test access",
                        Active = true,
                        Description = "test description 2",
                        Id = "test id",
                        Optional = false,
                        Type = "usernamePassword",
                    }
                );
            var model = new JenkinsCredentialModel
            {
                Id = "test id",
                Type = "usernamePassword",
                Username = "test user",
                ProductId = 1501,
                Description = "test description 3",
            };
            var actual = await action(bundle.Service, model);
            JsonAssert.AreEqual(expected, actual);
            check(bundle.AwsSecretService.Received(), model);
        }

        [Test, TestCaseSource(typeof(BasicTestCases))]
        public void TestCreateProductNotFound(Func<CredentialConfigService, JenkinsCredentialModel, Task<CredentialDto>> action)
        {
            var bundle = GetBundle();
            var model = new JenkinsCredentialModel
            {
                Id = "test id",
                Type = "usernamePassword",
                Username = "test user",
                ProductId = 0,
                Description = "test description",
            };
            var ex = Assert.ThrowsAsync<NotFoundException>(async () => await action(bundle.Service, model));
            Assert.AreEqual("Product with id '0' not found.", ex.Message);
        }

        [Test, TestCaseSource(typeof(BasicTestCases))]
        public void TestCreateProductNoUsername(Func<CredentialConfigService, JenkinsCredentialModel, Task<CredentialDto>> action)
        {
            var bundle = GetBundle();
            var model = new JenkinsCredentialModel
            {
                Id = "test id",
                Type = "usernamePassword",
                Username = "",
                ProductId = 1501,
                Description = "test description",
            };
            var ex = Assert.ThrowsAsync<BadRequestException>(async () => await action(bundle.Service, model));
            Assert.AreEqual("Missing username for credential with id 'test id'.", ex.Message);
        }

        [Test, TestCaseSource(typeof(BasicTestCases))]
        public void TestCreateInvalidType(Func<CredentialConfigService, JenkinsCredentialModel, Task<CredentialDto>> action)
        {
            var bundle = GetBundle();
            var model = new JenkinsCredentialModel
            {
                Id = "test id",
                Type = "invalid",
                Username = "test name",
                ProductId = 1501,
                Description = "test description",
            };
            var ex = Assert.ThrowsAsync<BadRequestException>(async () => await action(bundle.Service, model));
            Assert.AreEqual("Invalid credential type 'invalid'.", ex.Message);
        }

        [Test, TestCaseSource(typeof(BasicTestCases))]
        public void TestCreateInvalidTypeForConfiguredCredential(
            Func<CredentialConfigService, JenkinsCredentialModel, Task<CredentialDto>> action
        )
        {
            var bundle = GetBundle();
            bundle
                .Repository.Get("test id")
                .Returns(
                    new CredentialConfig
                    {
                        Active = true,
                        Access = "test access",
                        Description = "test description",
                        Id = "test id",
                        Optional = true,
                        Type = "usernamePassword",
                    }
                );
            var model = new JenkinsCredentialModel
            {
                Id = "test id",
                Type = "sshUserPrivateKey",
                Username = "test name",
                ProductId = 1501,
                Description = "test description",
            };
            var ex = Assert.ThrowsAsync<BadRequestException>(async () => await action(bundle.Service, model));
            Assert.AreEqual(
                "Invalid credential type for id 'test id'. Expected 'usernamePassword' but received 'sshUserPrivateKey'.",
                ex.Message
            );
        }
    }
}
