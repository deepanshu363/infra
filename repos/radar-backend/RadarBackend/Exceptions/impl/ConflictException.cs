using System.Net;

namespace RadarBackend.Exceptions.impl
{
    public class ConflictException : Exception, IRadarException
    {
        public LogLevel Severity => LogLevel.Warning;
        public HttpStatusCode StatusCode => HttpStatusCode.Conflict;

        public ConflictException(string message)
            : base(message) { }

        public ConflictException(string message, Exception innerException)
            : base(message, innerException) { }
    }
}
