namespace RadarBackend.Models.Local.Github
{
    public class ParsedGithubUrl
    {
        public required string Protocol { get; set; }
        public required string Server { get; set; }
        public required string Path { get; set; }
        public int GithubInstanceId { get; set; }
    }
}
