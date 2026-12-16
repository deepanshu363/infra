using Microsoft.EntityFrameworkCore;
using RadarBackend.Data;
using RadarBackend.Models.Entities;

namespace RadarBackend.Repositories.impl
{
    public class SystemRepository(BaseContext context) : ISystemRepository
    {
        /// <summary>
        /// Check if enumerate exists by domain id and text
        /// </summary>
        /// <param name="domainId">The domain id</param>
        /// <param name="text">The enumerate text</param>
        /// <returns>True if enumerate exists, else false</returns>
        public bool DoesEnumerateExistByDomainAndText(int domainId, string text)
        {
            return context.Enumerates.AsNoTracking().Any(e => e.DomainId == domainId && e.Text.ToLower() == text.ToLower());
        }

        /// <summary>
        /// Get enumerates by domain id and text
        /// </summary>
        /// <param name="domainId">The domain id</param>
        /// <param name="text">The enumerate text</param>
        /// <returns>Enumerate</returns>
        public Enumerate? GetEnumerateExistByDomainAndText(int domainId, string text)
        {
            return context.Enumerates.AsNoTracking().SingleOrDefault(e => e.DomainId == domainId && e.Text.ToLower() == text.ToLower());
        }

        /// <summary>
        /// Get enumerates by domain id
        /// </summary>
        /// <param name="domainId">The domain id</param>
        /// <returns>List of Enumerates</returns>
        public IEnumerable<Enumerate> GetEnumeratesByDomain(int domainId)
        {
            return context.Enumerates.AsNoTracking().Where(e => e.DomainId == domainId).ToList();
        }

        /// <summary>
        /// Check if an OS Platform is valid
        /// </summary>
        /// <param name="value">OS Platform</param>
        /// <param name="ValidOSPlatformValuesDomain">Domain Id of the allowed values</param>
        /// <returns>True if OS Platform is valid, else false</returns>
        public bool CheckForValidPlatformValue(string value, int ValidOSPlatformValuesDomain)
        {
            return context.Enumerates.AsNoTracking().Any(e => e.DomainId == ValidOSPlatformValuesDomain && e.Text == value.ToLower());
        }
    }
}
