using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Jenkins;

namespace RadarBackend.Libraries
{
    /// <summary>
    /// Builds the XML configuration for Jenkins job creation
    /// </summary>
    public interface IJobConfigBuilder
    {
        string Build(JenkinsPath path, GithubInstance instance);
    }
}
