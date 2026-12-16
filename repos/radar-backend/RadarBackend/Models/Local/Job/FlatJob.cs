using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Local.Job
{
    public class FlatJob
    {
        public required BuildSystemJob Job { get; set; }
        public required Product Product { get; set; }
        public required ComponentConfig Config { get; set; }
        public required GithubInstance Instance { get; set; }
    }
}
