using System.Security.Cryptography;
using System.Text;

namespace Provisioner.Libraries.impl
{
    public class Hash : IHash
    {
        public string Sha256(string data)
        {
            if (string.IsNullOrEmpty(data))
            {
                throw new ArgumentNullException("The data to hash is null.");
            }
            byte[] bytes = SHA256.HashData(Encoding.UTF8.GetBytes(data));
            return Convert.ToHexString(bytes).ToLower();
        }
    }
}
