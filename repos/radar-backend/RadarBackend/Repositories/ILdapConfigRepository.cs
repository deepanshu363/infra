using RadarBackend.Models.Entities;

namespace RadarBackend.Repositories
{
    public interface ILdapConfigRepository
    {
        IEnumerable<Ldapconfig> GetLdapConfigs();
    }
}
