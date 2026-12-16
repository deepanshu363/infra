using RadarBackend.Models.Entities;

namespace RadarBackend.Libraries
{
    public interface ITriggerHelper
    {
        ICollection<JobTriggerParameter> ParseParameters(
            IEnumerable<KeyValuePair<string, string>> model,
            IEnumerable<JobTriggerParameterConfig> configs
        );
    }
}
