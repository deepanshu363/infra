using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Output.Build
{
    /// <summary>
    /// Used to link to the next or previous builds.
    /// </summary>
    public class BuildLinkDto
    {
        public string Branch { get; set; }
        public string BuildNumber { get; set; }

        public static BuildLinkDto Create(BuildRecord record)
        {
            if (record == null)
            {
                return null;
            }
            var buildNumber = record.BuildNumber.ToString();
            if (record.PackageNumber != null)
            {
                buildNumber += "." + record.PackageNumber.ToString();
            }
            return new BuildLinkDto { Branch = record.Branch, BuildNumber = buildNumber };
        }
    }
}
