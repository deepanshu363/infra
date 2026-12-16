using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Jenkins;

namespace RadarBackend.Libraries
{
    public interface IJobConfigTrait
    {
        void Apply(JenkinsJobTokens tokens, JenkinsPath path, GithubInstance instance);
    }
}
