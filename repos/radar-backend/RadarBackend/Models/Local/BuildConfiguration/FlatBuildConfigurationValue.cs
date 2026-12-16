using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Local.BuildConfiguration
{
    public class FlatBuildConfigurationValue
    {
        public BuildConfigurationGroup? Group { get; set; }
        public BuildConfigurationValue? Value { get; set; }
    }
}
