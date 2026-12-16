using RadarBackend.Models.Local.Trigger;

namespace RadarBackend.Models.Output.Trigger
{
    public class TriggerDto : Dto<int>
    {
        public int Id { get; set; }
        public string Name { get; set; }
        public int SourceProductId { get; set; }
        public string SourceProductName { get; set; }
        public int SourceConfigId { get; set; }
        public string SourceConfigName { get; set; }
        public int? SourceComponentId { get; set; }
        public string SourceComponentName { get; set; }
        public int SourceMilestoneId { get; set; }
        public string SourceMilestoneName { get; set; }
        public int TargetConfigId { get; set; }
        public string TargetConfigName { get; set; }
        public int TargetJobId { get; set; }
        public string TargetJobName { get; set; }
        public string TargetBranch { get; set; }
        public IEnumerable<KeyValuePair<string, string>> Parameters { get; set; }

        public override int Identity() => Id;

        public static TriggerDto Create(FlatTrigger trigger) =>
            new TriggerDto
            {
                Id = trigger.Trigger.Id,
                Name = trigger.Trigger.Name,
                SourceProductId = trigger.SourceProduct.ProductId,
                SourceProductName = trigger.SourceProduct.ProductLongName,
                SourceConfigId = trigger.SourceConfig.Id,
                SourceConfigName = trigger.SourceConfig.LongName,
                SourceComponentId = trigger.SourceComponent?.ComponentId,
                SourceComponentName = trigger.SourceComponent?.ComponentVersion,
                SourceMilestoneId = trigger.SourceMilestone.BuildMilestoneId,
                SourceMilestoneName = trigger.SourceMilestone.BuildMilestoneName,
                TargetConfigId = trigger.TargetConfig.Id,
                TargetConfigName = trigger.TargetConfig.LongName,
                TargetJobId = trigger.TargetJob.Id,
                TargetJobName = trigger.TargetJob.Name,
                TargetBranch = string.IsNullOrWhiteSpace(trigger.Trigger.Branch) ? null : trigger.Trigger.Branch,
            };

        /// <summary>
        /// Adds parameters to a trigger from the results of grouping the list of FlatTrigger objects.
        /// </summary>
        /// <param name="group">The group contains the data for all the available parameters</param>
        public void AddParameters(IEnumerable<FlatTrigger> group)
        {
            Parameters = group
                .Where(p => p.Parameter != null)
                .GroupBy(p => p.Parameter.Key, (key, values) => new KeyValuePair<string, string>(key, SerializeValue(values)))
                .ToList();
        }

        /// <summary>
        /// Serializes a single trigger parameter from the results of grouping the list of FlatTrigger objects.
        /// </summary>
        /// <param name="group">The group contains the data for one parameter</param>
        /// <returns>A single parameter, serialized to a string</returns>
        private string SerializeValue(IEnumerable<FlatTrigger> group)
        {
            var result = "";
            foreach (var value in group.Where(p => p.ParameterValue != null).OrderBy(p => p.ParameterValue.Seq))
            {
                if (value.ParameterConfig.ColumnName != null)
                {
                    result += $"%{value.ParameterConfig.Name}%";
                }
                else
                {
                    result += value.ParameterValue.Value;
                }
            }
            return result;
        }
    }
}
