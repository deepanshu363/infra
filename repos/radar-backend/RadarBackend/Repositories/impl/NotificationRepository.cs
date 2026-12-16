using Microsoft.EntityFrameworkCore;
using RadarBackend.Data;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Notification;
using RadarBackend.Security;

namespace RadarBackend.Repositories.impl
{
    public class NotificationRepository(BaseContext context, TimeProvider timeProvider, IClaimHandler claimHandler)
        : INotificationRepository
    {
        /// <summary>
        /// Get a notification
        /// </summary>
        /// <param name="id">The id of the notification</param>
        /// <returns>A notification</returns>
        public Notification? GetNotification(int id)
        {
            return context.Notifications.AsNoTracking().SingleOrDefault(n => n.Id == id);
        }

        /// <summary>
        /// Create, update or delete a subscription
        /// </summary>
        /// <param name="productId">The id of the product</param>
        /// <param name="notificationId">The id of the notification</param>
        /// <param name="email">The email for the notification</param>
        /// <returns>A flat subscription object</returns>
        public FlatSubscription ManageSubscription(int productId, int notificationId, string? email)
        {
            var now = timeProvider.GetUtcNow().UtcDateTime;
            var currentUserId = claimHandler.GetLoggedInUserId();
            var notification = context.Notifications.AsNoTracking().Single(n => n.Id == notificationId);
            var sub = context.Subscriptions.SingleOrDefault(s => s.ProductId == productId && s.NotificationId == notificationId);
            //If it exists and email is null then unsubscribe
            if (sub != null && string.IsNullOrEmpty(email))
            {
                context.Subscriptions.Remove(sub);
                sub = null;
            }
            //If it exists and email is provided update the subscription
            else if (sub != null && !string.IsNullOrEmpty(email))
            {
                sub.Email = email;
                sub.UpdatedBy = currentUserId;
                sub.UpdatedOn = now;
            }
            //If it does not exist then create the subscription
            else
            {
                sub = new Subscription
                {
                    ProductId = productId,
                    NotificationId = notificationId,
                    Email = email,
                    CreatedBy = currentUserId,
                    CreatedOn = now,
                    UpdatedBy = currentUserId,
                    UpdatedOn = now,
                };
                context.Subscriptions.Add(sub);
            }
            context.SaveChanges();
            return new FlatSubscription { Subscription = sub, Notification = notification };
        }

        /// <summary>
        /// Get a subscription
        /// </summary>
        /// <param name="productId">The id of the product</param>
        /// <param name="notificationId">The id of the notification</param>
        /// <returns>A flat subscription</returns>
        public Subscription? GetSubscription(int productId, int notificationId)
        {
            return context
                .Subscriptions.AsNoTracking()
                .SingleOrDefault(s => s.ProductId == productId && s.NotificationId == notificationId);
        }

        /// <summary>
        /// Get product subscription
        /// </summary>
        /// <param name="productId">The id of the product</param>
        /// <returns>A list of flat subscription objects</returns>
        public IEnumerable<FlatSubscription> GetSubscriptions(int productId)
        {
            return (
                from Notification in context.Notifications.AsNoTracking()
                join Sub in context.Subscriptions.AsNoTracking().Where(s => s.ProductId == productId)
                    on Notification.Id equals Sub.NotificationId
                    into subs
                from Sub in subs.DefaultIfEmpty()
                select new FlatSubscription { Subscription = Sub, Notification = Notification }
            ).ToList();
        }

        /// <summary>
        /// Get a notification
        /// </summary>
        /// <param name="name">The name of the notification</param>
        /// <returns>A notification</returns>
        public Notification? GetNotification(string name)
        {
            return context.Notifications.AsNoTracking().SingleOrDefault(n => n.Name == name);
        }
    }
}
