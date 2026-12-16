using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Jenkins;
using RadarBackend.Models.Local.Job;

namespace RadarBackend.Services
{
    public interface IJenkinsService
    {
        string GetServerUrl(string productShortName);
        bool FolderExists(string productShortName, string path);
        void CreateRootFolder(string productShortName);
        void CreateFolder(string productShortName, string path, string name);
        void RenameFolder(string productShortName, string oldPath, string newPath);
        void DeleteFolder(string productShortName, string path);
        string CreatePath(string productShortName, JenkinsPath path, GithubInstance instance);
        void DeleteJob(FlatJob job);
        JenkinsJobUrlAndParams GetJobUrlAndParameters(string productShortName, string componentShortName, string jobName, string? branch);
        IEnumerable<string> GetBranches(FlatJob job);
        string Execute(string productShortName, string code);
        void UpdateUserRoles(string productShortName, IEnumerable<User> users, string role, bool add);
        void TriggerBuild(string productShortName, string username, IEnumerable<string> job, Dictionary<string, object> parameters);
        HttpResponseMessage GetConsoleLogResponse(string productShortName, string url);
        string GetJenkinsToken(string url, string productShortName, string encodedAuth);
    }
}
