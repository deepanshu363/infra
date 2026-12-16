namespace RadarBackend.Libraries.impl
{
    public class SamlResponseWrapper : ISamlResponseWrapper
    {
        private Response _samlResponse;

        /// <summary>
        /// Initialises the SAML response object
        /// </summary>
        /// <param name="cert">The cert to decrypt the response</param>
        /// <param name="samlResponse">The saml Response from the Idp</param>
        public void InitResponse(string cert, string samlResponse)
        {
            _samlResponse = new Response(cert, samlResponse);
        }

        /// <summary>
        /// Get Name Id (Email) from the saml response
        /// </summary>
        /// <returns>The email</returns>
        public string GetNameID()
        {
            return _samlResponse.GetNameID();
        }

        /// <summary>
        /// Get the username from the saml response
        /// </summary>
        /// <returns>The username</returns>
        public string GetUsername()
        {
            return _samlResponse.GetUsername();
        }

        /// <summary>
        /// Get the wwid from the saml response
        /// </summary>
        /// <returns>The wwid</returns>
        public string GetWWID()
        {
            return _samlResponse.GetWWID();
        }

        /// <summary>
        /// Get the cost center from the saml response
        /// </summary>
        /// <returns>The cost center</returns>
        public string GetCostCenter()
        {
            return _samlResponse.GetCostCenter();
        }

        /// <summary>
        /// Get the business group from the saml response
        /// </summary>
        /// <returns>The business group</returns>
        public string GetBusinessGroup()
        {
            return _samlResponse.GetBusinessGroup();
        }

        /// <summary>
        /// Get the business unit from the saml response
        /// </summary>
        /// <returns>The business unit</returns>
        public string GetBusinessUnit()
        {
            return _samlResponse.GetBusinessUnit();
        }

        /// <summary>
        /// Check if the saml response is valid
        /// </summary>
        /// <returns>True if the saml response is valid, else false</returns>
        public bool IsValid()
        {
            return _samlResponse.IsValid();
        }
    }
}
