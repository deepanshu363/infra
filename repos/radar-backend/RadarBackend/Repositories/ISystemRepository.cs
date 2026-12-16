using RadarBackend.Models.Entities;

namespace RadarBackend.Repositories
{
    public interface ISystemRepository
    {
        bool DoesEnumerateExistByDomainAndText(int domainId, string text);
        Enumerate? GetEnumerateExistByDomainAndText(int domainId, string text);
        IEnumerable<Enumerate> GetEnumeratesByDomain(int domainId);
        bool CheckForValidPlatformValue(string value, int ValidOSPlatformValuesDomain);
    }
}
