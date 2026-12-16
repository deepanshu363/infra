using System.Collections;
using Amazon.SecretsManager;
using Amazon.SecretsManager.Model;
using Newtonsoft.Json;
using NSubstitute;
using RadarBackend.Aws;
using RadarBackend.Aws.impl;
using RadarBackend.Models.Local.Credential;

namespace RadarTests.Aws
{
    public class AWSSecretServiceTest
    {
        class TestCases : IEnumerable
        {
            public IEnumerator GetEnumerator()
            {
                yield return new object[]
                {
                    new JenkinsCredentialModel
                    {
                        Id = "test id",
                        ProductId = 123,
                        Description = "",
                        Secret = "test secret",
                        Type = "usernamePassword",
                        Username = "test user",
                    },
                    "Credential 'test id' for product id '123'.",
                    new List<Tag>
                    {
                        new Tag { Key = "orbit:product:id", Value = "123" },
                        new Tag { Key = "jenkins:credentials:type", Value = "usernamePassword" },
                        new Tag { Key = "jenkins:credentials:username", Value = "test user" },
                    },
                };
                yield return new object[]
                {
                    new JenkinsCredentialModel
                    {
                        Id = "test id",
                        ProductId = 123,
                        Description = "test description",
                        Secret = "test secret",
                        Type = "sshUserPrivateKey",
                        Username = "test user",
                    },
                    "test description",
                    new List<Tag>
                    {
                        new Tag { Key = "orbit:product:id", Value = "123" },
                        new Tag { Key = "jenkins:credentials:type", Value = "sshUserPrivateKey" },
                        new Tag { Key = "jenkins:credentials:username", Value = "test user" },
                    },
                };
                yield return new object[]
                {
                    new JenkinsCredentialModel
                    {
                        Id = "test id",
                        ProductId = 123,
                        Description = "test description",
                        Secret = "test secret",
                        Type = "string",
                        Username = "test user",
                    },
                    "test description",
                    new List<Tag>
                    {
                        new Tag { Key = "orbit:product:id", Value = "123" },
                        new Tag { Key = "jenkins:credentials:type", Value = "string" },
                    },
                };
            }
        }

        [Test, TestCaseSource(typeof(TestCases))]
        public async Task CreateSecretTest(JenkinsCredentialModel model, string description, List<Tag> tags)
        {
            var client = Substitute.For<IAmazonSecretsManager>();
            var config = Substitute.For<IAwsConfiguration>();
            config.RadarEnvironment.Returns("dev");
            var service = new AwsSecretService(client, config);
            await service.Create(model);
            var expected = new CreateSecretRequest
            {
                Name = "dev/123/test id",
                Description = description,
                SecretString = "test secret",
                Tags = tags,
            };
            await client
                .Received()
                .CreateSecretAsync(
                    Arg.Is<CreateSecretRequest>(request => JsonConvert.SerializeObject(expected) == JsonConvert.SerializeObject(request))
                );
        }

        [Test, TestCaseSource(typeof(TestCases))]
        public async Task UpdateSecretTest(JenkinsCredentialModel model, string description, List<Tag> tags)
        {
            var client = Substitute.For<IAmazonSecretsManager>();
            var config = Substitute.For<IAwsConfiguration>();
            config.RadarEnvironment.Returns("dev");
            var service = new AwsSecretService(client, config);
            await service.Update(model);
            var expected = new UpdateSecretRequest
            {
                SecretId = "dev/123/test id",
                Description = description,
                SecretString = "test secret",
            };
            await client
                .Received()
                .UpdateSecretAsync(
                    Arg.Is<UpdateSecretRequest>(request => JsonConvert.SerializeObject(expected) == JsonConvert.SerializeObject(request))
                );
            var expected2 = new TagResourceRequest { SecretId = "dev/123/test id", Tags = tags };
            await client
                .Received()
                .TagResourceAsync(
                    Arg.Is<TagResourceRequest>(request => JsonConvert.SerializeObject(expected2) == JsonConvert.SerializeObject(request))
                );
        }

        [Test]
        public async Task DeleteSecretTest()
        {
            var client = Substitute.For<IAmazonSecretsManager>();
            var config = Substitute.For<IAwsConfiguration>();
            config.RadarEnvironment.Returns("dev");
            var service = new AwsSecretService(client, config);
            await service.Delete(
                new JenkinsCredentialModel
                {
                    Id = "test id",
                    ProductId = 123,
                    Description = "test description",
                    Secret = "test secret",
                    Type = "usernamePassword",
                    Username = "test user",
                }
            );
            var expected = new DeleteSecretRequest { ForceDeleteWithoutRecovery = true, SecretId = "dev/123/test id" };
            await client
                .Received()
                .DeleteSecretAsync(
                    Arg.Is<DeleteSecretRequest>(request => JsonConvert.SerializeObject(expected) == JsonConvert.SerializeObject(request))
                );
        }

        [Test]
        public void GetSecretsTest()
        {
            var client = Substitute.For<IAmazonSecretsManager>();
            client
                .ListSecretsAsync(Arg.Any<ListSecretsRequest>())
                .Returns(
                    new ListSecretsResponse
                    {
                        SecretList = new List<SecretListEntry>
                        {
                            new SecretListEntry
                            {
                                Name = "dev/123/test id 1",
                                Description = "test description 1",
                                Tags = new List<Tag>
                                {
                                    new Tag { Key = "jenkins:credentials:type", Value = "usernamePassword" },
                                    new Tag { Key = "jenkins:credentials:username", Value = "test user" },
                                },
                            },
                            new SecretListEntry
                            {
                                Name = "dev/123/test id 2",
                                Description = "test description 2",
                                Tags = new List<Tag>
                                {
                                    new Tag { Key = "jenkins:credentials:type", Value = "sshUserPrivateKey" },
                                    new Tag { Key = "jenkins:credentials:username", Value = "test user" },
                                },
                            },
                            new SecretListEntry
                            {
                                Name = "dev/123/test id 3",
                                Description = "test description 3",
                                Tags = new List<Tag>
                                {
                                    new Tag { Key = "jenkins:credentials:type", Value = "string" },
                                },
                            },
                        },
                    }
                );
            var config = Substitute.For<IAwsConfiguration>();
            config.RadarEnvironment.Returns("dev");
            var service = new AwsSecretService(client, config);
            var actual = service.Get(123);
            var expected = new List<JenkinsCredentialModel>
            {
                new JenkinsCredentialModel
                {
                    Id = "test id 1",
                    Description = "test description 1",
                    ProductId = 123,
                    Secret = null,
                    Type = "usernamePassword",
                    Username = "test user",
                },
                new JenkinsCredentialModel
                {
                    Id = "test id 2",
                    Description = "test description 2",
                    ProductId = 123,
                    Secret = null,
                    Type = "sshUserPrivateKey",
                    Username = "test user",
                },
                new JenkinsCredentialModel
                {
                    Id = "test id 3",
                    Description = "test description 3",
                    ProductId = 123,
                    Secret = null,
                    Type = "string",
                    Username = null,
                },
            };
            JsonAssert.AreEqual(expected, actual.Result);
        }
    }
}
