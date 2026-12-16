using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.BuildConfiguration;

namespace RadarBackend.Repositories
{
    public interface IBuildConfigurationRepository
    {
        IEnumerable<BuildConfigurationGroup> GetGroups();
        IEnumerable<FlatBuildConfigurationValue> GetValues();
        BuildConfigurationGroup? GetGroupByName(string name);
        BuildConfigurationValue? GetValue(string key);
        Dictionary<string, string?> GetValuesForGroup(string group);
        bool GroupExists(string group);
        void CreateGroup(string name, string description);
        void UpdateGroup(string name, string newName, string description);
        void DeleteGroup(string name);
        bool ValueExists(string key);
        void CreateValue(string key, string value, string description);
        void UpdateValue(string key, string value, string newKey, string description);
        void DeleteValue(string key);
        bool IsValueInGroup(int valueId, int groupId);
        void AddValueToGroup(int valueId, int groupId);
        void RemoveValueFromGroup(int valueId, int groupId);
    }
}
