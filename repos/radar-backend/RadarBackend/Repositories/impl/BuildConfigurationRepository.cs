using Microsoft.EntityFrameworkCore;
using RadarBackend.Data;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.BuildConfiguration;
using RadarBackend.Security;

namespace RadarBackend.Repositories.impl
{
    public class BuildConfigurationRepository(BaseContext context, TimeProvider timeProvider, IClaimHandler claimHandler)
        : IBuildConfigurationRepository
    {
        /// <summary>
        /// Get the list of configuration groups and their values
        /// </summary>
        /// <returns>A list of all groups and their values</returns>
        public IEnumerable<BuildConfigurationGroup> GetGroups()
        {
            return context.BuildConfigurationGroups.AsNoTracking().ToList();
        }

        /// <summary>
        /// Get a configuration group value
        /// </summary>
        /// <param name="key">The key name</param>
        /// <returns>A single configuration group value</returns>
        public BuildConfigurationValue? GetValue(string key)
        {
            return context.BuildConfigurationValues.AsNoTracking().SingleOrDefault(g => g.Key == key);
        }

        /// <summary>
        /// Get the list of configuration groups values
        /// </summary>
        /// <param name="group">The group name</param>
        /// <returns>A list of all group values</returns>
        public Dictionary<string, string?> GetValuesForGroup(string group)
        {
            return context
                .BuildConfigurationGroupValues.AsNoTracking()
                .Where(g => g.GroupNavigation.Name == group)
                .Select(g => g.ValueNavigation)
                .ToDictionary(g => g.Key, g => g.Value);
        }

        /// <summary>
        /// Check if a configuration group exists
        /// </summary>
        /// <param name="group">The group name</param>
        /// <returns>True if the configuration group exists, else false</returns>
        public bool GroupExists(string group)
        {
            return context.BuildConfigurationGroups.Any(g => g.Name.Equals(group));
        }

        /// <summary>
        /// Create a build configuration group.
        /// </summary>
        /// <param name="name">The group name</param>
        /// <param name="description">The group description</param>
        public void CreateGroup(string name, string description)
        {
            context.BuildConfigurationGroups.Add(
                new BuildConfigurationGroup
                {
                    Name = name,
                    Description = description,
                    CreatedBy = claimHandler.GetLoggedInUserId(),
                    CreatedAt = timeProvider.GetUtcNow().UtcDateTime,
                    UpdatedBy = claimHandler.GetLoggedInUserId(),
                    UpdatedAt = timeProvider.GetUtcNow().UtcDateTime,
                }
            );
            context.SaveChanges();
        }

        /// <summary>
        /// Update Build Configuration group
        /// </summary>
        /// <param name="name">The build configuration group name</param>
        /// <param name="newName">The new build configuration group name</param>
        /// <param name="description">The build configuration group description</param>
        public void UpdateGroup(string name, string newName, string description)
        {
            var group = context.BuildConfigurationGroups.Single(br => br.Name == name);
            group.Name = newName;
            group.Description = description;
            group.UpdatedBy = claimHandler.GetLoggedInUserId();
            group.UpdatedAt = timeProvider.GetUtcNow().UtcDateTime;
            context.SaveChanges();
        }

        /// <summary>
        /// Delete Build Configuration group
        /// </summary>
        /// <param name="name">The build configuration group name</param>
        public void DeleteGroup(string name)
        {
            var group = context.BuildConfigurationGroups.Include(i => i.BuildConfigurationGroupValues).Single(br => br.Name == name);
            context.BuildConfigurationGroupValues.RemoveRange(group.BuildConfigurationGroupValues);
            context.BuildConfigurationGroups.Remove(group);
            context.SaveChanges();
        }

        /// <summary>
        /// Get Build Configuration group by name
        /// </summary>
        /// <param name="name">The build configuration group name</param>
        /// <returns>A single configuration group </returns>
        public BuildConfigurationGroup? GetGroupByName(string name)
        {
            return context.BuildConfigurationGroups.AsNoTracking().SingleOrDefault(br => br.Name == name);
        }

        /// <summary>
        /// Create a Build Configuration value
        /// </summary>
        /// <param name="key">The key</param>
        /// <param name="value">The value</param>
        /// <param name="description">The group description</param>
        public void CreateValue(string key, string value, string description)
        {
            context.BuildConfigurationValues.Add(
                new BuildConfigurationValue
                {
                    Key = key,
                    Value = value,
                    Description = description,
                    CreatedBy = claimHandler.GetLoggedInUserId(),
                    CreatedAt = timeProvider.GetUtcNow().UtcDateTime,
                    UpdatedBy = claimHandler.GetLoggedInUserId(),
                    UpdatedAt = timeProvider.GetUtcNow().UtcDateTime,
                }
            );
            context.SaveChanges();
        }

        /// <summary>
        /// Check if a Build Configuration value exists
        /// </summary>
        /// <param name="key">The build configuration value key </param>
        /// <returns>True if value Exists, else false </returns>
        public bool ValueExists(string key)
        {
            return context.BuildConfigurationValues.Any(g => g.Key == key);
        }

        /// <summary>
        /// Delete a Build Configuration value
        /// </summary>
        /// <param name="key">The build configuration value key </param>
        public void DeleteValue(string key)
        {
            var value = context.BuildConfigurationValues.Include(i => i.BuildConfigurationGroupValues).Single(g => g.Key == key);
            context.BuildConfigurationGroupValues.RemoveRange(value.BuildConfigurationGroupValues);
            context.BuildConfigurationValues.Remove(value);
            context.SaveChanges();
        }

        /// <summary>
        /// Update a Build Configuration value
        /// </summary>
        /// <param name="key">The build configuration value key </param>
        /// <param name="value">The build configuration value to update to</param>
        /// <param name="newKey">The build configuration value key to update to</param>
        /// <param name="description">The build configuration value description</param>
        public void UpdateValue(string key, string value, string newKey, string description)
        {
            var bcv = context.BuildConfigurationValues.Single(v => v.Key == key);
            bcv.Value = value;
            bcv.Key = newKey;
            bcv.Description = description;
            bcv.UpdatedAt = timeProvider.GetUtcNow().UtcDateTime;
            bcv.UpdatedBy = claimHandler.GetLoggedInUserId();
            context.SaveChanges();
        }

        /// <summary>
        /// Get all values and associated groups.
        /// </summary>
        /// <returns>A list of values</returns>
        public IEnumerable<FlatBuildConfigurationValue> GetValues()
        {
            return (
                from Value in context.BuildConfigurationValues.AsNoTracking()
                join GroupValue in context.BuildConfigurationGroupValues.AsNoTracking() on Value.Id equals GroupValue.Value into Join1
                from GroupValue in Join1.DefaultIfEmpty()
                join Group in context.BuildConfigurationGroups.AsNoTracking() on GroupValue.Group equals Group.Id into Join2
                from Group in Join2.DefaultIfEmpty()
                select new FlatBuildConfigurationValue { Group = Group, Value = Value }
            ).ToList();
        }

        /// <summary>
        ///  Adds a value to a group
        /// </summary>
        /// <param name="valueId">The value id</param>
        /// <param name="groupId">The group id</param>
        public void AddValueToGroup(int valueId, int groupId)
        {
            var gv = new BuildConfigurationGroupValue { Value = valueId, Group = groupId };
            context.BuildConfigurationGroupValues.Add(gv);
            context.SaveChanges();
        }

        /// <summary>
        /// Removes a value from a group
        /// </summary>
        /// <param name="valueId">The value id</param>
        /// <param name="groupId">The group id</param>
        public void RemoveValueFromGroup(int valueId, int groupId)
        {
            var gv = context.BuildConfigurationGroupValues.Single(bcgv => bcgv.Value == valueId && bcgv.Group == groupId);
            context.BuildConfigurationGroupValues.Remove(gv);
            context.SaveChanges();
        }

        /// <summary>
        /// Check if a value exists in a group.
        /// </summary>
        /// <param name="valueId">The value id.</param>
        /// <param name="groupId">The group id.</param>
        /// <returns>Whether the value exists in a group.</returns>
        public bool IsValueInGroup(int valueId, int groupId)
        {
            return context.BuildConfigurationGroupValues.Any(i => i.Value == valueId && i.Group == groupId);
        }
    }
}
