using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Output.Github
{
    public class GithubInstanceDto : Dto<int>
    {
        public int Id { get; set; }
        public string Name { get; set; }
        public string Domain { get; set; }
        public string SshCredentialId { get; set; }
        public string TokenCredentialId { get; set; }
        public string CloneUrl { get; set; }
        public bool UseProxy { get; set; }

        public override int Identity() => Id;

        public static GithubInstanceDto Create(GithubInstance githubInstance) =>
            new GithubInstanceDto
            {
                Id = githubInstance.Id,
                Name = githubInstance.Name,
                Domain = githubInstance.Domain,
                SshCredentialId = githubInstance.SshCredentialId,
                TokenCredentialId = githubInstance.TokenCredentialId,
                CloneUrl = githubInstance.CloneUrl,
                UseProxy = !string.IsNullOrEmpty(githubInstance.Proxy),
            };
    }
}
