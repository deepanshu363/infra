using System.Net;

namespace RadarBackend.Exceptions
{
    public interface IRadarException
    {
        LogLevel Severity { get; }
        HttpStatusCode StatusCode { get; }
    }
}
