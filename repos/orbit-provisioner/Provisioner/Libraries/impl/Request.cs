using System.Net.Http.Headers;
using System.Net.Http.Json;
using System.Text;
using System.Text.Json;

namespace Provisioner.Libraries.impl
{
    public class Request(HttpClient client, ILogger<Request> logger) : IRequest
    {
        public async Task<R> GetAsync<R>(string url, string token)
        {
            logger.LogDebug("HTTP GET request to {url}.", url);
            using var request = new HttpRequestMessage(HttpMethod.Get, url);
            if (!string.IsNullOrEmpty(token))
            {
                request.Headers.Authorization = new AuthenticationHeaderValue("Bearer", token);
            }
            using var response = await client.SendAsync(request);
            response.EnsureSuccessStatusCode();
            var result = await response.Content.ReadFromJsonAsync<R>();
            if (result == null)
            {
                throw new InvalidDataException("Received null response from server.");
            }
            return result;
        }

        public async Task PostAsync<T>(string url, T payload, string token)
        {
            logger.LogDebug("HTTP POST request to {url}.", url);
            using var request = new HttpRequestMessage(HttpMethod.Post, url);
            if (!string.IsNullOrEmpty(token))
            {
                request.Headers.Authorization = new AuthenticationHeaderValue("Bearer", token);
            }
            if (payload != null)
            {
                request.Content = JsonContent.Create(payload);
            }
            using var response = await client.SendAsync(request);
            response.EnsureSuccessStatusCode();
        }
    }
}
