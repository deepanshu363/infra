using RadarBackend.Security;
using Serilog.Core;
using Serilog.Events;

namespace RadarBackend.Middlewares
{
    /// <summary>
    /// Enriches Serilog log events with Orbit-specific context, including build, product, and user details.
    /// </summary>
    public class LogEventEnricher(IHttpContextAccessor contextAccessor) : ILogEventEnricher
    {
        /// <summary>
        /// Injects contextual properties and user claims into the log event if they are present in the current HTTP context.
        /// </summary>
        /// <param name="logEvent">The log event to enrich.</param>
        /// <param name="propertyFactory">The factory used to create log properties.</param>
        public void Enrich(LogEvent logEvent, ILogEventPropertyFactory propertyFactory)
        {
            var context = contextAccessor.HttpContext;
            if (context != null)
            {
                if (context.Items["buildRecordId"] is int buildRecordId)
                {
                    logEvent.AddPropertyIfAbsent(propertyFactory.CreateProperty("buildRecordId", buildRecordId));
                }
                if (context.Items["productId"] is int productId)
                {
                    logEvent.AddPropertyIfAbsent(propertyFactory.CreateProperty("productId", productId));
                }
                var claimHandler = context.RequestServices.GetRequiredService<IClaimHandler>();
                int userId;
                try
                {
                    userId = claimHandler.GetLoggedInUserId();
                }
                catch
                {
                    userId = 0;
                }
                if (userId > 0)
                {
                    logEvent.AddPropertyIfAbsent(propertyFactory.CreateProperty("userId", userId));
                }
                var userName = claimHandler.GetLoggedInUsername();
                if (!string.IsNullOrEmpty(userName))
                {
                    logEvent.AddPropertyIfAbsent(propertyFactory.CreateProperty("userName", userName));
                }
                var tokenId = claimHandler.GetTokenId();
                if (!string.IsNullOrEmpty(tokenId))
                {
                    logEvent.AddPropertyIfAbsent(propertyFactory.CreateProperty("tokenId", tokenId));
                }
            }
        }
    }
}
