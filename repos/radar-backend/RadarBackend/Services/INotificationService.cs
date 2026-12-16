using RadarBackend.Models.Local.Notification;
using RadarBackend.Models.Output.Notification;

namespace RadarBackend.Services
{
    public interface INotificationService
    {
        SubscriptionDto ManageSubscription(int productId, int notificationId, string? email);
        IEnumerable<SubscriptionDto> Subscriptions(int productId);
        Result Notify(int productId, string notificationName, object model);
    }
}
