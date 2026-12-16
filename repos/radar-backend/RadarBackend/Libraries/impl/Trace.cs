namespace RadarBackend.Libraries.impl
{
    public class Trace(IHttpContextAccessor contextAccessor) : ITrace
    {
        public string GetTraceId()
        {
            return contextAccessor.HttpContext?.TraceIdentifier ?? Guid.NewGuid().ToString();
        }
    }
}
