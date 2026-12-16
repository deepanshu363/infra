using Amazon.SecretsManager;
using Amazon.SecretsManager.Model;
using RadarBackend.Models.Local.Credential;
using RadarBackend.Models.Local.Jenkins;

namespace RadarBackend.Aws.impl
{
    public class AwsSecretService(IAmazonSecretsManager client, IAwsConfiguration configuration) : IAwsSecretService
    {
        /// <summary>
        /// Creates a new secret on AWS
        /// </summary>
        /// <param name="model">The credential to be stored as a secret</param>
        public async Task Create(JenkinsCredentialModel model)
        {
            var credential = Serialize(model);
            await client.CreateSecretAsync(
                new CreateSecretRequest
                {
                    Name = credential.Name,
                    Description = credential.Description,
                    SecretString = credential.SecretString,
                    Tags = credential.Tags,
                }
            );
        }

        /// <summary>
        /// Updates a secret on AWS
        /// </summary>
        /// <param name="model">The credential to be updated</param>
        public async Task Update(JenkinsCredentialModel model)
        {
            var credential = Serialize(model);
            await client.UpdateSecretAsync(
                new UpdateSecretRequest
                {
                    SecretId = credential.Name,
                    Description = credential.Description,
                    SecretString = credential.SecretString,
                }
            );
            await client.TagResourceAsync(new TagResourceRequest { SecretId = credential.Name, Tags = credential.Tags });
        }

        /// <summary>
        /// Deletes a secret on AWS
        /// </summary>
        /// <param name="model">The credential to be deleted</param>
        public async Task Delete(JenkinsCredentialModel model)
        {
            var credential = Serialize(model);
            await client.DeleteSecretAsync(new DeleteSecretRequest { ForceDeleteWithoutRecovery = true, SecretId = credential.Name });
        }

        /// <summary>
        /// Get secrets by product id
        /// </summary>
        /// <param name="productId">The product id</param>
        /// <returns>A list of Jenkins Credentials</returns>
        public async Task<IEnumerable<JenkinsCredentialModel>> Get(int productId)
        {
            string? nextToken = null;
            var secrets = new List<SecretListEntry>();
            var request = new ListSecretsRequest
            {
                MaxResults = 100,
                Filters =
                [
                    new Filter
                    {
                        Key = "tag-key",
                        Values = new List<string> { "orbit:product:id" },
                    },
                    new Filter
                    {
                        Key = "tag-value",
                        Values = new List<string> { productId.ToString() },
                    },
                ],
            };
            do
            {
                request.NextToken = nextToken;
                var response = await client.ListSecretsAsync(request);
                secrets.AddRange(response.SecretList);
                nextToken = response.NextToken;
            } while (!string.IsNullOrEmpty(nextToken));
            return secrets.Where(entry => entry.Name.StartsWith(configuration.RadarEnvironment)).Select(Parse);
        }

        /// <summary>
        /// Serializes a JenkinsCredentialModel (used by radar) to a JenkinsCredential (used by aws)
        /// </summary>
        /// <param name="model">The model to serialize</param>
        /// <returns>The serialized model</returns>
        private JenkinsCredential Serialize(JenkinsCredentialModel model)
        {
            if (string.IsNullOrEmpty(model.Description))
            {
                model.Description = $"Credential '{model.Id}' for product id '{model.ProductId}'.";
            }
            var credential = new JenkinsCredential
            {
                Name = $"{configuration.RadarEnvironment}/{model.ProductId}/{model.Id}",
                Description = model.Description,
                SecretString = model.Secret,
            };
            credential.AddTag("orbit:product:id", model.ProductId.ToString());
            if (model.Type == "usernamePassword")
            {
                credential.AddTag("jenkins:credentials:type", "usernamePassword");
                credential.AddTag("jenkins:credentials:username", model.Username);
            }
            else if (model.Type == "sshUserPrivateKey")
            {
                credential.AddTag("jenkins:credentials:type", "sshUserPrivateKey");
                credential.AddTag("jenkins:credentials:username", model.Username);
            }
            else if (model.Type == "string")
            {
                credential.AddTag("jenkins:credentials:type", "string");
            }
            return credential;
        }

        /// <summary>
        /// Parses a JenkinsCredential (used by aws) to a JenkinsCredentialModel (used by radar)
        /// </summary>
        /// <param name="entry">The model to parse</param>
        /// <returns>The parsed model</returns>
        private JenkinsCredentialModel Parse(SecretListEntry entry)
        {
            var type = entry.Tags.Where(t => t.Key == "jenkins:credentials:type").Select(t => t.Value).Single();
            var username = entry.Tags.Where(t => t.Key == "jenkins:credentials:username").Select(t => t.Value).SingleOrDefault();
            var parts = entry.Name.Split('/');
            return new JenkinsCredentialModel
            {
                Id = parts[2],
                Type = type,
                Description = entry.Description,
                ProductId = int.Parse(parts[1]),
                Username = username,
                Secret = null,
            };
        }
    }
}
