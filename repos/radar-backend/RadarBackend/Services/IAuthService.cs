using RadarBackend.Models.Local.Membership;

namespace RadarBackend.Services
{
    public interface IAuthService
    {
        string HashAndSaltPassword(string password, string salt);
        UserModel? AuthenticateUserLDAP(string username, string password);
        string EncryptPlainText(byte[] key, string plainText, byte[] iv);
        string DecryptCipherText(byte[] key, string cipherText);
    }
}
