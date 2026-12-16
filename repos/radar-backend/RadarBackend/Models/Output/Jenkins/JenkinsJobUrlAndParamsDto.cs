using RadarBackend.Models.Local.Jenkins;

namespace RadarBackend.Models.Output.Jenkins
{
    public class JenkinsJobUrlAndParamsDto : Dto<string>
    {
        public string url { get; set; }
        public IEnumerable<JenkinsParameterDefinitionDto> parameters { get; set; }

        public override string Identity() => url;

        public static JenkinsJobUrlAndParamsDto Create(JenkinsJobUrlAndParams data) =>
            new JenkinsJobUrlAndParamsDto { url = data.url, parameters = data.parameters.Select(JenkinsParameterDefinitionDto.Create) };
    }
}
