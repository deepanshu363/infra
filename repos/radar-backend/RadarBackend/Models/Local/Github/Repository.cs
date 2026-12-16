namespace RadarBackend.Models.Local.Github
{
    public class Repository
    {
        public required string name { get; set; }
        public required string git_url { get; set; }
        public bool fork { get; set; }
    }
}
