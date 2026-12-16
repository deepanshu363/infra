using Microsoft.AspNetCore.Mvc;
using Microsoft.AspNetCore.Mvc.Abstractions;

namespace RadarBackend.Helpers
{
    /// <summary>
    /// This class is used to wrap an HttpResponseMessage,
    /// so that it can be returned from a controller
    /// method as an IActionResult.
    /// </summary>
    /// <param name="message">The http response message to proxy</param>
    public class HttpResponseMessageResult(HttpResponseMessage message) : IActionResult
    {
        public async Task ExecuteResultAsync(ActionContext context)
        {
            var response = context.HttpContext.Response;
            using (message)
            {
                response.StatusCode = (int)message.StatusCode;
                foreach (var header in message.Headers)
                {
                    response.Headers[header.Key] = header.Value.ToArray();
                }
                foreach (var header in message.Content.Headers)
                {
                    response.Headers[header.Key] = header.Value.ToArray();
                }
                await message.Content.CopyToAsync(response.Body);
            }
        }

        /// <summary>
        /// Get a mock action context for use in unit tests
        /// </summary>
        /// <returns>The mock action context</returns>
        public ActionContext GetMockActionContext()
        {
            var context = new DefaultHttpContext();
            context.Response.Body = new MemoryStream();
            return new ActionContext
            {
                HttpContext = context,
                RouteData = new RouteData(),
                ActionDescriptor = new ActionDescriptor(),
            };
        }
    }
}
