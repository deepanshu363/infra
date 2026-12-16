using System.DirectoryServices.Protocols;
using System.Security.Cryptography;
using System.Text;
using RadarBackend.Libraries;
using RadarBackend.Models.Local.Membership;
using RadarBackend.Repositories;

namespace RadarBackend.Services.impl
{
    public class AuthService(
        ILogger<AuthService> logger,
        ILdapConfigRepository ldapConfigRepository,
        ILdapConnectionWrapper ldapConnectionWrapper
    ) : IAuthService
    {
        public string HashAndSaltPassword(string password, string salt)
        {
            string hashedPassword = string.Empty;

            SHA1 sha = new SHA1CryptoServiceProvider();
            var hashedBytes = sha.ComputeHash(Encoding.UTF8.GetBytes(password + salt));

            hashedPassword = BitConverter.ToString(hashedBytes).Replace("-", "").ToLower();

            return hashedPassword;
        }

        public UserModel? AuthenticateUserLDAP(string username, string password)
        {
            //Fetch all LDAP server configurations
            var ldapConfigs = ldapConfigRepository.GetLdapConfigs();
            foreach (var ldapConfig in ldapConfigs)
            {
                try
                {
                    var responseWrapper = ldapConnectionWrapper.Authenticate(ldapConfig, username, password);
                    return new UserModel(responseWrapper, ldapConfig.LdappropertiesMappings.ToList());
                }
                catch (LdapException e)
                {
                    logger.LogInformation(e, "Failed to authenticate user");
                }
                catch (Exception e)
                {
                    logger.LogError(e, "Failed to authenticate user");
                    throw;
                }
            }
            return null;
        }

        /// <summary>
        /// Encrypt plain text
        /// </summary>
        /// <param name="key">The encryption key</param>
        /// <param name="plainText">The text to be encrypted</param>
        /// <param name="iv">The initialization vector</param>
        /// <returns>String containing encrypted text</returns>
        public string EncryptPlainText(byte[] key, string plainText, byte[] iv)
        {
            if (string.IsNullOrEmpty(plainText))
            {
                return string.Empty;
            }

            if (key == null || key.Length == 0)
            {
                throw new ArgumentException("Encryption key must be provided");
            }

            var hashstring = new SHA256Managed();
            byte[] hashedKey = hashstring.ComputeHash(key);

            using (
                var aes = new AesCryptoServiceProvider
                {
                    Key = hashedKey,
                    Mode = CipherMode.CBC,
                    Padding = PaddingMode.PKCS7,
                }
            )
            {
                if (iv == null)
                {
                    aes.GenerateIV();
                    iv = aes.IV;
                }
                else
                {
                    aes.IV = iv;
                }

                using (var encrypter = aes.CreateEncryptor(aes.Key, iv))
                using (MemoryStream cipherStream = new MemoryStream())
                {
                    using (var tCryptoStream = new CryptoStream(cipherStream, encrypter, CryptoStreamMode.Write))
                    using (var tBinaryWriter = new BinaryWriter(tCryptoStream))
                    {
                        // prepend IV to data
                        cipherStream.Write(iv, 0, iv.Length);
                        tBinaryWriter.Write(Encoding.UTF8.GetBytes(plainText));
                        tCryptoStream.FlushFinalBlock();
                    }
                    var cipherBytes = cipherStream.ToArray();

                    return Convert.ToBase64String(cipherBytes);
                }
            }
        }

        /// <summary>
        /// Decrypt ciphered text
        /// </summary>
        /// <param name="key">Encryption/Decryption key</param>
        /// <param name="cipherText">The text to be decrypted</param>
        /// <returns>String containing decrypted text</returns>
        public string DecryptCipherText(byte[] key, string cipherText)
        {
            //byte[] data = Encoding.UTF8.GetBytes(cipherText);
            if (string.IsNullOrEmpty(cipherText))
            {
                return string.Empty;
            }

            if (key == null || key.Length == 0)
            {
                throw new ArgumentException("Encryption key must be provided");
            }

            var hashstring = new SHA256Managed();
            byte[] hashedKey = hashstring.ComputeHash(key);

            byte[] data = Convert.FromBase64String(cipherText);

            using (
                var aes = new AesCryptoServiceProvider
                {
                    Key = hashedKey,
                    Mode = CipherMode.CBC,
                    Padding = PaddingMode.PKCS7,
                }
            )
            {
                // get first KeySize bytes of IV and use it to decrypt
                var iv = new byte[16];

                Array.Copy(data, 0, iv, 0, iv.Length);

                using (var ms = new MemoryStream())
                {
                    using (var cs = new CryptoStream(ms, aes.CreateDecryptor(aes.Key, iv), CryptoStreamMode.Write))
                    using (var binaryWriter = new BinaryWriter(cs))
                    {
                        // decrypt cipher text from data, starting just past the IV
                        binaryWriter.Write(data, iv.Length, data.Length - iv.Length);
                    }
                    var dataBytes = ms.ToArray();
                    return Encoding.UTF8.GetString(dataBytes);
                }
            }
        }
    }
}
