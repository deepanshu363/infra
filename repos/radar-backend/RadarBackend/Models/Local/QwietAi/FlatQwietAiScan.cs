using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Local.QwietAi
{
    public class FlatQwietAiScan
    {
        public required QwietAiScan QwietAiScan { get; set; }
        public SourceCode? SourceCode { get; set; }
        public GithubInstance? GithubInstance { get; set; }
    }
}
