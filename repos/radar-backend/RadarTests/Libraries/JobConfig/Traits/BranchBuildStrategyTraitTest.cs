using RadarBackend.Libraries.impl.JobConfig.Traits;
using RadarBackend.Models.Local.Jenkins;

namespace RadarTests.Libraries.JobConfig.Traits
{
    public class BranchBuildStrategyTraitTest
    {
        [Test]
        public void ShouldApplyDefaultTrait()
        {
            var trait = new BranchBuildStrategyTrait();
            var tokens = new JenkinsJobTokens();
            var path = new JenkinsPath { BranchBuildStrategy = null };
            trait.Apply(tokens, path, null);
            StringAssert.Contains("AnyBranchBuildStrategyImpl", tokens.BranchBuildStrategy);
            StringAssert.Contains("TagBuildStrategyImpl", tokens.BranchBuildStrategy);
            StringAssert.Contains("BranchBuildStrategyImpl", tokens.BranchBuildStrategy);
            StringAssert.Contains("ChangeRequestBuildStrategyImpl", tokens.BranchBuildStrategy);
        }

        [Test]
        public void ShouldApplySkipInitialBuildOnFirstBranchIndexingTrait()
        {
            var trait = new BranchBuildStrategyTrait();
            var tokens = new JenkinsJobTokens();
            var path = new JenkinsPath { BranchBuildStrategy = "SkipInitialBuildOnFirstBranchIndexing" };
            trait.Apply(tokens, path, null);
            StringAssert.Contains("SkipInitialBuildOnFirstBranchIndexing", tokens.BranchBuildStrategy);
        }

        [Test]
        public void ShouldApplySkipInitialBuildWhenGithubChecksAreSuccessfulTrait()
        {
            var trait = new BranchBuildStrategyTrait();
            var tokens = new JenkinsJobTokens();
            var path = new JenkinsPath { BranchBuildStrategy = "SkipInitialBuildWhenGithubChecksAreSuccessful" };
            trait.Apply(tokens, path, null);
            StringAssert.Contains("SkipInitialBuildWhenGithubChecksAreSuccessful", tokens.BranchBuildStrategy);
        }
    }
}
