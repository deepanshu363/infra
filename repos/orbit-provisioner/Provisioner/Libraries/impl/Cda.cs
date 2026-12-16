using System.Text.Json;
using System.Text.Json.Serialization;
using System.Web;
using Provisioner.Models;

namespace Provisioner.Libraries.impl
{
    public class Cda(IRadar radar, ISettings settings, ILogger<Cda> logger) : ICda
    {
        public async Task<Credential> GetTokenAsync(int id, string productName)
        {
            logger.LogDebug("[cda cred] Getting the cda url from radar configuration...");
            var cdaUrl = await radar.GetConfigValueAsync("CDA_URL");
            if (string.IsNullOrEmpty(cdaUrl))
            {
                throw new ApplicationException("[cda cred] Failed to get CDA_URL from Radar");
            }

            using var client = new HttpClient();
            client.Timeout = TimeSpan.FromSeconds(30);

            var credentialsUrl = $"{cdaUrl}/Services/CDA/Users/CreateForOrbit";
            var desiredUsername = HttpUtility.UrlEncode(
                $"{settings.OrbitEnvironment}_{productName}_Orbit"
            );

            var formData = new List<KeyValuePair<string, string>>
            {
                new KeyValuePair<string, string>("userName", desiredUsername),
                new KeyValuePair<string, string>("userEmail", "N/A"),
            };

            var request = new HttpRequestMessage(HttpMethod.Post, credentialsUrl)
            {
                Content = new FormUrlEncodedContent(formData),
            };
            request.Headers.Add("apiUsername", settings.CdaUsername);
            request.Headers.Add("apiToken", settings.CdaPassword);

            var response = client.Send(request);
            if (!response.IsSuccessStatusCode)
            {
                throw new ApplicationException(
                    $"[cda cred] Received non-200 status from credentials endpoint: {response.StatusCode}"
                );
            }

            var json = response.Content.ReadAsStringAsync().Result;
            var credData = JsonSerializer.Deserialize<CredentialsResponsePayload>(json);
            return new Credential
            {
                User = credData?.DomainName + "\\\\" + credData?.UserName,
                Token = credData?.Token ?? "",
            };
        }
    }
}
