using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Jenkins;

namespace RadarBackend.Services
{
    public interface IServerService
    {
        JenkinsScript? GetScriptByName(string name);
        IEnumerable<JenkinsScript> GetAllScripts();
        void CreateNewJenkinsScriptRecord(int serverId, int scriptId);
        string ReplacePlaceholders(string script, IEnumerable<string> parameterList, IDictionary<string, string> parameterDict);
        IEnumerable<string> GetScriptParameters(string script);
        string TryCatchScriptWrapper(string script);
        JenkinsResponse RunScript(string scriptName, Dictionary<string, string> parameters, int productId);
    }
}
