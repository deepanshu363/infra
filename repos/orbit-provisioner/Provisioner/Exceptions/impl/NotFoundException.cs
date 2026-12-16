using System.Net;

namespace Provisioner.Exceptions.impl
{
    public class NotFoundException : Exception, IProvisionerException
    {
        public LogLevel Severity => LogLevel.Information;
        public HttpStatusCode StatusCode => HttpStatusCode.NotFound;

        public NotFoundException()
            : base("Not found") { }

        public NotFoundException(string message)
            : base(message) { }

        public NotFoundException(string item, int id)
            : base($"The {item} with id '{id}' was not found.") { }

        public NotFoundException(string item, string name, string property = "name")
            : base($"The {item} with {property} '{name}' was not found.") { }
    }
}
