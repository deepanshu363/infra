using RadarBackend.Exceptions.impl;
using RadarBackend.Libraries.impl.JobConfig.Traits;
using RadarBackend.Models.Local.Jenkins;

namespace RadarTests.Libraries.JobConfig.Traits
{
    [TestFixture]
    public class DiscoveryTraitTest
    {
        [Test]
        public void ShouldApplyGitBranchesDiscovery()
        {
            var trait = new DiscoveryTrait();
            var tokens = new JenkinsJobTokens();
            var path = new JenkinsPath { ScmProvider = "git", ScmDiscovery = "branches" };
            trait.Apply(tokens, path, null);
            Assert.IsEmpty(tokens.TagDiscoveryTrait);
            StringAssert.Contains("BranchDiscoveryTrait", tokens.BranchDiscoveryTrait);
            StringAssert.DoesNotContain("github", tokens.BranchDiscoveryTrait);
        }

        [Test]
        public void ShouldApplyGitTagsDiscovery()
        {
            var trait = new DiscoveryTrait();
            var tokens = new JenkinsJobTokens();
            var path = new JenkinsPath { ScmProvider = "git", ScmDiscovery = "tags" };
            trait.Apply(tokens, path, null);
            StringAssert.Contains("TagDiscoveryTrait", tokens.TagDiscoveryTrait);
            Assert.IsEmpty(tokens.BranchDiscoveryTrait);
            StringAssert.DoesNotContain("github", tokens.BranchDiscoveryTrait);
        }

        [Test]
        public void ShouldApplyGitBothDiscovery()
        {
            var trait = new DiscoveryTrait();
            var tokens = new JenkinsJobTokens();
            var path = new JenkinsPath { ScmProvider = "git", ScmDiscovery = "both" };
            trait.Apply(tokens, path, null);
            StringAssert.Contains("TagDiscoveryTrait", tokens.TagDiscoveryTrait);
            StringAssert.DoesNotContain("github", tokens.TagDiscoveryTrait);
            StringAssert.Contains("BranchDiscoveryTrait", tokens.BranchDiscoveryTrait);
            StringAssert.DoesNotContain("github", tokens.BranchDiscoveryTrait);
        }

        [Test]
        public void ShouldApplyGithubBranchesDiscovery()
        {
            var trait = new DiscoveryTrait();
            var tokens = new JenkinsJobTokens();
            var path = new JenkinsPath { ScmProvider = "github", ScmDiscovery = "branches" };
            trait.Apply(tokens, path, null);
            Assert.IsEmpty(tokens.TagDiscoveryTrait);
            StringAssert.Contains("BranchDiscoveryTrait", tokens.BranchDiscoveryTrait);
            StringAssert.Contains("github", tokens.BranchDiscoveryTrait);
        }

        [Test]
        public void ShouldApplyGithubTagsDiscovery()
        {
            var trait = new DiscoveryTrait();
            var tokens = new JenkinsJobTokens();
            var path = new JenkinsPath { ScmProvider = "github", ScmDiscovery = "tags" };
            trait.Apply(tokens, path, null);
            StringAssert.Contains("TagDiscoveryTrait", tokens.TagDiscoveryTrait);
            Assert.IsEmpty(tokens.BranchDiscoveryTrait);
            StringAssert.Contains("github", tokens.TagDiscoveryTrait);
        }

        [Test]
        public void ShouldApplyGithubBothDiscovery()
        {
            var trait = new DiscoveryTrait();
            var tokens = new JenkinsJobTokens();
            var path = new JenkinsPath { ScmProvider = "github", ScmDiscovery = "both" };
            trait.Apply(tokens, path, null);
            StringAssert.Contains("TagDiscoveryTrait", tokens.TagDiscoveryTrait);
            StringAssert.Contains("BranchDiscoveryTrait", tokens.BranchDiscoveryTrait);
            StringAssert.Contains("github", tokens.TagDiscoveryTrait);
            StringAssert.Contains("github", tokens.BranchDiscoveryTrait);
        }

        [Test]
        public void ShouldThrow()
        {
            var trait = new DiscoveryTrait();
            var tokens = new JenkinsJobTokens();
            var path = new JenkinsPath { ScmProvider = "git", ScmDiscovery = "INVALID" };
            var ex = Assert.Throws<BadRequestException>(() => trait.Apply(tokens, path, null));
            Assert.AreEqual("Invalid value 'INVALID' for scm discovery option.", ex.Message);
        }
    }
}
