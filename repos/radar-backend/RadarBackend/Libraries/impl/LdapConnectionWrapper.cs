using System.DirectoryServices.Protocols;
using System.Net;
using System.Security.Cryptography.X509Certificates;
using RadarBackend.Models.Entities;

namespace RadarBackend.Libraries.impl
{
    public class LdapConnectionWrapper(IConfiguration configuration) : ILdapConnectionWrapper
    {
        /// <summary>
        /// Authenticate a user against LDAP and return the user object
        /// </summary>
        /// <param name="ldapConfig">The LDAP Server config</param>
        /// <param name="username">The username</param>
        /// <param name="password">The password</param>
        public ISearchResponseWrapper Authenticate(Ldapconfig ldapConfig, string username, string password)
        {
            // Search for the user in ldap using the service account
            var response = Search(ldapConfig, username);
            // Get the common name of the user object
            var commonName = response.GetPropertyValue("cn");
            if (commonName == null)
            {
                throw new LdapException($"User not found in directory '{ldapConfig.Name}'.");
            }
            // Escape scpeial character
            commonName = commonName.Replace(",", "\\,");
            // The credential is the common name from the search response and the user supplied password
            var credential = new NetworkCredential(string.Format(ldapConfig.Username, commonName), password);
            // Authenticate using the user credential against the ldap server
            Bind(ldapConfig, credential).Dispose();
            // Return the search response from above if authentication is successful
            return response;
        }

        /// <summary>
        /// Establish a connection to an LDAP server
        /// </summary>
        /// <param name="ldapConfig">The configuration to use</param>
        /// <param name="credential">The credentails to use</param>
        /// <returns>The LDAP connection</returns>
        private static LdapConnection Bind(Ldapconfig ldapConfig, NetworkCredential credential)
        {
            var connection = new LdapConnection(new LdapDirectoryIdentifier(ldapConfig.Server, ldapConfig.Port), credential);
            connection.SessionOptions.ProtocolVersion = 3;
            if (ldapConfig.Ssl == 1)
            {
                connection.SessionOptions.SecureSocketLayer = true; //use ldaps:// instead of ldap://
                connection.SessionOptions.VerifyServerCertificate = new VerifyServerCertificateCallback(
                    (_, cert) => new X509Certificate2(cert).Verify()
                );
            }
            connection.AuthType = AuthType.Basic;
            connection.Bind();
            return connection;
        }

        /// <summary>
        /// Search for a user in the LDAP directory
        /// </summary>
        /// <param name="ldapConfig">The configuration to use</param>
        /// <param name="username">The user to search for</param>
        /// <returns>The LDAP search response</returns>
        private SearchResponseWrapper Search(Ldapconfig ldapConfig, string username)
        {
            var credential = GetCredential(ldapConfig.Credential);
            using (var connection = Bind(ldapConfig, credential))
            {
                var search = string.Format(ldapConfig.Filter, username);
                var request = new SearchRequest(
                    ldapConfig.Userstore,
                    search,
                    SearchScope.Subtree,
                    ldapConfig.LdappropertiesMappings.Select(m => m.Property).ToArray()
                );
                var response = connection.SendRequest(request) as SearchResponse;
                return new SearchResponseWrapper { searchResponse = response };
            }
        }

        /// <summary>
        /// Gets the ldap credentials from the configuration
        /// </summary>
        /// <param name="key">The key of the credential to use</param>
        /// <returns>The credential for ldap</returns>
        private NetworkCredential GetCredential(string key)
        {
            var value = configuration.GetSection("Authentication").GetValue<string>(key);
            if (value == null)
            {
                throw new ArgumentException($"Failed to load LDAP manager credential '{key}'.");
            }
            var username = value.Substring(0, value.IndexOf("|"));
            var password = value.Substring(value.IndexOf("|") + 1);
            return new NetworkCredential(username, password);
        }
    }
}
