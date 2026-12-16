using RadarBackend.Models.Entities;

namespace RadarBackend.Repositories
{
    public interface ICredentialConfigRepository
    {
        IEnumerable<CredentialConfig> Get();
        CredentialConfig? Get(string id);
    }
}
