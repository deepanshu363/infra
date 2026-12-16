using System.Net;

namespace RadarBackend.Exceptions.impl
{
    public class BadRequestException : Exception, IRadarException
    {
        public LogLevel Severity => LogLevel.Information;
        public HttpStatusCode StatusCode => HttpStatusCode.BadRequest;

        public BadRequestException()
            : base("Bad request") { }

        public BadRequestException(string message)
            : base(message) { }
    }
}
