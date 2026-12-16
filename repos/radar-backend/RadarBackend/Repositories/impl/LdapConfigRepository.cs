using Microsoft.EntityFrameworkCore;
using RadarBackend.Data;
using RadarBackend.Models.Entities;

namespace RadarBackend.Repositories.impl
{
    public class LdapConfigRepository(BaseContext context) : ILdapConfigRepository
    {
        /// <summary>
        /// Returns all active LDAP Configs ordered by priority
        /// </summary>
        /// <returns>A list of all LDAP Configs</returns>
        public IEnumerable<Ldapconfig> GetLdapConfigs()
        {
            return context
                .Ldapconfigs.AsNoTracking()
                .Include(c => c.LdappropertiesMappings)
                .Where(c => c.Active == 1)
                .OrderBy(c => c.Priority)
                .ToList();
        }
    }
}
