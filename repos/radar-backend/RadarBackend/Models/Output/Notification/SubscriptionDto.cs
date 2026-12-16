using RadarBackend.Models.Local.Notification;

namespace RadarBackend.Models.Output.Notification
{
    public class SubscriptionDto : Dto<int>
    {
        public int Id { get; set; }
        public required string Name { get; set; }
        public required string Description { get; set; }
        public string? Email { get; set; }

        public override int Identity() => Id;

        public static SubscriptionDto Create(FlatSubscription flatSubs) =>
            new SubscriptionDto
            {
                Id = flatSubs.Notification.Id,
                Name = flatSubs.Notification.Name,
                Description = flatSubs.Notification.Description,
                Email = flatSubs.Subscription?.Email,
            };
    }
}
