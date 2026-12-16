using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Notification;

namespace RadarBackend.Repositories
{
    public interface INotificationRepository
    {
        Notification? GetNotification(int id);
        FlatSubscription ManageSubscription(int productId, int notificationId, string? email);
        Subscription? GetSubscription(int productId, int notificationId);
        IEnumerable<FlatSubscription> GetSubscriptions(int productId);
        Notification? GetNotification(string name);
    }
}
