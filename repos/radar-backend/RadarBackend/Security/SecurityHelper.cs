using System.Security.Claims;
using System.Security.Principal;

namespace RadarBackend.Security
{
    public static class SecurityHelper
    {
        public static string ClaimOfType(this IPrincipal user, string claimType)
        {
            return user.ClaimsOfType(claimType).FirstOrDefault();
        }

        public static IEnumerable<string> ClaimsOfType(this IPrincipal user, string claimType)
        {
            if (!(user.Identity is ClaimsIdentity))
                return new string[0];
            return ((ClaimsIdentity)user.Identity).Claims.Where(c => c.Type.Equals(claimType)).Select(c => c.Value);
        }

        public static List<Claim> GetClaims(this IPrincipal user)
        {
            if (!(user.Identity is ClaimsIdentity))
                return null;
            return ((ClaimsIdentity)user.Identity).Claims.ToList();
        }
    }
}
