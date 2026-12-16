using RadarBackend.Models.Entities;

namespace RadarBackend.Services
{
    public interface ISystemService
    {
        IEnumerable<Enumerate> GetEnumeratesByDomain(int domainId);
    }
}
