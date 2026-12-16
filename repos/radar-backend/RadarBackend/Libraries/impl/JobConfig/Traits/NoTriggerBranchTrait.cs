using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Jenkins;

namespace RadarBackend.Libraries.impl.JobConfig.Traits
{
    /// <summary>
    /// The no trigger branch trait specifies for which branches
    /// builds should not be triggered
    /// </summary>
    public class NoTriggerBranchTrait : IJobConfigTrait
    {
        /// <summary>
        /// Applies the trait to the tokens
        /// </summary>
        /// <param name="tokens">Replacement tokens</param>
        /// <param name="path">The Jenkins job information</param>
        /// <param name="instance">The Github instance</param>
        public void Apply(JenkinsJobTokens tokens, JenkinsPath path, GithubInstance instance)
        {
            tokens.NoScmTriggerBranch = string.Empty;
            if (!string.IsNullOrEmpty(path.NoScmTriggerBranch))
            {
                tokens.NoScmTriggerBranch =
                    @$"
                    <strategy class=""jenkins.branch.NamedExceptionsBranchPropertyStrategy"">
                        <defaultProperties class=""empty-list""/>
                        <namedExceptions class=""java.util.Arrays$ArrayList"">
                            <a class=""jenkins.branch.NamedExceptionsBranchPropertyStrategy$Named-array"">
                                <jenkins.branch.NamedExceptionsBranchPropertyStrategy_-Named>
                                <props class=""java.util.Arrays$ArrayList"">
                                    <a class=""jenkins.branch.BranchProperty-array"">
                                        <jenkins.branch.NoTriggerBranchProperty/>
                                    </a>
                                </props>
                                <name>{path.NoScmTriggerBranch}</name>
                                </jenkins.branch.NamedExceptionsBranchPropertyStrategy_-Named>
                            </a>
                        </namedExceptions>
                    </strategy>
                ";
            }
        }
    }
}
