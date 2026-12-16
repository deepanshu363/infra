using RadarBackend.Models.Entities;

namespace RadarBackend.Libraries
{
    public interface ILdapConnectionWrapper
    {
        ISearchResponseWrapper Authenticate(Ldapconfig ldapConfig, string username, string password);
    }
}
