namespace RadarBackend.Models.Local.Jenkins
{
    public class JenkinsProperty
    {
        public string _class { get; set; }
        public List<JenkinsParameterDefinition> parameterDefinitions { get; set; }
    }
}
