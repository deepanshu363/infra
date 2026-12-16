using System.Collections;
using RadarBackend.Libraries.impl.JobConfig.Traits;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Jenkins;

namespace RadarTests.Libraries.JobConfig.Traits
{
    public class FolderScanTriggerTraitTest
    {
        [Test, TestCaseSource(typeof(FolderScanTestCases))]
        public void ShouldApplyTrait(int minutes, string interval, string spec)
        {
            var trait = new FolderScanTriggerTrait();
            var tokens = new JenkinsJobTokens();
            var instance = new GithubInstance { PollingIntervalMinutes = minutes };
            trait.Apply(tokens, null, instance);
            StringAssert.Contains(interval, tokens.FolderScanTrigger);
            StringAssert.Contains(spec, tokens.FolderScanTrigger);
        }

        [Test]
        public void ShouldThrow()
        {
            var trait = new FolderScanTriggerTrait();
            var tokens = new JenkinsJobTokens();
            var instance = new GithubInstance { PollingIntervalMinutes = 123 };
            var ex = Assert.Throws<ArgumentOutOfRangeException>(() => trait.Apply(tokens, null, instance));
            Assert.AreEqual(
                "Invalid polling frequency '123' specified when creating build system job. "
                    + "Valid values are: 1, 2, 3, 5, 10, 15, 20, 25, 30, 60, 120, 240, 480, 720, 1440, 2880, 10080, 20160, 40320. "
                    + "(Parameter 'minutes')",
                ex.Message
            );
        }

        private class FolderScanTestCases : IEnumerable
        {
            public IEnumerator GetEnumerator()
            {
                yield return new object[] { 5, "<interval>300000</interval>", "<spec>* * * * *</spec>" };
                yield return new object[] { 30, "<interval>1800000</interval>", "<spec>H/5 * * * *</spec>" };
                yield return new object[] { 60, "<interval>3600000</interval>", "<spec>H/15 * * * *</spec>" };
                yield return new object[] { 480, "<interval>28800000</interval>", "<spec>H/30 * * * *</spec>" };
                yield return new object[] { 1440, "<interval>86400000</interval>", "<spec>H H/4 * * *</spec>" };
                yield return new object[] { 2880, "<interval>172800000</interval>", "<spec>H H/12 * * *</spec>" };
                yield return new object[] { 10080, "<interval>604800000</interval>", "<spec>H H * * *</spec>" };
            }
        }
    }
}
