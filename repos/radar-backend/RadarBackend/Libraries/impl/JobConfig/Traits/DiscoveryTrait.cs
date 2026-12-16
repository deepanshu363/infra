using RadarBackend.Exceptions.impl;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Jenkins;

namespace RadarBackend.Libraries.impl.JobConfig.Traits
{
    /// <summary>
    /// The discovery trait specifies whether the Jenkins job should disover branches, tags or both.
    /// </summary>
    public class DiscoveryTrait : IJobConfigTrait
    {
        /// <summary>
        /// Applies the trait to the tokens
        /// </summary>
        /// <param name="tokens">Replacement tokens</param>
        /// <param name="path">The Jenkins job information</param>
        /// <param name="instance">The Github instance</param>
        public void Apply(JenkinsJobTokens tokens, JenkinsPath path, GithubInstance instance)
        {
            string branchDiscoveryTrait,
                tagDiscoveryTrait;
            if (path.ScmProvider.ToLower().Equals("github"))
            {
                branchDiscoveryTrait = "<org.jenkinsci.plugins.github__branch_source.BranchDiscoveryTrait>";
                branchDiscoveryTrait += "<strategyId>3</strategyId>";
                branchDiscoveryTrait += "</org.jenkinsci.plugins.github__branch_source.BranchDiscoveryTrait>";
                tagDiscoveryTrait = "<org.jenkinsci.plugins.github__branch_source.TagDiscoveryTrait />";
            }
            else
            {
                branchDiscoveryTrait = "<jenkins.plugins.git.traits.BranchDiscoveryTrait />";
                tagDiscoveryTrait = "<jenkins.plugins.git.traits.TagDiscoveryTrait />";
            }
            if (path.ScmDiscovery == "branches")
            {
                tokens.BranchDiscoveryTrait = branchDiscoveryTrait;
                tokens.TagDiscoveryTrait = string.Empty;
            }
            else if (path.ScmDiscovery == "tags")
            {
                tokens.BranchDiscoveryTrait = string.Empty;
                tokens.TagDiscoveryTrait = tagDiscoveryTrait;
            }
            else if (path.ScmDiscovery == "both")
            {
                tokens.BranchDiscoveryTrait = branchDiscoveryTrait;
                tokens.TagDiscoveryTrait = tagDiscoveryTrait;
            }
            else
            {
                throw new BadRequestException($"Invalid value '{path.ScmDiscovery}' for scm discovery option.");
            }
        }
    }
}
