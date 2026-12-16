using RadarBackend.Models.Local.Credential;

namespace RadarBackend.Aws
{
    public interface IAwsSecretService
    {
        Task<IEnumerable<JenkinsCredentialModel>> Get(int productId);
        Task Create(JenkinsCredentialModel credential);
        Task Update(JenkinsCredentialModel credential);
        Task Delete(JenkinsCredentialModel credential);
    }
}
