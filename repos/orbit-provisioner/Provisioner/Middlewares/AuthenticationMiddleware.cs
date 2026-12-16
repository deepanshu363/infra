using Provisioner.Libraries;

namespace Provisioner.Middlewares
{
    public class AuthenticationMiddleware(RequestDelegate next, ISettings settings)
    {
        public async Task InvokeAsync(HttpContext context)
        {
            var apiToken = settings.ApiToken;
            if (string.IsNullOrEmpty(apiToken))
            {
                throw new ApplicationException(
                    "Application cannot initialize without an api token."
                );
            }
            var authHeader = context.Request.Headers.Authorization.ToString();
            if (string.IsNullOrEmpty(authHeader) || !authHeader.Equals("Bearer " + apiToken))
            {
                context.Response.StatusCode = StatusCodes.Status401Unauthorized;
                return;
            }
            await next(context);
        }
    }
}
