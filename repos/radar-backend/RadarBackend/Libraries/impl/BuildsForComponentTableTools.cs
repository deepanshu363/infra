using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Build;

namespace RadarBackend.Libraries.impl
{
    public class BuildsForComponentTableTools : TableTools<VHighLevelBuildReportsForComponent, MappedHighLevelBuildReportsForComponent>
    {
        public override MappedHighLevelBuildReportsForComponent Format(VHighLevelBuildReportsForComponent row)
        {
            var intPart = (int)row.Number;
            var buildNumber = intPart.ToString();
            var fractionalPart = (row.Number - intPart);
            if (fractionalPart > 0)
            {
                buildNumber += "." + (int)(fractionalPart * 10000);
            }
            return new MappedHighLevelBuildReportsForComponent
            {
                Number = buildNumber,
                ComponentVersion = row.ComponentVersion,
                Branch = row.Branch,
                JobName = row.JobName,
                Type = row.Type,
                Created = row.Created,
                Milestone = row.Milestone,
                Status = row.Status,
                CoverityDefects = row.CoverityDefects,
                VerdirFailures = row.VerdirFailures,
                TestResult = row.TestResult,
                InteropResult = row.InteropResult,
                CoverageScans = row.CoverageScans,
                ProtexScans = row.ProtexScans,
                QwietAiScans = row.QwietAiScans,
            };
        }

        public override string DefaultSortColumn()
        {
            return "Created";
        }
    }
}
