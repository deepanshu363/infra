using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Notification;
using RadarBackend.Models.Output.Notification;

namespace RadarBackend.Mocks
{
    public class NotificationMocks
    {
        public static SubscriptionDto GetSubscriptionDto(string? email = "test@trellix.com") =>
            new SubscriptionDto
            {
                Id = 2701,
                Email = email,
                Name = "test notification name",
                Description = "test notification description",
            };

        public static IEnumerable<SubscriptionDto> GetSubscriptionDtos() => [GetSubscriptionDto()];

        public static Subscription GetSubscription(string email = "test@trellix.com") =>
            new Subscription { ProductId = 1501, Email = email };

        public static Notification GetNotification() =>
            new Notification
            {
                Id = 2701,
                Name = "test notification name",
                Description = "test notification description",
                Subject = "test notification subject",
                TemplateName = "test notification template",
            };

        public static FlatSubscription GetFlatSubscription(string email = "test@trellix.com") =>
            new FlatSubscription { Subscription = GetSubscription(email), Notification = GetNotification() };

        public static IEnumerable<FlatSubscription> GetFlatSubscriptions() => [GetFlatSubscription()];
    }
}
