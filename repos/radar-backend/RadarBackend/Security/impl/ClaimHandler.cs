using System.Security.Claims;

namespace RadarBackend.Security.impl
{
    public class ClaimHandler(IHttpContextAccessor accessor) : IClaimHandler
    {
        private string GetClaimValue(string claimType)
        {
            var context = accessor.HttpContext;
            if (context == null)
            {
                throw new ArgumentNullException("httpContext");
            }
            var user = context.User;
            string result = SecurityHelper.ClaimOfType(user, claimType);
            return result;
        }

        /// <summary>
        /// Returns the user id of the currently logged in user.
        /// </summary>
        /// <returns>The user id of the currently logged in user.</returns>
        public int GetLoggedInUserId()
        {
            return int.Parse(GetClaimValue(ClaimTypes.NameIdentifier));
        }

        /// <summary>
        /// Returns the username of the currently logged in user.
        /// </summary>
        /// <returns>The username of the currently logged in user.</returns>
        public string GetLoggedInUsername()
        {
            return GetClaimValue(ClaimTypes.Name);
        }

        /// <summary>
        /// Returns the token id of the logged in user.
        /// </summary>
        /// <returns>The token id of the logged in user.</returns>
        public string GetTokenId()
        {
            return GetClaimValue(ClaimTypes.Sid);
        }
    }
}
