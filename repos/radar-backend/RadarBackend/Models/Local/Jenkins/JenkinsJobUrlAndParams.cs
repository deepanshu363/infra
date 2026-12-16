namespace RadarBackend.Models.Local.Jenkins
{
    public class JenkinsJobUrlAndParams
    {
        public string url { get; set; }
        public List<JenkinsParameterDefinition> parameters { get; set; }
    }
}
