using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Membership
{
    public class UserGroupModel
    {
        public required int groupId { get; set; }

        [MinLength(1)]
        public required int[] userIds { get; set; }
    }
}
