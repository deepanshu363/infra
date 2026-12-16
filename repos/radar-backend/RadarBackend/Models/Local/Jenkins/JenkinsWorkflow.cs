namespace RadarBackend.Models.Local.Jenkins
{
    public class JenkinsWorkflow
    {
        public string url { get; set; }
        public List<JenkinsJob> jobs { get; set; }
        public List<JenkinsProperty> property { get; set; }
    }
}
