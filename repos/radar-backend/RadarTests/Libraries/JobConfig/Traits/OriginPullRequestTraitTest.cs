using System.Collections;
using RadarBackend.Libraries.impl.JobConfig.Traits;
using RadarBackend.Models.Local.Jenkins;

namespace RadarTests.Libraries.JobConfig.Traits
{
    [TestFixture]
    public class OriginPullRequestTraitTest
    {
        [Test]
        public void ShouldBeEmpty()
        {
            var tokens = new JenkinsJobTokens { };
            var path = new JenkinsPath { BuildForkPRHead = false, BuildForkPRMerge = false };
            var trait = new OriginPullRequestTrait();
            trait.Apply(tokens, path, null);
            Assert.IsEmpty(tokens.OriginPullRequestDiscoveryTrait);
        }

        [Test, TestCaseSource(typeof(OriginPullRequestTestCases))]
        public void ShouldApplyTrait(bool buildForkPRHead, bool buildForkPRMerge, string expectedStrategy)
        {
            var tokens = new JenkinsJobTokens { };
            var path = new JenkinsPath { BuildOriginPRHead = buildForkPRHead, BuildOriginPRMerge = buildForkPRMerge };
            var trait = new OriginPullRequestTrait();
            trait.Apply(tokens, path, null);
            StringAssert.Contains(expectedStrategy, tokens.OriginPullRequestDiscoveryTrait);
        }

        private class OriginPullRequestTestCases : IEnumerable
        {
            public IEnumerator GetEnumerator()
            {
                yield return new object[] { false, true, "<strategyId>1</strategyId>" };
                yield return new object[] { true, false, "<strategyId>2</strategyId>" };
                yield return new object[] { true, true, "<strategyId>3</strategyId>" };
            }
        }
    }
}
