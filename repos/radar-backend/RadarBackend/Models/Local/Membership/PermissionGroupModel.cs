using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Membership
{
    public class PermissionGroupModel
    {
        public required int groupId { get; set; }

        [MinLength(1)]
        public required string[] permissions { get; set; }
    }
}
