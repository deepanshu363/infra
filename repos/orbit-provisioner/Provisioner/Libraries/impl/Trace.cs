using Provisioner.Models;

namespace Provisioner.Libraries
{
    public class Trace(IHttpContextAccessor httpContextAccessor) : ITrace
    {
        public string GetRequestId()
        {
            return httpContextAccessor.HttpContext?.TraceIdentifier ?? Guid.NewGuid().ToString();
        }
    }
}
