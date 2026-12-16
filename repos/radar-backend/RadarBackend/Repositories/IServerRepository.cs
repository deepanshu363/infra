using RadarBackend.Models.Entities;

namespace RadarBackend.Repositories
{
    public interface IServerRepository
    {
        string? GetServerToken(string productShortName);
        void AddTokenToServer(string productShortName, string token);
        JenkinsScript? GetScriptByName(string name);
        IEnumerable<JenkinsScript> GetAllScripts();
        void CreateNewJenkinsScriptRecord(JenkinsScriptRecord record);
    }
}
