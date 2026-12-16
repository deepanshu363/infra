using System.Collections;
using RadarBackend.Libraries.impl.JobConfig.Traits;
using RadarBackend.Models.Local.Jenkins;

namespace RadarTests.Libraries.JobConfig.Traits
{
    [TestFixture]
    public class ForkPullRequestTraitTest
    {
        [Test]
        public void ShouldBeEmpty()
        {
            var tokens = new JenkinsJobTokens { };
            var path = new JenkinsPath { BuildForkPRHead = false, BuildForkPRMerge = false };
            var trait = new ForkPullRequestTrait();
            trait.Apply(tokens, path, null);
            Assert.IsEmpty(tokens.ForkPullRequestDiscoveryTrait);
        }

        [Test, TestCaseSource(typeof(ForkPullRequestTestCases))]
        public void ShouldApplyTrait(
            bool buildForkPRHead,
            bool buildForkPRMerge,
            string buildForkTrust,
            string expectedStrategy,
            string expectedTrust
        )
        {
            var tokens = new JenkinsJobTokens { };
            var path = new JenkinsPath
            {
                BuildForkPRHead = buildForkPRHead,
                BuildForkPRMerge = buildForkPRMerge,
                BuildForkTrust = buildForkTrust,
            };
            var trait = new ForkPullRequestTrait();
            trait.Apply(tokens, path, null);
            StringAssert.Contains(expectedStrategy, tokens.ForkPullRequestDiscoveryTrait);
            StringAssert.Contains(expectedTrust, tokens.ForkPullRequestDiscoveryTrait);
        }

        [Test]
        public void ShouldThrow()
        {
            var tokens = new JenkinsJobTokens { };
            var path = new JenkinsPath
            {
                BuildForkPRHead = true,
                BuildForkPRMerge = true,
                BuildForkTrust = "INVALID",
            };
            var trait = new ForkPullRequestTrait();
            var ex = Assert.Throws<ArgumentOutOfRangeException>(() => trait.Apply(tokens, path, null));
            Assert.AreEqual(
                "Invalid fork trust 'INVALID' specified when creating build system job. "
                    + "Valid values are: contributors, permission, nobody, everyone. "
                    + "(Parameter 'value')",
                ex.Message
            );
        }

        private class ForkPullRequestTestCases : IEnumerable
        {
            public IEnumerator GetEnumerator()
            {
                yield return new object[]
                {
                    false,
                    true,
                    "Contributors",
                    "<strategyId>1</strategyId>",
                    "ForkPullRequestDiscoveryTrait$TrustContributors",
                };
                yield return new object[]
                {
                    true,
                    false,
                    "Contributors",
                    "<strategyId>2</strategyId>",
                    "ForkPullRequestDiscoveryTrait$TrustContributors",
                };
                yield return new object[]
                {
                    true,
                    true,
                    "Contributors",
                    "<strategyId>3</strategyId>",
                    "ForkPullRequestDiscoveryTrait$TrustContributors",
                };

                yield return new object[]
                {
                    false,
                    true,
                    "Permission",
                    "<strategyId>1</strategyId>",
                    "ForkPullRequestDiscoveryTrait$TrustPermission",
                };
                yield return new object[]
                {
                    true,
                    false,
                    "Permission",
                    "<strategyId>2</strategyId>",
                    "ForkPullRequestDiscoveryTrait$TrustPermission",
                };
                yield return new object[]
                {
                    true,
                    true,
                    "Permission",
                    "<strategyId>3</strategyId>",
                    "ForkPullRequestDiscoveryTrait$TrustPermission",
                };

                yield return new object[]
                {
                    false,
                    true,
                    "Nobody",
                    "<strategyId>1</strategyId>",
                    "ForkPullRequestDiscoveryTrait$TrustNobody",
                };
                yield return new object[]
                {
                    true,
                    false,
                    "Nobody",
                    "<strategyId>2</strategyId>",
                    "ForkPullRequestDiscoveryTrait$TrustNobody",
                };
                yield return new object[]
                {
                    true,
                    true,
                    "Nobody",
                    "<strategyId>3</strategyId>",
                    "ForkPullRequestDiscoveryTrait$TrustNobody",
                };

                yield return new object[]
                {
                    false,
                    true,
                    "Everyone",
                    "<strategyId>1</strategyId>",
                    "ForkPullRequestDiscoveryTrait$TrustEveryone",
                };
                yield return new object[]
                {
                    true,
                    false,
                    "Everyone",
                    "<strategyId>2</strategyId>",
                    "ForkPullRequestDiscoveryTrait$TrustEveryone",
                };
                yield return new object[]
                {
                    true,
                    true,
                    "Everyone",
                    "<strategyId>3</strategyId>",
                    "ForkPullRequestDiscoveryTrait$TrustEveryone",
                };
            }
        }
    }
}
