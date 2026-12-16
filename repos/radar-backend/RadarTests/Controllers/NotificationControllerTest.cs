using NSubstitute;
using RadarBackend.Controllers;
using RadarBackend.Mocks;
using RadarBackend.Models.Local.Notification;
using RadarBackend.Services;

namespace RadarTests.Controllers
{
    public class NotificationControllerTest
    {
        [Test]
        public void SubscribeTest()
        {
            var subscription = NotificationMocks.GetSubscriptionDto();
            var service = Dependencies.GetInstance<INotificationService>();
            var controller = new NotificationController(service);
            var actual = controller.Subscription(
                new SubscriptionModel
                {
                    ProductId = 1501,
                    Email = "test@example.com",
                    NotificationId = 2701,
                }
            );
            JsonAssert.AreEqual(subscription, actual);
            service.Received().ManageSubscription(1501, 2701, "test@example.com");
        }

        [Test]
        public void SubscriptionsTest()
        {
            var service = Dependencies.GetInstance<INotificationService>();
            var controller = new NotificationController(service);
            var actual = controller.Subscriptions(1501);
            JsonAssert.AreEqual(NotificationMocks.GetSubscriptionDtos(), actual);
            service.Received().Subscriptions(1501);
        }
    }
}
