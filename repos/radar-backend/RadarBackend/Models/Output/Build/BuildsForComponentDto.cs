using RadarBackend.Models.Local.Build;

namespace RadarBackend.Models.Output.Build
{
    public class BuildsForComponentDto
    {
        public IEnumerable<MappedHighLevelBuildReportsForComponent> Builds { get; set; }
        public int Count { get; set; }
        public IEnumerable<TableColumn> Columns { get; set; }
    }
}
