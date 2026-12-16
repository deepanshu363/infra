using System.Reflection;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Jenkins;

namespace RadarBackend.Libraries.impl.JobConfig
{
    /// <summary>
    /// Helper for building the XML configuration for Jenkins job creation
    /// </summary>
    public class JobConfigHelper(IFileUtils fileUtils) : IJobConfigHelper
    {
        /// <summary>
        /// Loads the appropriate XML template based on the type of Jenkins job
        /// </summary>
        /// <param name="path">The Jenkins job information</param>
        /// <returns>The XML template</returns>
        public string LoadXml(JenkinsPath path)
        {
            string xml;
            if (path.ScmProvider.ToLower().Equals("github"))
            {
                // GitHub type job
                xml = fileUtils.ReadFile("Launchpad/github_mb_pipeline.xml");
            }
            else if (path.Type.ToLower().Equals("pipeline"))
            {
                // Git pipeline type job
                xml = fileUtils.ReadFile("Launchpad/git_pipeline.xml");
            }
            else
            {
                // Git MB pipeline type job
                xml = fileUtils.ReadFile("Launchpad/git_mb_pipeline.xml");
            }
            return xml;
        }

        /// <summary>
        /// Returns the default tokens to be used in the XML job configuration template
        /// </summary>
        /// <param name="path">The Jenkins job information</param>
        /// <param name="instance">The Github instance</param>
        /// <returns>The default tokens</returns>
        public JenkinsJobTokens GetTokens(JenkinsPath path, GithubInstance instance) =>
            new()
            {
                AuthToken = path.RemoteAuthToken,
                BranchDiscoveryTrait = string.Empty,
                Disabled = (!path.Active).ToString(),
                FolderScanTrigger = string.Empty,
                ForkPullRequestDiscoveryTrait = string.Empty,
                GithubApi = string.Format(instance.Api, instance.Domain),
                NoScmTriggerBranch = string.Empty,
                OriginPullRequestDiscoveryTrait = string.Empty,
                RepositoryName = path.RepoName,
                RepositoryOwner = path.RepoOwner,
                RepositoryUrl = string.Format(instance.CloneUrl, instance.Domain, path.RepoOwner, path.RepoName),
                ScmExcludes = path.ScmExcludes,
                ScmIncludes = path.ScmIncludes,
                ScriptPath = path.ScmScriptPath,
                BranchBuildStrategy = string.Empty,
                SshCredentialId = instance.SshCredentialId,
                TagDiscoveryTrait = string.Empty,
                TokenCredentialId = instance.TokenCredentialId,
            };

        /// <summary>
        /// Applies a collection of traits to the replacement tokens
        /// </summary>
        /// <param name="traits">The traits to apply</param>
        /// <param name="tokens">Replacement tokens</param>
        /// <param name="path">The Jenkins job information</param>
        /// <param name="instance">The Github instance</param>
        public void ApplyTraits(IEnumerable<IJobConfigTrait> traits, JenkinsJobTokens tokens, JenkinsPath path, GithubInstance instance)
        {
            foreach (var trait in traits)
            {
                trait.Apply(tokens, path, instance);
            }
        }

        /// <summary>
        /// Replaces the tokens in the XML template
        /// </summary>
        /// <param name="xml">The XML template</param>
        /// <param name="tokens">The tokens to replace</param>
        /// <returns>The XML configuration with replaced tokens</returns>
        public string ReplaceTokens(string xml, JenkinsJobTokens tokens)
        {
            foreach (var prop in tokens.GetType().GetProperties(BindingFlags.Public | BindingFlags.Instance))
            {
                xml = xml.Replace($"%{prop.Name}%", Convert.ToString(prop.GetValue(tokens)));
            }
            return xml;
        }
    }
}
