using Provisioner.Models;

namespace Provisioner.Libraries
{
    public interface ISigning
    {
        Task<Credential> GetSigningServerCredential(int id, string productName);
        string GenerateSigningServiceToken(string username);
    }
}
