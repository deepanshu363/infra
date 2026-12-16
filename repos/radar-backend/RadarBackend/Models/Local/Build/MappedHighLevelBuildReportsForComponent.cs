namespace RadarBackend.Models.Local.Build
{
    public class MappedHighLevelBuildReportsForComponent
    {
        public string Number { get; set; }
        public string ComponentVersion { get; set; }
        public string Branch { get; set; }
        public string JobName { get; set; }
        public string Type { get; set; }
        public DateTime Created { get; set; }
        public string Milestone { get; set; }
        public string Status { get; set; }
        public int? CoverityDefects { get; set; }
        public int? VerdirFailures { get; set; }
        public string TestResult { get; set; }
        public string InteropResult { get; set; }
        public int? CoverageScans { get; set; }
        public int? ProtexScans { get; set; }
        public int? QwietAiScans { get; set; }
    }
}
