using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Jenkins;

namespace RadarBackend.Libraries.impl.JobConfig.Traits
{
    /// <summary>
    /// The fork pull request trait specifies whether the job should
    /// build pull requests from forked repositories
    /// </summary>
    public class ForkPullRequestTrait : IJobConfigTrait
    {
        /// <summary>
        /// Applies the trait to the tokens
        /// </summary>
        /// <param name="tokens">Replacement tokens</param>
        /// <param name="path">The Jenkins job information</param>
        /// <param name="instance">The Github instance</param>
        public void Apply(JenkinsJobTokens tokens, JenkinsPath path, GithubInstance instance)
        {
            var strategy = 0;
            if (path.BuildForkPRHead && path.BuildForkPRMerge)
            {
                strategy = 3;
            }
            else if (path.BuildForkPRHead)
            {
                strategy = 2;
            }
            else if (path.BuildForkPRMerge)
            {
                strategy = 1;
            }
            if (strategy > 0)
            {
                var trust = GetForkTrustValue(path.BuildForkTrust);
                tokens.ForkPullRequestDiscoveryTrait =
                    @$"
                    <org.jenkinsci.plugins.github__branch__source.ForkPullRequestDiscoveryTrait>
	                    <strategyId>{strategy}</strategyId>
	                    <trust class=""org.jenkinsci.plugins.github_branch_source.ForkPullRequestDiscoveryTrait${trust}""/>
                    </org.jenkinsci.plugins.github__branch__source.ForkPullRequestDiscoveryTrait>
                ";
            }
            else
            {
                tokens.ForkPullRequestDiscoveryTrait = string.Empty;
            }
        }

        /// <summary>
        /// Validates the radar value for the fork trust option
        /// and returns the corresponding Jenkins fork trust value
        /// </summary>
        /// <param name="value">The radar value</param>
        /// <returns>The jenkins value</returns>
        public string GetForkTrustValue(string value)
        {
            var validValues = new List<string> { "contributors", "permission", "nobody", "everyone" };
            if (!validValues.Contains(value.ToLower()))
            {
                throw new ArgumentOutOfRangeException(
                    "value",
                    $"Invalid fork trust '{value}' specified when creating build system job. Valid values are: {string.Join(", ", validValues)}."
                );
            }
            else
            {
                value = value.Substring(0, 1).ToUpper() + value.Substring(1).ToLower();
                return $"Trust{value}";
            }
        }
    }
}
