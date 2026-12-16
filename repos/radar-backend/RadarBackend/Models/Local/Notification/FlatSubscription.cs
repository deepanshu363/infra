using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Local.Notification
{
    public class FlatSubscription
    {
        public Subscription? Subscription { get; set; }
        public required Entities.Notification Notification { get; set; }
    }
}
