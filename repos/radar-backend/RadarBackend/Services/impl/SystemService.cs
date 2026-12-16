using RadarBackend.Models.Entities;
using RadarBackend.Repositories;

namespace RadarBackend.Services.impl
{
    public class SystemService(ISystemRepository _systemRepository) : ISystemService
    {
        /// <summary>
        /// Get enumerates by domain id
        /// </summary>
        /// <param name="domainId">The domain id</param>
        /// <returns>List of Enumerates</returns>
        public IEnumerable<Enumerate> GetEnumeratesByDomain(int domainId)
        {
            return _systemRepository.GetEnumeratesByDomain(domainId);
        }
    }
}
