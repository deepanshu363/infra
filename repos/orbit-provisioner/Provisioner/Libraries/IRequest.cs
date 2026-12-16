using System.Net.Http.Headers;
using System.Text;
using System.Text.Json;

namespace Provisioner.Libraries
{
    public interface IRequest
    {
        Task<T> GetAsync<T>(string url, string token);
        Task PostAsync<T>(string url, T payload, string token);
    }
}
