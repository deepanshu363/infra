using RadarBackend.Models.Entities;
using RadarBackend.Models.Output.Github;

namespace RadarBackend.Services
{
    public interface IGithubInstanceService
    {
        IEnumerable<GithubInstanceDto> GetAll();
        GithubInstance? Get(int id);
        GithubInstance? Get(string name);
    }
}
