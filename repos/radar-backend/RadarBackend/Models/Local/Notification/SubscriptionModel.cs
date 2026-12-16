using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Notification
{
    public class SubscriptionModel
    {
        public required int ProductId { get; set; }
        public required int NotificationId { get; set; }

        [MaxLength(255)]
        public string? Email { get; set; }
    }
}
