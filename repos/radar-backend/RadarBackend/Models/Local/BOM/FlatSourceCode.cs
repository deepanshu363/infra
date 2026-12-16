using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Local.Bom
{
    public class FlatSourceCode
    {
        public SourceCode SourceCode { get; set; }
        public GithubInstance GithubInstance { get; set; }
    }
}
