using System.Net.Http.Headers;
using System.Security.Cryptography;
using System.Text;
using System.Text.Json;
using System.Web;
using Provisioner.Models;
using Provisioner.Models.Signing;

namespace Provisioner.Libraries.impl
{
    public class Signing(IRadar radar, ISettings settings) : ISigning
    {
        public async Task<Credential> GetSigningServerCredential(int id, string productName)
        {
            using var client = new HttpClient();
            client.Timeout = TimeSpan.FromSeconds(30);

            var signingServerDomain = await radar.GetConfigValueAsync("FS_WINDOWS_SIGNING_SERVER");
            if (string.IsNullOrEmpty(signingServerDomain))
            {
                throw new Exception(
                    "[fast sign] Failed to get FS_WINDOWS_SIGNING_SERVER from Radar"
                );
            }

            var tokenContent = new FormUrlEncodedContent(
                new[]
                {
                    new KeyValuePair<string, string>("username", settings.FastsignUsername),
                    new KeyValuePair<string, string>("password", settings.FastsignPassword),
                }
            );

            var tokenResp = client
                .PostAsync($"https://{signingServerDomain}:4567/token", tokenContent)
                .Result;
            if (!tokenResp.IsSuccessStatusCode)
            {
                throw new Exception(
                    $"[fast sign cred] Received non-200 status from token endpoint: {tokenResp.StatusCode}"
                );
            }

            var tokenJson = tokenResp.Content.ReadAsStringAsync().Result;
            var tokenData = JsonSerializer.Deserialize<TokenResponse>(tokenJson);

            if (string.IsNullOrEmpty(tokenData?.AccessToken))
            {
                throw new Exception("[fast sign cred] Access token was empty in the response");
            }

            var orbitEnv = settings.OrbitEnvironment;
            var desiredUsername = HttpUtility.UrlEncode($"{orbitEnv}_{productName}_Orbit");
            var credentialsUrl =
                $"https://{signingServerDomain}:4567/retrievecredentials?username={desiredUsername}";

            var credReq = new HttpRequestMessage(HttpMethod.Post, credentialsUrl);
            credReq.Headers.Authorization = new AuthenticationHeaderValue(
                "Bearer",
                tokenData.AccessToken
            );

            var credResp = client.Send(credReq);
            if (!credResp.IsSuccessStatusCode)
            {
                throw new Exception(
                    $"[fast sign cred] Received non-200 status from credentials endpoint: {credResp.StatusCode}"
                );
            }

            var credJson = credResp.Content.ReadAsStringAsync().Result;
            var credData = JsonSerializer.Deserialize<CredentialsResponse>(credJson);
            if (credData == null)
            {
                throw new ApplicationException(
                    "[fast sign cred] Failed to parse token from server response."
                );
            }
            return new Credential { User = credData.Username, Token = credData.Password };
        }

        public string GenerateSigningServiceToken(string username)
        {
            var secret = settings.SigningServiceSecret;
            if (string.IsNullOrEmpty(username) || secret.Length != 32)
            {
                throw new ArgumentException(
                    "invalid input: username cannot be empty and secret must be 32 characters"
                );
            }

            var dataToHash = $"{username}-{settings.OrbitEnvironment}-{secret}";
            using var sha = SHA256.Create();
            byte[] bytes = Encoding.UTF8.GetBytes(dataToHash);
            byte[] hash = sha.ComputeHash(bytes);

            var sb = new StringBuilder(hash.Length * 2);
            foreach (var b in hash)
                sb.Append(b.ToString("x2"));

            return sb.ToString();
        }
    }
}
