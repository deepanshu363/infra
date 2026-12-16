using System.IdentityModel.Tokens.Jwt;
using System.Security.Claims;
using Microsoft.IdentityModel.Tokens;
using RadarBackend.Configuration;
using RadarBackend.Libraries;
using RadarBackend.Models.Local.Security;

namespace RadarBackend.Services.impl
{
    public class TokenService(IRadarConfiguration radarConfiguration, IBackendHelper backendHelper, TimeProvider timeProvider)
        : ITokenService
    {
        /// <summary>
        /// Issues a JWT token for the requested user.
        /// </summary>
        /// <param name="id">The user id</param>
        /// <param name="name">The user name</param>
        /// <param name="nonExpiring">Whether the token shouold have a short or long expiry</param>
        /// <returns>A JWT token</returns>
        public JsonWebToken GetToken(int id, string name, bool nonExpiring = false)
        {
            var expiry = nonExpiring
                ? timeProvider.GetUtcNow().UtcDateTime.AddYears(10)
                : timeProvider.GetUtcNow().UtcDateTime.AddMinutes(radarConfiguration.TokenExpirationTime);
            var uid = backendHelper.GetRandomString();
            return GetToken(id, name, uid, expiry);
        }

        /// <summary>
        /// Issues a JWT token for the requested service account.
        /// </summary>
        /// <param name="id">The user id</param>
        /// <param name="name">The user name</param>
        /// <param name="uid">A unique token identifier</param>
        /// <returns>A JWT token</returns>
        public JsonWebToken GetToken(int id, string name, string uid)
        {
            var expiry = timeProvider.GetUtcNow().UtcDateTime.AddYears(10);
            return GetToken(id, name, uid, expiry);
        }

        private static JsonWebToken GetToken(int id, string name, string uid, DateTime expiry)
        {
            var secret = Environment.GetEnvironmentVariable("JWT_SECRET");
            if (string.IsNullOrEmpty(secret))
            {
                throw new InvalidOperationException("The JWT_SECRET environment variable is not set.");
            }
            var key = new SymmetricSecurityKey(Convert.FromBase64String(secret));
            var credentials = new SigningCredentials(key, SecurityAlgorithms.HmacSha256);
            var claims = new List<Claim>
            {
                new Claim(ClaimTypes.NameIdentifier, id.ToString()),
                new Claim(ClaimTypes.Name, name),
                new Claim(ClaimTypes.Sid, uid),
            };
            var token = new JwtSecurityToken(issuer: "radar", claims: claims, expires: expiry, signingCredentials: credentials);
            return new JsonWebToken { Token = new JwtSecurityTokenHandler().WriteToken(token), Expiry = expiry };
        }
    }
}
