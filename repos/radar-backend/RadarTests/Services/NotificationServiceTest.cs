using Microsoft.Extensions.Logging;
using NSubstitute;
using RadarBackend.Exceptions.impl;
using RadarBackend.Libraries;
using RadarBackend.Mocks;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Notification;
using RadarBackend.Repositories;
using RadarBackend.Services;
using RadarBackend.Services.impl;

namespace RadarTests.Services
{
    public class NotificationServiceTest
    {
        private class TestBundle
        {
            public required IProductRepository ProductRepository { get; set; }
            public required INotificationRepository NotificationRepository { get; set; }
            public required IEmailService EmailService { get; set; }
            public required ILogger<NotificationService> Logger { get; set; }
            public required NotificationService Service { get; set; }
        }

        private static TestBundle GetBundle()
        {
            var productRepository = Dependencies.GetInstance<IProductRepository>();
            var notificationRepository = Dependencies.GetInstance<INotificationRepository>();
            var emailService = Dependencies.GetInstance<IEmailService>();
            var logger = Dependencies.GetInstance<ILogger<NotificationService>>();
            return new TestBundle
            {
                ProductRepository = productRepository,
                NotificationRepository = notificationRepository,
                EmailService = emailService,
                Logger = logger,
                Service = new NotificationService(productRepository, notificationRepository, emailService, logger),
            };
        }

        [Test]
        public void NotifyProductNotFoundTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.Notify(0, "Test notify", new { });
            JsonAssert.AreEqual(new Result("The product with id '0' was not found.", "Error"), actual);
            bundle.ProductRepository.Received().GetProductById(0);
        }

        [Test]
        public void NotifyNotificationNotFoundTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.Notify(1501, "test notification", new { });
            JsonAssert.AreEqual(new Result("The notification config with name 'test notification' was not found.", "Error"), actual);
            bundle.ProductRepository.Received().GetProductById(1501);
            bundle.NotificationRepository.Received().GetNotification("test notification");
        }

        [Test]
        public void NotifyNotSubscribedTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.Notify(1502, "test notification name", new { });
            JsonAssert.AreEqual(
                new Result("The product 'test product short name 1502' is not subscribed to notification 'test notification name'."),
                actual
            );
            bundle.ProductRepository.Received().GetProductById(1502);
            bundle.NotificationRepository.Received().GetNotification("test notification name");
            bundle.NotificationRepository.Received().GetSubscription(1502, 2701);
        }

        [Test]
        public void NotifySuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.Notify(1501, "test notification name", new { });
            JsonAssert.AreEqual(new Result("Email notification sent successfully."), actual);
            bundle.ProductRepository.Received().GetProductById(1501);
            bundle.NotificationRepository.Received().GetNotification("test notification name");
            bundle.NotificationRepository.Received().GetSubscription(1501, 2701);
            bundle
                .EmailService.Received()
                .SendEmail("test@trellix.com", "test notification subject", "test notification template", Arg.Any<object>());
        }

        [Test]
        public void ManageSubscriptionProductNotFoundTest()
        {
            var bundle = GetBundle();
            Assert.Throws<NotFoundException>(() => bundle.Service.ManageSubscription(0, 321, "test@trest.com"));
            bundle.ProductRepository.Received().GetProductById(0);
        }

        [Test]
        public void ManageSubscriptionNotificationNotFoundTest()
        {
            var bundle = GetBundle();
            Assert.Throws<NotFoundException>(() => bundle.Service.ManageSubscription(1501, 0, "test@trest.com"));
            bundle.ProductRepository.Received().GetProductById(1501);
            bundle.NotificationRepository.Received().GetNotification(0);
        }

        [Test]
        public void ManageSubscriptionEmptyEmailTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.ManageSubscription(1501, 2701, string.Empty);
            JsonAssert.AreEqual(NotificationMocks.GetSubscriptionDto(string.Empty), actual);
            bundle.ProductRepository.Received().GetProductById(1501);
            bundle.NotificationRepository.Received().GetNotification(2701);
            bundle.NotificationRepository.Received().GetSubscription(1501, 2701);
        }

        [Test]
        public void ManageSubscriptionInvalidDomainsTest()
        {
            var bundle = GetBundle();
            Assert.Throws<BadRequestException>(() => bundle.Service.ManageSubscription(1501, 2701, "invalid@trellix.com"));
            bundle.ProductRepository.Received().GetProductById(1501);
            bundle.NotificationRepository.Received().GetNotification(2701);
            bundle.EmailService.Received().ValidateDomains("invalid@trellix.com");
        }

        [Test]
        public void ManageSubscriptionSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.ManageSubscription(1501, 2701, "test@trellix.com");
            JsonAssert.AreEqual(NotificationMocks.GetSubscriptionDto(), actual);
            bundle.ProductRepository.Received().GetProductById(1501);
            bundle.NotificationRepository.Received().GetNotification(2701);
            bundle.EmailService.Received().ValidateDomains("test@trellix.com");
            bundle.NotificationRepository.Received().ManageSubscription(1501, 2701, "test@trellix.com");
        }

        [Test]
        public void SubscriptionsNotFoundTest()
        {
            var bundle = GetBundle();
            Assert.Throws<NotFoundException>(() => bundle.Service.Subscriptions(0));
            bundle.ProductRepository.Received().GetProductById(0);
        }

        [Test]
        public void SubscriptionsSuccessTest()
        {
            var bundle = GetBundle();
            var actual = bundle.Service.Subscriptions(1501);
            JsonAssert.AreEqual(NotificationMocks.GetSubscriptionDtos(), actual);
            bundle.ProductRepository.Received().GetProductById(1501);
            bundle.NotificationRepository.Received().GetSubscriptions(1501);
        }
    }
}
