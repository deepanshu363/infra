using RadarBackend.Exceptions.impl;
using RadarBackend.Models.Local.Notification;
using RadarBackend.Models.Output.Notification;
using RadarBackend.Repositories;

namespace RadarBackend.Services.impl
{
    public class NotificationService(
        IProductRepository productRepository,
        INotificationRepository notificationRepository,
        IEmailService emailService,
        ILogger<NotificationService> logger
    ) : INotificationService
    {
        /// <summary>
        /// Notify subscribed product DL
        /// </summary>
        /// <param name="productId">The id of the product</param>
        /// <param name="notificationName">The name of the notification</param>
        /// <param name="model">The model for the notification template</param>
        /// <returns>The result of the operation</returns>
        public Result Notify(int productId, string notificationName, object model)
        {
            var product = productRepository.GetProductById(productId);
            if (product == null)
            {
                var error = new NotFoundException("product", productId);
                logger.LogError(error.Message);
                return new Result(error);
            }
            var notification = notificationRepository.GetNotification(notificationName);
            if (notification == null)
            {
                var error = new NotFoundException("notification config", notificationName);
                logger.LogError(error.Message);
                return new Result(error);
            }
            var subscription = notificationRepository.GetSubscription(productId, notification.Id);
            if (subscription == null)
            {
                var message = $"The product '{product.ProductShortName}' is not subscribed to notification '{notificationName}'.";
                logger.LogInformation(message);
                return new Result(message);
            }
            var result = emailService.SendEmail(subscription.Email, notification.Subject, notification.TemplateName, model);
            if (!string.IsNullOrEmpty(result))
            {
                return new Result(result, "Error");
            }
            return new Result("Email notification sent successfully.");
        }

        /// <summary>
        /// Create, update or delete a subscription
        /// </summary>
        /// <param name="productId">The id of the product</param>
        /// <param name="notificationId">The id of the notificaiton</param>
        /// <param name="email">The email for the subscription</param>
        /// <returns>A subscription</returns>
        public SubscriptionDto ManageSubscription(int productId, int notificationId, string? email)
        {
            //Validate
            if (productRepository.GetProductById(productId) == null)
            {
                throw new NotFoundException("product", productId);
            }
            var notification = notificationRepository.GetNotification(notificationId);
            if (notification == null)
            {
                throw new NotFoundException("notification", notificationId);
            }
            if (notificationRepository.GetSubscription(productId, notificationId) == null && string.IsNullOrEmpty(email))
            {
                return SubscriptionDto.Create(new FlatSubscription() { Notification = notification });
            }
            if (!string.IsNullOrEmpty(email))
            {
                string validateError = emailService.ValidateDomains(email);
                if (!string.IsNullOrEmpty(validateError))
                {
                    throw new BadRequestException(validateError);
                }
            }
            return SubscriptionDto.Create(notificationRepository.ManageSubscription(productId, notificationId, email));
        }

        /// <summary>
        /// Get all subscriptions for a product
        /// </summary>
        /// <param name="productId">The id of the product</param>
        /// <returns>A list of subscriptions</returns>
        public IEnumerable<SubscriptionDto> Subscriptions(int productId)
        {
            if (productRepository.GetProductById(productId) == null)
            {
                throw new NotFoundException("product", productId);
            }
            return notificationRepository.GetSubscriptions(productId).Select(SubscriptionDto.Create);
        }
    }
}
