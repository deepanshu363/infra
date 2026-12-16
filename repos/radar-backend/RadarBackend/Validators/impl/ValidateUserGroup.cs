using RadarBackend.Configuration;
using RadarBackend.Models.Local.Validation;
using RadarBackend.Services;

namespace RadarBackend.Validators.impl
{
    public class ValidateUserGroup(IMembershipService membershipService, IRadarConfiguration radarConfiguration) : IValidator
    {
        /// <summary>
        /// Validate that the user performing the build milestone promotion is ROOT or an Orbit Service Account
        /// </summary>
        /// <param name="model">The validator model</param>
        /// <returns>Error message if user is not in necessary group, else empty string</returns>
        public string Validate(ValidatorModel model)
        {
            if (model.BuildRecord.CreatedBy == null)
            {
                return "No user associated with build, cannot promote build milestone";
            }
            foreach (var groupUser in membershipService.GetGroupsByUser((int)model.BuildRecord.CreatedBy))
            {
                foreach (var permission in radarConfiguration.UserPermissionGroups.Split(','))
                {
                    if (groupUser.Group.Name == permission)
                    {
                        return string.Empty;
                    }
                }
            }
            return "This build was created outside Orbit and therefore cannot be promoted to RTQA or higher";
        }
    }
}
