using RadarBackend.Aws;
using RadarBackend.Exceptions.impl;
using RadarBackend.Models.Local.Credential;
using RadarBackend.Models.Output.Credential;
using RadarBackend.Repositories;

namespace RadarBackend.Services.impl
{
    public class CredentialConfigService(
        IAwsSecretService awsSecretService,
        ICredentialConfigRepository credentialConfigRepository,
        IProductService productService
    ) : ICredentialConfigService
    {
        /// <summary>
        /// Gets configured Jenkins credentials
        /// </summary>
        /// <param name="productId">The product id</param>
        /// <returns>A list of Jenkins Credentials</returns>
        public async Task<IEnumerable<CredentialDto>> Get(int productId)
        {
            var creds = await awsSecretService.Get(productId);
            var configs = credentialConfigRepository.Get();
            var custom = creds.Where(c => !configs.Select(config => config.Id).Contains(c.Id)).Select(CredentialDto.Create);
            var result = new List<CredentialDto>(custom);
            // process all pre-configured credentials
            foreach (var config in configs)
            {
                var cred = creds.SingleOrDefault(c => c.Id == config.Id);
                if (cred != null)
                {
                    // credential is available
                    result.Add(CredentialDto.Create(config, cred));
                }
                else
                {
                    // credential not available
                    result.Add(CredentialDto.Create(config));
                }
            }
            return result;
        }

        /// <summary>
        /// Creates a credential
        /// </summary>
        /// <param name="model">The credential domain model</param>
        public async Task<CredentialDto> Create(JenkinsCredentialModel model)
        {
            Validate(model);
            model.Secret = model.Type == "sshUserPrivateKey" && !model.Secret.EndsWith("\n") ? model.Secret + "\n" : model.Secret;
            await awsSecretService.Create(model);
            var config = credentialConfigRepository.Get(model.Id);
            if (config == null)
            {
                return CredentialDto.Create(model);
            }
            else
            {
                return CredentialDto.Create(config, model);
            }
        }

        /// <summary>
        /// Updates a credential
        /// </summary>
        /// <param name="model">The credential domain model</param>
        public async Task<CredentialDto> Update(JenkinsCredentialModel model)
        {
            Validate(model);
            model.Secret = model.Type == "sshUserPrivateKey" && !model.Secret.EndsWith("\n") ? model.Secret + "\n" : model.Secret;
            await awsSecretService.Update(model);
            var config = credentialConfigRepository.Get(model.Id);
            if (config == null)
            {
                return CredentialDto.Create(model);
            }
            else
            {
                return CredentialDto.Create(config, model);
            }
        }

        /// <summary>
        /// Deletes a credential
        /// </summary>
        /// <param name="model">The credential domain model</param>
        public async Task<CredentialDto>? Delete(JenkinsCredentialModel model)
        {
            Validate(model);
            await awsSecretService.Delete(model);
            var config = credentialConfigRepository.Get(model.Id);
            if (config == null)
            {
                return null;
            }
            else
            {
                return CredentialDto.Create(config);
            }
        }

        /// <summary>
        /// Validates a jenkins credential model
        /// </summary>
        /// <param name="model">The model to validate</param>
        private void Validate(JenkinsCredentialModel model)
        {
            if (productService.GetProductById(model.ProductId) == null)
            {
                throw new NotFoundException($"Product with id '{model.ProductId}' not found.");
            }
            var config = credentialConfigRepository.Get(model.Id);
            if (config != null && config.Type != model.Type)
            {
                throw new BadRequestException(
                    $"Invalid credential type for id '{model.Id}'. Expected '{config.Type}' but received '{model.Type}'."
                );
            }
            if (model.Type == "usernamePassword" || model.Type == "sshUserPrivateKey")
            {
                if (string.IsNullOrEmpty(model.Username))
                {
                    throw new BadRequestException($"Missing username for credential with id '{model.Id}'.");
                }
            }
            else if (model.Type != "string")
            {
                throw new BadRequestException($"Invalid credential type '{model.Type}'.");
            }
        }
    }
}
