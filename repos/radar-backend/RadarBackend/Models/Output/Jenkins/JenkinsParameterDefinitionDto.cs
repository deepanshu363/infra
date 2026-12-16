using RadarBackend.Models.Local.Jenkins;

namespace RadarBackend.Models.Output.Jenkins
{
    public class JenkinsParameterDefinitionDto : Dto<string>
    {
        public string _class { get; set; }
        public string name { get; set; }
        public string type { get; set; }
        public IEnumerable<string> choices { get; set; }
        public string description { get; set; }
        public object @default { get; set; }

        public override string Identity() => name;

        public static JenkinsParameterDefinitionDto Create(JenkinsParameterDefinition parameter) =>
            new JenkinsParameterDefinitionDto
            {
                _class = parameter._class,
                name = parameter.name,
                type = parameter.type,
                choices = parameter.choices,
                description = parameter.description,
                @default = parameter.defaultParameterValue?.value,
            };
    }
}
