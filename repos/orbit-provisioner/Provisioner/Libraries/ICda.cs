using Provisioner.Models;

namespace Provisioner.Libraries
{
    public interface ICda
    {
        Task<Credential> GetTokenAsync(int id, string productName);
    }
}
