namespace RadarBackend.Models.Output.Build
{
    public class HighLevelBuildReportDependenciesDto
    {
        public int Upstream { get; set; }
        public int Downstream { get; set; }
    }
}
