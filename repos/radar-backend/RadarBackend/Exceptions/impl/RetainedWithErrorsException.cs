using RadarBackend.Models.Output.Build;
using System.Net;

namespace RadarBackend.Exceptions.impl
{
    public class RetainedWithErrorsException : Exception, IRadarException
    {
        public LogLevel Severity => LogLevel.Warning;
        public HttpStatusCode StatusCode => HttpStatusCode.BadRequest;
        public IEnumerable<BuildMilestoneActionDto> Actions { get; set; }
        public RetainedWithErrorsException(IEnumerable<BuildMilestoneActionDto> actions)
            : base()
        {
            Actions = actions;
        }
    }
}
