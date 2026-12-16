using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Membership
{
    public class UpdateProductUserModel
    {
        public required int groupId { get; set; }
        public required int userId { get; set; }
        public required int productId { get; set; }
    }
}
