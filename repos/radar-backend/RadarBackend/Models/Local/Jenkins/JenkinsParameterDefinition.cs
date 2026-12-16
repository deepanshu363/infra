namespace RadarBackend.Models.Local.Jenkins
{
    public class JenkinsParameterDefinition
    {
        public string _class { get; set; }
        public string name { get; set; }
        public string type { get; set; }
        public List<string> choices { get; set; }
        public JenkinsDefaultParameters defaultParameterValue { get; set; }
        public string description { get; set; }
    }
}
