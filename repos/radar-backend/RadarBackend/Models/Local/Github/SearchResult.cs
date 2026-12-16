namespace RadarBackend.Models.Local.Github
{
    public class SearchResults
    {
        public IEnumerable<Repository> items { get; set; }
        public string message { get; set; }
    }
}
