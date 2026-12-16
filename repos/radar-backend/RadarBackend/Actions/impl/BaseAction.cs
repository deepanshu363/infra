using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Build;
using RadarBackend.Models.Local.Notification;

namespace RadarBackend.Actions.impl
{
    /// <summary>
    /// Base implementation for IAction
    /// </summary>
    public abstract class BaseAction(TimeProvider timeProvider) : IAction
    {
        /// <summary>
        /// Required to implement interface, must be over-ridden
        /// in the concrete class implementation
        /// </summary>
        /// <param name="model">The data required to execute the action</param>
        /// <returns>A list of action responses</returns>
        public abstract IEnumerable<BuildMilestonesAction> Execute(ActionModel model);

        /// <summary>
        /// Generic response factory method
        /// </summary>
        /// <param name="Name">The name of the action</param>
        /// <param name="Type">The type of response: "Info", "Warning" or "Error"</param>
        /// <param name="Message">The message for the response</param>
        /// <returns>The generated response</returns>
        protected IEnumerable<BuildMilestonesAction> Response(string Name, string Type, string Message) =>
            new List<BuildMilestonesAction>
            {
                new BuildMilestonesAction
                {
                    Name = Name,
                    Type = Type,
                    Message = Message,
                    Timestamp = timeProvider.GetUtcNow().UtcDateTime,
                },
            };

        /// <summary>
        /// Generic response factory method
        /// </summary>
        /// <param name="name">The name of the action</param>
        /// <param name="result">The result of an operation</param>
        /// <returns>The generated response</returns>
        protected IEnumerable<BuildMilestonesAction> Response(string name, Result result) => Response(name, result.Type, result.Message);

        /// <summary>
        /// Creates an Info response
        /// </summary>
        /// <param name="name">The name of the action</param>
        /// <param name="message">The message for the response</param>
        /// <returns>The generated response</returns>
        protected IEnumerable<BuildMilestonesAction> Info(string name, string message) => Response(name, "Info", message);

        /// <summary>
        /// Creates a Warning response
        /// </summary>
        /// <param name="name">The name of the action</param>
        /// <param name="message">The message for the response</param>
        /// <returns>The generated response</returns>
        protected IEnumerable<BuildMilestonesAction> Warning(string name, string message) => Response(name, "Warning", message);

        /// <summary>
        /// Creates an Error response
        /// </summary>
        /// <param name="name">The name of the action</param>
        /// <param name="message">The message for the response</param>
        /// <returns>The generated response</returns>
        protected IEnumerable<BuildMilestonesAction> Error(string name, string message) => Response(name, "Error", message);

        /// <summary>
        /// Creates an Error response
        /// </summary>
        /// <param name="name">The name of the action</param>
        /// <param name="exception">The exception from which to get the response message</param>
        /// <returns>The generated response</returns>
        protected IEnumerable<BuildMilestonesAction> Error(string name, Exception exception) => Error(name, exception.Message);
    }
}
