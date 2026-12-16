using RadarBackend.Models.Local.Credential;
using RadarBackend.Models.Output.Credential;

namespace RadarBackend.Services
{
    public interface ICredentialConfigService
    {
        Task<IEnumerable<CredentialDto>> Get(int productId);
        Task<CredentialDto> Create(JenkinsCredentialModel model);
        Task<CredentialDto> Update(JenkinsCredentialModel model);
        Task<CredentialDto>? Delete(JenkinsCredentialModel model);
    }
}
