using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Jenkins;

namespace RadarBackend.Libraries
{
    /// <summary>
    /// Helper for building the XML configuration for Jenkins job creation
    /// </summary>
    public interface IJobConfigHelper
    {
        public string LoadXml(JenkinsPath path);
        public JenkinsJobTokens GetTokens(JenkinsPath path, GithubInstance instance);
        public void ApplyTraits(IEnumerable<IJobConfigTrait> traits, JenkinsJobTokens tokens, JenkinsPath path, GithubInstance instance);
        public string ReplaceTokens(string xml, JenkinsJobTokens tokens);
    }
}
