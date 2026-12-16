using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Jenkins;

namespace RadarBackend.Libraries.impl.JobConfig.Traits
{
    /// <summary>
    /// The skip initial build trait specifies whether a build
    /// should be scheduled or not when a branch is indexed for the first time.
    /// </summary>
    public class BranchBuildStrategyTrait : IJobConfigTrait
    {
        /// <summary>
        /// Applies the trait to the tokens
        /// </summary>
        /// <param name="tokens">Replacement tokens</param>
        /// <param name="path">The Jenkins job information</param>
        /// <param name="instance">The Github instance</param>
        public void Apply(JenkinsJobTokens tokens, JenkinsPath path, GithubInstance instance)
        {
            tokens.BranchBuildStrategy = string.Empty;
            if (path.BranchBuildStrategy == "SkipInitialBuildOnFirstBranchIndexing")
            {
                tokens.BranchBuildStrategy =
                    @"
                    <buildStrategies>
                        <jenkins.branch.buildstrategies.basic.SkipInitialBuildOnFirstBranchIndexing />
                    </buildStrategies>
                ";
            }
            else if (path.BranchBuildStrategy == "SkipInitialBuildWhenGithubChecksAreSuccessful")
            {
                tokens.BranchBuildStrategy =
                    @"
                    <buildStrategies>
                        <jenkins.branch.buildstrategies.github.SkipInitialBuildWhenGithubChecksAreSuccessful />
                    </buildStrategies>
                ";
            }
            else
            {
                // By default Jenkins will build only branches and pull requests.
                // Let's explicitly specify that tags should also be built.
                tokens.BranchBuildStrategy =
                    @"
                    <buildStrategies>
                        <jenkins.branch.buildstrategies.basic.AnyBranchBuildStrategyImpl>
                            <strategies>
                                <jenkins.branch.buildstrategies.basic.BranchBuildStrategyImpl />
                                <jenkins.branch.buildstrategies.basic.ChangeRequestBuildStrategyImpl>
                                    <ignoreTargetOnlyChanges>false</ignoreTargetOnlyChanges>
                                    <ignoreUntrustedChanges>false</ignoreUntrustedChanges>
                                </jenkins.branch.buildstrategies.basic.ChangeRequestBuildStrategyImpl>
                                <jenkins.branch.buildstrategies.basic.TagBuildStrategyImpl>
                                    <atLeastMillis>-1</atLeastMillis>
                                    <atMostMillis>-1</atMostMillis>
                                </jenkins.branch.buildstrategies.basic.TagBuildStrategyImpl>
                            </strategies>
                        </jenkins.branch.buildstrategies.basic.AnyBranchBuildStrategyImpl>
                    </buildStrategies>
                ";
            }
        }
    }
}
