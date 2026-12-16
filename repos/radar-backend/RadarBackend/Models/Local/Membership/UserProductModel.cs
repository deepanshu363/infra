using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Membership
{
    public class UserProductModel
    {
        public required int productId { get; set; }

        [MinLength(1)]
        public required int[] userIds { get; set; }
    }
}
