using RadarBackend.Models.Entities;

namespace RadarBackend.Repositories
{
    public interface IGithubInstanceRepository
    {
        IEnumerable<GithubInstance> GetAll();
        GithubInstance? Get(int id);
        GithubInstance? Get(string name);
    }
}
