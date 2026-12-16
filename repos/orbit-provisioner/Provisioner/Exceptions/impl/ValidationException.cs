using System.Net;

namespace Provisioner.Exceptions.impl
{
    public class ValidationException : Exception, IProvisionerException
    {
        public LogLevel Severity => LogLevel.Information;
        public HttpStatusCode StatusCode => HttpStatusCode.BadRequest;
        public ValidationException(string message)
            : base(message) { }
    }
}
