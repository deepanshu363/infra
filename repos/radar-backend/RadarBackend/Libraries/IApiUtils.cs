using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Github;
using RadarBackend.Models.Local.Jenkins;
using RadarBackend.Models.Local.Provision;

namespace RadarBackend.Libraries
{
    public interface IApiUtils
    {
        string Get(string url, string token);
        T Get<T>(string url, string token);
        string UpdateEcm(string url);
        string JenkinsGETApiHelper(string url, string encodedAuth);
        Tuple<int, string> JenkinsGETApiHelperWithStatus(string url, string encodedAuth);
        JenkinsWorkflow GetJenkinsWorkflowByUrl(string url, string encodedAuth);
        string JenkinsRequestApiHelper(string url, string encodedAuth, string Method);
        GithubTag TagGithubRepository(
            string gitRepository,
            string encodedAuth,
            string tagName,
            string commit,
            GithubInstance githubInstance
        );
        SearchResults? GetRepositorySearchResults(
            string encodedAuth,
            string ownerName,
            string githubRepository,
            GithubInstance githubInstance
        );
        RefTag? GetTag(string gitRepository, string encodedAuth, string tagName, GithubInstance githubInstance);
        void JenkinsRequestApiHelperWithPayload(string url, string encodedAuth, string payload, bool failSilently = false);
        bool JenkinsCheckJobGETApiHelper(string url, string encodedAuth);
        IEnumerable<string> JenkinsRequestCookieAndCrumbApiHelper(string url, string encodedAuth, string Method);
        string JenkinsRequestTokenApiHelper(string url, string username, string encodedAuth, string Method, string cookie, string crumb);
        int GenericGetRequestWithAuth(string url, string auth);
        HttpResponseMessage GetJenkinsConsoleLogResponse(string url, string auth);
        string JenkinsRequestApiHelperWithScript(string url, string encodedAuth, string script);
        IEnumerable<VMTemplate> GetVmTemplates();
        public void NpsFreeLease(int buildId);
    }
}
