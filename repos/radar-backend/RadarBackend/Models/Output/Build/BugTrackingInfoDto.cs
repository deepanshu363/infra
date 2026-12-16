using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Output.Build
{
    public class BugTrackingInfoDto
    {
        public string BugTrackingProjectName { get; set; }
        public string BugTrackingProjectVersion { get; set; }
        public string BugTrackingComponents { get; set; }

        public static BugTrackingInfoDto Create(BuildRecord record) =>
            new BugTrackingInfoDto
            {
                BugTrackingProjectName = record.BugTrackingProjectName,
                BugTrackingProjectVersion = record.BugTrackingProjectVersion,
                BugTrackingComponents = record.BugTrackingComponents,
            };
    };
}
