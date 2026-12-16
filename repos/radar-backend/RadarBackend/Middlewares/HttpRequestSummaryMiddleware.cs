using Serilog;

namespace RadarBackend.Middlewares
{
    /// <summary>
    /// Middleware that captures HTTP request headers and adds them to the Serilog diagnostic context for the request summary log.
    /// </summary>
    public class HttpRequestSummaryMiddleware(RequestDelegate next)
    {
        /// <summary>
        /// Extracts header values (User-Agent, Referer, X-Real-IP) and attaches them to the current diagnostic context.
        /// </summary>
        /// <param name="context">The HTTP context.</param>
        /// <param name="diagnosticContext">The Serilog diagnostic context.</param>
        public async Task InvokeAsync(HttpContext context, IDiagnosticContext diagnosticContext)
        {
            var request = context.Request;
            var headers = request.Headers;
            if (headers != null)
            {
                diagnosticContext.Set("userAgent", headers.UserAgent.ToString());
                diagnosticContext.Set("referer", headers.Referer.ToString());
                diagnosticContext.Set("remoteIp", headers["X-Real-IP"].ToString());
            }
            await next(context);
        }
    }
}
