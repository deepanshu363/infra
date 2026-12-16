using Microsoft.EntityFrameworkCore;
using RadarBackend.Data;
using RadarBackend.Models.Entities;

namespace RadarBackend.Repositories.impl
{
    public class CredentialConfigRepository(BaseContext context) : ICredentialConfigRepository
    {
        /// <summary>
        /// Gets configured Jenkins credentials
        /// </summary>
        /// <returns>A list of Jenkins credential configuration</returns>
        public IEnumerable<CredentialConfig> Get()
        {
            return context.CredentialConfigs.AsNoTracking().Where(c => c.Active).ToList();
        }

        /// <summary>
        /// Get one configured Jenkins credential
        /// </summary>
        /// <param name="id">The id of the credential</param>
        /// <returns>A Jenkins credential configuration</returns>
        public CredentialConfig? Get(string id)
        {
            return context.CredentialConfigs.AsNoTracking().SingleOrDefault(c => c.Id == id && c.Active);
        }
    }
}
