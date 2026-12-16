using System.Net;

namespace RadarBackend.Exceptions.impl
{
    public class ForbiddenException : Exception, IRadarException
    {
        public LogLevel Severity => LogLevel.Warning;
        public HttpStatusCode StatusCode => HttpStatusCode.Forbidden;

        public ForbiddenException()
            : base("Forbidden.") { }

        public ForbiddenException(string message)
            : base(message) { }
    }
}
