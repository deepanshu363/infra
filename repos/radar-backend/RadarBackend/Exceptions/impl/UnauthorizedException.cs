using System.Net;

namespace RadarBackend.Exceptions.impl
{
    public class UnauthorizedException : Exception, IRadarException
    {
        public HttpStatusCode StatusCode => HttpStatusCode.Unauthorized;
        public LogLevel Severity => LogLevel.Warning;
        public UnauthorizedException(string? username = null)
            : base(
                string.IsNullOrEmpty(username)
                    ? "Incorrect username or password."
                    : $"Incorrect username or password for user '{username}'."
            ) { }
    }
}
