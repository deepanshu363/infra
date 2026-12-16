using System.ComponentModel.DataAnnotations;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using RadarBackend.Attributes;
using RadarBackend.Filters;
using RadarBackend.Models.Local.Notification;
using RadarBackend.Models.Local.Security;
using RadarBackend.Models.Output;
using RadarBackend.Models.Output.Build;
using RadarBackend.Models.Output.Notification;
using RadarBackend.Services;
using Swashbuckle.AspNetCore.Annotations;

namespace RadarBackend.Controllers
{
    /// <summary>
    /// Notifications controller.
    /// </summary>
    [Authorize]
    [Route("api/[controller]")]
    [Produces("application/json")]
    public class NotificationController(INotificationService notificationService) : BaseController
    {
        /// <summary>
        /// Subscribe a product to a notification
        /// </summary>
        /// <param name="model">Contains product, notification and email for tbe subscription</param>
        [HttpPost("Subscription")]
        [ValidateModelFilter]
        [ProductAction(AuthorizationArgumentsType.ProductIdInModel, "ProductId")]
        [ProducesResponseType(typeof(SubscriptionDto), 200)]
        [SwaggerResponse(404, "Product not found.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Notification not found.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "The email address is not valid", typeof(ErrorResponse))]
        public SubscriptionDto Subscription([Required] SubscriptionModel model) =>
            notificationService.ManageSubscription(model.ProductId, model.NotificationId, model.Email);

        /// <summary>
        /// Get subscriptions
        /// </summary>
        /// <param name="productId">The id of the product</param>
        [HttpGet("Subscriptions")]
        [ProducesResponseType(typeof(IEnumerable<SubscriptionDto>), 200)]
        [SwaggerResponse(404, "Product not found.", typeof(ErrorResponse))]
        public IEnumerable<SubscriptionDto> Subscriptions([Required] int productId) => notificationService.Subscriptions(productId);
    }
}
