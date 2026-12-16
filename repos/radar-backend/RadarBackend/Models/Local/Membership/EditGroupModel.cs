using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Membership
{
    public class EditGroupModel
    {
        public required int groupId { get; set; }

        [Required(AllowEmptyStrings = false)]
        [StringLength(50)]
        public required string name { get; set; }
    }
}
