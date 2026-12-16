using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Jenkins;

namespace RadarBackend.Libraries.impl.JobConfig.Traits
{
    /// <summary>
    /// The origin pull request trait specifies whether the job should
    /// build pull requests from the origin repository
    /// </summary>
    public class OriginPullRequestTrait : IJobConfigTrait
    {
        /// <summary>
        /// Applies the trait to the tokens
        /// </summary>
        /// <param name="tokens">Replacement tokens</param>
        /// <param name="path">The Jenkins job information</param>
        /// <param name="instance">The Github instance</param>
        public void Apply(JenkinsJobTokens tokens, JenkinsPath path, GithubInstance instance)
        {
            tokens.OriginPullRequestDiscoveryTrait = string.Empty;
            var strategy = 0;
            if (path.BuildOriginPRHead && path.BuildOriginPRMerge)
            {
                strategy = 3;
            }
            else if (path.BuildOriginPRHead)
            {
                strategy = 2;
            }
            else if (path.BuildOriginPRMerge)
            {
                strategy = 1;
            }
            if (strategy > 0)
            {
                tokens.OriginPullRequestDiscoveryTrait =
                    @$"
                    <org.jenkinsci.plugins.github__branch__source.OriginPullRequestDiscoveryTrait>
	                    <strategyId>{strategy}</strategyId>
                    </org.jenkinsci.plugins.github__branch__source.OriginPullRequestDiscoveryTrait>
                ";
            }
        }
    }
}
