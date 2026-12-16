using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Membership
{
    public class CreateGroupModel
    {
        [Required(AllowEmptyStrings = false)]
        [StringLength(50)]
        public required string name { get; set; }
    }
}
