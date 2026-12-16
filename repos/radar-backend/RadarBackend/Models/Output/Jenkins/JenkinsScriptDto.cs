namespace RadarBackend.Models.Output.Jenkins
{
    public class JenkinsScriptDto : Dto<string>
    {
        public string Name { get; set; }
        public IEnumerable<string> Parameters { get; set; }

        public override string Identity() => Name;

        public static JenkinsScriptDto Create(string name, IEnumerable<string> parameters) =>
            new JenkinsScriptDto { Name = name, Parameters = parameters };
    }
}
