namespace RadarBackend.Models.Local.Notification
{
    /// <summary>
    /// The result of an operation.
    ///
    /// Used as a subset BuildMilestoneAction when returning
    /// information about the execution of an IAction.
    /// </summary>
    public class Result
    {
        /// <summary>
        /// Construct an error result from an Exception.
        /// </summary>
        public Result(Exception e)
        {
            Type = "Error";
            Message = e.Message;
        }

        /// <summary>
        /// Constuct an arbitrary result from a type and message.
        /// </summary>
        public Result(string message, string type = "Info")
        {
            Type = type;
            Message = message;
        }

        /// <summary>
        /// The type of message: "Error", "Warning" or "Info".
        /// </summary>
        public string Type { get; }

        /// <summary>
        /// The message describing the result of the operation.
        /// </summary>
        public string Message { get; }
    }
}
