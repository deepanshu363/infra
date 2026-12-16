using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using RadarBackend.Models.Output.User;
using RadarBackend.Security;

namespace RadarBackend.Controllers
{
    /// <summary>
    /// Test controller.
    /// </summary>
    [Authorize]
    [Route("api/[controller]")]
    [Produces("application/json")]
    public class UserController(IClaimHandler claimHandler) : BaseController
    {
        /// <summary>Get the username of the current user.</summary>
        /// <returns>Your username.</returns>
        [HttpGet("GetUsername")]
        public UsernameDto GetUsername()
        {
            return new UsernameDto { Username = claimHandler.GetLoggedInUsername() };
        }

        /// <summary>
        /// Get the id of the current user.
        /// </summary>
        /// <returns>Your user id.</returns>
        [HttpGet("GetId")]
        public UserIdDto GetId()
        {
            return new UserIdDto { UserId = claimHandler.GetLoggedInUserId() };
        }
    }
}
