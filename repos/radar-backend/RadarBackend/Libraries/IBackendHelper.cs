using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Artifact;
using RadarBackend.Models.Local.Build;

namespace RadarBackend.Libraries
{
    public interface IBackendHelper
    {
        string GenerateBuildInfoAsString(BuildRecordModel Build);
        bool CheckForValidTestResult(string result);
        bool CheckForValidArchitectureValue(string value);
        string GetTimestamp(DateTime value);
        string validateAgainstTaxonomyNameRegEx(string value);
        string validateAgainstTaxonomyOwnerNameRegEx(string value);
        string validateAgainstTaxonomyVersionRegEx(string value);
        string validateAgainstTaxonomyJobNameRegEx(string value);
        string validateAgainstSCMValuesRegEx(string value);
        bool validateAgainstRegEx(string value, string regEx);
        string getActionString();
        string SearchForRepoForOwner(string owner, string githubRepository, GithubInstance githubInstance);
        bool IsNotNullOrEqual(string? oldValue, string? newValue);
        string getEncodedAuthorisation();
        string GetRandomString();
        string GetParameter(string key);
        string getGuid();
        BuildArtifactFileshare GetNormalisedArtifactFileshare(BuildArtifactFileshareModel model, int userId);
        void SetCookie(string key, string value, DateTime expiry);
        Task<TriggerBuildModel> GetParameters();
    }
}
