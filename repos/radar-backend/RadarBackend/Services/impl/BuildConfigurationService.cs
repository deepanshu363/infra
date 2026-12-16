using System.Text.RegularExpressions;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Output.BuildConfiguration;
using RadarBackend.Repositories;

namespace RadarBackend.Services.impl
{
    public class BuildConfigurationService(IBuildConfigurationRepository buildConfigurationRepository) : IBuildConfigurationService
    {
        private readonly Regex regex = new Regex("^[\\w_\\-]+$");

        /// <summary>
        /// Get the list of configuration groups.
        /// </summary>
        /// <returns>The list of all groups</returns>
        public IEnumerable<BuildConfigurationGroupDto> GetGroups() =>
            buildConfigurationRepository.GetGroups().Select(BuildConfigurationGroupDto.Create);

        /// <summary>
        /// Get all configuration values and their groups.
        /// </summary>
        /// <returns>The list of all values</returns>
        public IEnumerable<BuildConfigurationValueDto> GetValues() =>
            buildConfigurationRepository
                .GetValues()
                .GroupBy(
                    v => BuildConfigurationValueDto.Create(v.Value),
                    (value, group) =>
                    {
                        value.Groups = group.Where(r => r.Group != null).Select(s => s.Group.Name);
                        return value;
                    }
                );

        /// <summary>
        /// Get the list of configuration groups values.
        /// </summary>
        /// <param name="group">The group name</param>
        /// <returns>A list of all group values</returns>
        public Dictionary<string, string?> GetValuesForGroup(string group)
        {
            return buildConfigurationRepository.GetValuesForGroup(group);
        }

        /// <summary>
        /// Get a configuration group value.
        /// </summary>
        /// <param name="key">The key name</param>
        /// <returns>A single configuration group value</returns>
        public BuildConfigurationValue? GetValue(string key)
        {
            return buildConfigurationRepository.GetValue(key);
        }

        /// <summary>
        /// Check if a configuration group exists.
        /// </summary>
        /// <param name="group">The group name</param>
        /// <returns>True if the configuration group exists, else false</returns>
        public bool GroupExists(string group)
        {
            return buildConfigurationRepository.GroupExists(group);
        }

        /// <summary>
        /// Create a build configuration group.
        /// </summary>
        /// <param name="name">The group name</param>
        /// <param name="description">The group description</param>
        public void CreateGroup(string name, string description)
        {
            buildConfigurationRepository.CreateGroup(name, description);
        }

        /// <summary>
        /// Update a build configuration group.
        /// </summary>
        /// <param name="name">The build configuration group name</param>
        /// <param name="newName">The new build configuration group name</param>
        /// <param name="description">The build configuration group description</param>
        public void UpdateGroup(string name, string newName, string description)
        {
            buildConfigurationRepository.UpdateGroup(name, newName, description);
        }

        /// <summary>
        /// Delete a build configuration group.
        /// </summary>
        /// <param name="name">The build configuration group name</param>
        public void DeleteGroup(string name)
        {
            buildConfigurationRepository.DeleteGroup(name);
        }

        /// <summary>
        /// Get a build configuration group by name.
        /// </summary>
        /// <param name="name">The build configuration group name</param>
        /// <returns>A single configuration group </returns>
        public BuildConfigurationGroup? GetGroupByName(string name)
        {
            return buildConfigurationRepository.GetGroupByName(name);
        }

        /// <summary>
        /// Create a build configuration value.
        /// </summary>
        /// <param name="key">The key</param>
        /// <param name="value">The value</param>
        /// <param name="description">The group description</param>
        public void CreateValue(string key, string value, string description)
        {
            buildConfigurationRepository.CreateValue(key, value, description);
        }

        /// <summary>
        ///  Check if a build configuration value exist.
        /// </summary>
        /// <param name="key">The build configuration value key </param>
        /// <returns>True if value Exists, else false </returns>
        public bool ValueExists(string key)
        {
            return buildConfigurationRepository.ValueExists(key);
        }

        /// <summary>
        /// Delete a build configuration value.
        /// </summary>
        /// <param name="key">The build configuration value key </param>
        public void DeleteValue(string key)
        {
            buildConfigurationRepository.DeleteValue(key);
        }

        /// <summary>
        /// Update a build configuration value.
        /// </summary>
        /// <param name="key">The build configuration value key </param>
        /// <param name="value">The build configuration value to update to</param>
        /// <param name="newKey">The build configuration value key to update to</param>
        /// <param name="description">The build configuration value description</param>
        public void UpdateValue(string key, string value, string newKey, string description)
        {
            buildConfigurationRepository.UpdateValue(key, value, newKey, description);
        }

        /// <summary>
        /// Check if a value exists in a group.
        /// </summary>
        /// <param name="valueId">The value id.</param>
        /// <param name="groupId">The group id.</param>
        /// <returns>Whether the value exists in a group.</returns>
        public bool IsValueInGroup(int valueId, int groupId)
        {
            return buildConfigurationRepository.IsValueInGroup(valueId, groupId);
        }

        /// <summary>
        /// Add a value to a group.
        /// </summary>
        /// <param name="valueId">The value id</param>
        /// <param name="groupId">The group id</param>
        public void AddValueToGroup(int valueId, int groupId)
        {
            buildConfigurationRepository.AddValueToGroup(valueId, groupId);
        }

        /// <summary>
        /// Remove a value from a group.
        /// </summary>
        /// <param name="valueId">The value id</param>
        /// <param name="groupId">The group id</param>
        public void RemoveValueFromGroup(int valueId, int groupId)
        {
            buildConfigurationRepository.RemoveValueFromGroup(valueId, groupId);
        }

        /// <summary>
        /// Validate a group.
        /// </summary>
        /// <param name="name">The name of the group</param>
        /// <param name="description">The description of the group</param>
        /// <returns>Error string if any</returns>
        public string ValidateConfigurationGroup(string name, string description)
        {
            if (name.Length < 1 || name.Length > 50)
            {
                return "The group name must be minimum 1 character and maximum 50 characters long";
            }
            if (description.Length < 1 || description.Length > 100)
            {
                return "The description must be minimum 1 character and maximum 100 characters long";
            }
            if (!regex.IsMatch(name))
            {
                return "Only the following characters are allowed for the group name: alphanumeric, - and _";
            }
            return string.Empty;
        }

        /// <summary>
        /// Validate a value.
        /// </summary>
        /// <param name="key">The key</param>
        /// <param name="value">The value</param>
        /// <param name="description">The description</param>
        /// <returns>Error string if any</returns>
        public string ValidateConfigurationValue(string key, string value, string description)
        {
            if (key.Length < 1 || key.Length > 50)
            {
                return "The key must be minimum 1 character and maximum 50 characters long";
            }
            if (value.Length > 1000)
            {
                return "The value must be maximum 1000 characters long";
            }
            if (description.Length < 1 || description.Length > 100)
            {
                return "The description must be minimum 1 character and maximum 100 characters long";
            }
            if (!regex.IsMatch(key))
            {
                return "Only the following characters are allowed for the key: alphanumeric, - and _";
            }
            return string.Empty;
        }
    }
}
