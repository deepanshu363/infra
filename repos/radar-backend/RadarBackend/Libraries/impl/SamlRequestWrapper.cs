using RadarBackend.Configuration;

namespace RadarBackend.Libraries.impl
{
    public class SamlRequestWrapper(IAuthenticationConfiguration configuration) : ISamlRequestWrapper
    {
        private readonly AuthRequest request = new AuthRequest(configuration.EntityId, configuration.SSORadarCallback);

        /// <summary>
        /// Get the redirect URL from the request
        /// </summary>
        /// <param name="samlEndpoint">The SAML endpoint</param>
        /// <param name="relayState">The relay state (Return url)</param>
        /// <returns>The redirect url</returns>
        public string GetRedirectUrl(string samlEndpoint, string relayState)
        {
            return request.GetRedirectUrl(samlEndpoint, relayState);
        }
    }
}
