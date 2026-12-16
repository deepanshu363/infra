using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Output.Build
{
    public class BuildParameterDto
    {
        public string Name { get; set; }
        public string Value { get; set; }

        public static BuildParameterDto Create(BuildParameter parameter) =>
            new BuildParameterDto { Name = parameter.Name, Value = parameter.Value };
    }
}
