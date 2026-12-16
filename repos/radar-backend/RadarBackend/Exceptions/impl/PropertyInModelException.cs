using System.Net;

namespace RadarBackend.Exceptions.impl
{
    public class PropertyInModelException : Exception, IRadarException
    {
        public LogLevel Severity => LogLevel.Warning;
        public HttpStatusCode StatusCode => HttpStatusCode.BadRequest;

        public PropertyInModelException() { }

        public PropertyInModelException(string message)
            : base(message) { }
    }
}
