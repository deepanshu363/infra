using RadarBackend.Models.Entities;

namespace RadarBackend.Libraries.impl
{
    public class TriggerHelper : ITriggerHelper
    {
        /// <summary>
        /// Parses the trigger parameters from a serialized string model to a database model
        /// </summary>
        /// <param name="model">The serialized string model</param>
        /// <param name="configs">The list of available parameter configurations</param>
        /// <returns>The parsed trigger parameters</returns>
        public ICollection<JobTriggerParameter> ParseParameters(
            IEnumerable<KeyValuePair<string, string>> model,
            IEnumerable<JobTriggerParameterConfig> configs
        )
        {
            var parameters = new List<JobTriggerParameter>();
            foreach (var item in model)
            {
                var parameter = new JobTriggerParameter
                {
                    Key = item.Key,
                    JobTriggerParameterValues = ParseParameterValue(item.Value, configs),
                };
                parameters.Add(parameter);
            }
            return parameters;
        }

        /// <summary>
        /// Parses a trigger parameter value from a serialized string model to a database model
        /// </summary>
        /// <param name="value">The parameter value to parse</param>
        /// <param name="configs">The list of available parameter configurations</param>
        /// <returns>The parsed trigger parameter value</returns>
        protected ICollection<JobTriggerParameterValue> ParseParameterValue(string value, IEnumerable<JobTriggerParameterConfig> configs)
        {
            var literal = configs.Single(c => c.ColumnName == null);
            var seq = 0;
            var current = "";
            var values = new List<JobTriggerParameterValue>();
            for (int i = 0; i < value.Length; i++)
            {
                var found = IsMatch(value, i, configs);
                if (found == null)
                {
                    current += value[i];
                }
                else
                {
                    if (current.Length > 0)
                    {
                        values.Add(
                            new JobTriggerParameterValue
                            {
                                Seq = seq++,
                                Value = current,
                                JobParameterConfigId = literal.Id,
                            }
                        );
                        current = "";
                    }
                    values.Add(new JobTriggerParameterValue { Seq = seq++, JobParameterConfigId = found.Id });
                    i += found.Name.Length + 1;
                }
            }
            if (current.Length > 0)
            {
                values.Add(
                    new JobTriggerParameterValue
                    {
                        Seq = seq++,
                        Value = current,
                        JobParameterConfigId = literal.Id,
                    }
                );
            }
            return values;
        }

        /// <summary>
        /// Checks if the next sequence in the serialized parameter model is a valid placeholder for a configured parameter
        /// </summary>
        /// <param name="value">The serialized parameter model</param>
        /// <param name="i">The start index for the check</param>
        /// <param name="configs">The list of available parameter configurations</param>
        /// <returns>The matched parameter or null if there is no match</returns>
        private JobTriggerParameterConfig IsMatch(string value, int i, IEnumerable<JobTriggerParameterConfig> configs)
        {
            for (int j = 0; j < configs.Count(); j++)
            {
                var config = configs.ElementAt(j);
                if (i + config.Name.Length + 2 <= value.Length && value.Substring(i, config.Name.Length + 2).Equals($"%{config.Name}%"))
                {
                    return config;
                }
            }
            return null;
        }
    }
}
