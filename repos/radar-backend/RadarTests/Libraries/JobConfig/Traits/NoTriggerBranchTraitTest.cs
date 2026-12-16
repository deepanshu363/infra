using RadarBackend.Libraries.impl.JobConfig.Traits;
using RadarBackend.Models.Local.Jenkins;

namespace RadarTests.Libraries.JobConfig.Traits
{
    public class NoTriggerBranchTraitTest
    {
        [Test]
        public void ShouldSetEmptyString()
        {
            var trait = new NoTriggerBranchTrait();
            var tokens = new JenkinsJobTokens();
            var path = new JenkinsPath { NoScmTriggerBranch = null };
            trait.Apply(tokens, path, null);
            Assert.IsEmpty(tokens.NoScmTriggerBranch);
        }

        [Test]
        public void ShouldApplyTrait()
        {
            var trait = new NoTriggerBranchTrait();
            var tokens = new JenkinsJobTokens();
            var path = new JenkinsPath { NoScmTriggerBranch = "MOCK_BRANCH" };
            trait.Apply(tokens, path, null);
            StringAssert.Contains("NoTriggerBranchProperty", tokens.NoScmTriggerBranch);
            StringAssert.Contains("<name>MOCK_BRANCH</name>", tokens.NoScmTriggerBranch);
        }
    }
}
