using RadarBackend.Models.Entities;
using RadarBackend.Models.Output.BuildConfiguration;

namespace RadarBackend.Services
{
    public interface IBuildConfigurationService
    {
        IEnumerable<BuildConfigurationGroupDto> GetGroups();
        IEnumerable<BuildConfigurationValueDto> GetValues();
        Dictionary<string, string?> GetValuesForGroup(string group);
        BuildConfigurationValue? GetValue(string key);
        bool GroupExists(string group);
        void CreateGroup(string name, string description);
        void UpdateGroup(string name, string newName, string description);
        void DeleteGroup(string name);
        BuildConfigurationGroup? GetGroupByName(string name);
        bool ValueExists(string key);
        void CreateValue(string key, string value, string description);
        void UpdateValue(string key, string value, string newKey, string description);
        void DeleteValue(string key);
        bool IsValueInGroup(int valueId, int groupId);
        void AddValueToGroup(int valueId, int groupId);
        void RemoveValueFromGroup(int valueId, int groupId);
        string ValidateConfigurationGroup(string name, string description);
        string ValidateConfigurationValue(string key, string value, string description);
    }
}
