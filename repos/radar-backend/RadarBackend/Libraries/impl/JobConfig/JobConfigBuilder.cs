using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Jenkins;

namespace RadarBackend.Libraries.impl.JobConfig
{
    /// <summary>
    /// Builds the XML configuration for Jenkins job creation
    /// </summary>
    public class JobConfigBuilder(IJobConfigHelper helper, IJobConfigTraits traits) : IJobConfigBuilder
    {
        /// <summary>
        /// Builds the XML configuration for Jenkins job creation
        /// </summary>
        /// <param name="path">The Jenkins job information</param>
        /// <param name="instance">The GitHub instance information</param>
        /// <returns>The XML configuration for Jenkins job creation</returns>
        public string Build(JenkinsPath path, GithubInstance instance)
        {
            var xml = helper.LoadXml(path);
            var tokens = helper.GetTokens(path, instance);
            helper.ApplyTraits(traits.Get(), tokens, path, instance);
            return helper.ReplaceTokens(xml, tokens);
        }
    }
}
