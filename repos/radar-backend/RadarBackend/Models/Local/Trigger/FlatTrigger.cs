using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Local.Trigger
{
    public class FlatTrigger
    {
        public JobTriggerConfig Trigger { get; set; }
        public Product SourceProduct { get; set; }
        public ComponentConfig SourceConfig { get; set; }
        public Component SourceComponent { get; set; }
        public BuildMilestone SourceMilestone { get; set; }
        public ComponentConfig TargetConfig { get; set; }
        public BuildSystemJob TargetJob { get; set; }
        public JobTriggerParameter Parameter { get; set; }
        public JobTriggerParameterValue ParameterValue { get; set; }
        public JobTriggerParameterConfig ParameterConfig { get; set; }
    }
}
