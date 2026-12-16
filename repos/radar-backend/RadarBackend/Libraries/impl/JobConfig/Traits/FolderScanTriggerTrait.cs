using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Jenkins;

namespace RadarBackend.Libraries.impl.JobConfig.Traits
{
    /// <summary>
    /// The folder scan trigger trait specifies the default polling frequency
    /// for multibranch and github pipeline jobs
    /// </summary>
    public class FolderScanTriggerTrait : IJobConfigTrait
    {
        /// <summary>
        /// Applies the trait to the tokens
        /// </summary>
        /// <param name="tokens">Replacement tokens</param>
        /// <param name="path">The Jenkins job information</param>
        /// <param name="instance">The Github instance</param>
        public void Apply(JenkinsJobTokens tokens, JenkinsPath path, GithubInstance instance)
        {
            ValidatePollingFrequency(instance.PollingIntervalMinutes);
            var crontab = ToCrontab(instance.PollingIntervalMinutes);
            var millis = $"{instance.PollingIntervalMinutes * 60}000";
            var triggers =
                @$"
                <triggers>
                    <com.cloudbees.hudson.plugins.folder.computed.PeriodicFolderTrigger>
                        <spec>{crontab}</spec>
                        <interval>{millis}</interval>
                    </com.cloudbees.hudson.plugins.folder.computed.PeriodicFolderTrigger>
                </triggers>
            ";
            tokens.FolderScanTrigger = triggers;
        }

        /// <summary>
        /// Validates that the polling frequency is supported by Jenkins.
        ///
        /// See also: https://github.com/jenkinsci/cloudbees-folder-plugin/blob/2062bac522b6b4559a4122045a786f562ef4479c/src/main/java/com/cloudbees/hudson/plugins/folder/computed/PeriodicFolderTrigger.java#L231
        /// </summary>
        /// <param name="minutes">The polling frequency in minutes</param>
        public void ValidatePollingFrequency(int minutes)
        {
            var validValues = new List<int>
            {
                1,
                2,
                3,
                5,
                10,
                15,
                20,
                25,
                30,
                60,
                120, // 2h
                240, // 4h
                480, // 8h
                720, // 12h
                1440, // 1d
                2880, // 2d
                10080, // 1w
                20160, // 2w
                40320, // 4w
            };
            if (!validValues.Contains(minutes))
            {
                throw new ArgumentOutOfRangeException(
                    "minutes",
                    $"Invalid polling frequency '{minutes}' specified when creating build system job. Valid values are: {string.Join(", ", validValues)}."
                );
            }
        }

        /// <summary>
        /// Returns the crontab value of the polling interval for GitHub and Multi-branch pipelines.
        ///
        /// See also:  https://github.com/jenkinsci/cloudbees-folder-plugin/blob/2062bac522b6b4559a4122045a786f562ef4479c/src/main/java/com/cloudbees/hudson/plugins/folder/computed/PeriodicFolderTrigger.java#L78
        /// </summary>
        /// <param name="minutes">The polling frequency in minutes</param>
        /// <returns>crontab string</returns>
        public string ToCrontab(int minutes)
        {
            if (minutes <= 5)
            {
                return "* * * * *";
            }
            else if (minutes <= 30)
            {
                return "H/5 * * * *";
            }
            else if (minutes <= 60)
            {
                return "H/15 * * * *";
            }
            else if (minutes <= 480) // 8 hours
            {
                return "H/30 * * * *";
            }
            else if (minutes <= 1440) // 24 hours
            {
                return "H H/4 * * *";
            }
            else if (minutes <= 2880) // 48 hours
            {
                return "H H/12 * * *";
            }
            else
            {
                return "H H * * *";
            }
        }
    }
}
