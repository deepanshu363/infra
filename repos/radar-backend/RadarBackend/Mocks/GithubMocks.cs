using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Github;
using RadarBackend.Models.Output.Github;

namespace RadarBackend.Mocks
{
    public class GithubMocks
    {
        public static GithubInstance GetInstance(int id = 1101, string proxy = "proxy.example.com") =>
            new GithubInstance
            {
                Active = true,
                Api = $"test api {id}",
                CloneUrl = $"test clone url {id}",
                Id = id,
                Name = $"test instance {id}",
                Domain = $"{id}.example.com",
                SshCredentialId = $"test ssh credential {id}",
                TokenCredentialId = $"test token credential {id}",
                Token = $"test token {id}",
                Username = $"test username {id}",
                Proxy = proxy,
            };

        public static IEnumerable<GithubInstance> GetGithubInstances() => [GetInstance(1101), GetInstance(1102, "")];

        public static GithubInstanceDto GetGithubInstanceDto(int id = 1101, bool use_proxy = true) =>
            new GithubInstanceDto
            {
                Id = id,
                Name = $"test instance {id}",
                Domain = $"{id}.example.com",
                SshCredentialId = $"test ssh credential {id}",
                TokenCredentialId = $"test token credential {id}",
                CloneUrl = $"test clone url {id}",
                UseProxy = use_proxy,
            };

        public static IEnumerable<GithubInstanceDto> GetGithubInstancesDto() =>
            [GetGithubInstanceDto(1101), GetGithubInstanceDto(1102, false)];

        public static SearchResults GetSearchResults(bool repos = true, bool fork = false) =>
            new SearchResults
            {
                items = !repos
                    ? []
                    :
                    [
                        new Repository
                        {
                            name = fork ? "test fork" : "test repo",
                            git_url = "https://github.example.com/",
                            fork = fork,
                        },
                    ],
            };
    }
}
