using System.Net;

namespace Provisioner.Exceptions
{
    public interface IProvisionerException
    {
        LogLevel Severity { get; }
        HttpStatusCode StatusCode { get; }
    }
}
