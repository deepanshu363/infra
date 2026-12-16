using RadarBackend.Models.Local.Security;

namespace RadarBackend.Mocks
{
    public class AuthMocks
    {
        public static JsonWebToken GetToken() =>
            new JsonWebToken { Token = "MOCK_TOKEN", Expiry = new DateTime(2000, 1, 1, 0, 0, 0, DateTimeKind.Utc) };

        public static string GetJenkinsAuth() => "c3ZjLW9yYml0LXJhZGFyOk1PQ0tfVE9LRU4=";
    }
}
