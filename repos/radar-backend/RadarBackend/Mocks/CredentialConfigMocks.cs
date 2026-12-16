using RadarBackend.Models.Local.Credential;
using RadarBackend.Models.Output.Credential;

namespace RadarBackend.Mocks
{
    public class CredentialConfigMocks
    {
        public static JenkinsCredentialModel GetModel() =>
            new JenkinsCredentialModel
            {
                Id = "test id",
                Username = "test user",
                ProductId = 1501,
                Type = "usernamePassword",
                Description = "test description",
            };

        public static CredentialDto GetCredentialDto() =>
            new CredentialDto
            {
                Id = "test id",
                Access = "test access",
                Description = "test description",
                Type = "usernamePassword",
                Optional = false,
            };

        public static IEnumerable<CredentialDto> GetCredentialDtos() => [GetCredentialDto()];
    }
}
