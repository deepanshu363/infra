using Microsoft.Extensions.Logging;
using NSubstitute;
using NUnit.Framework;

namespace ProvisionerTests;

public static class LoggerSubstituteExtensions
{
    /// <summary>
    /// Asserts that an NSubstitute mocked ILogger received a specific log message.
    /// Throws an assertion exception if the log was not received.
    /// </summary>
    public static void Received<T>(this ILogger<T> logger, LogLevel level, string message)
    {
        var calls = logger.ReceivedCalls().ToList();
        var didLog = calls.Any(call =>
            call.GetMethodInfo().Name == "Log"
            && call.GetArguments().Length > 2
            && call.GetArguments()[0]?.Equals(level) == true
            && call.GetArguments()[2]?.ToString() == message
        );
        if (!didLog)
        {
            var actualLogs = calls
                .Where(c => c.GetMethodInfo().Name == "Log")
                .Select(c =>
                {
                    var args = c.GetArguments();
                    var level = args[0];
                    var msg = args[2]?.ToString() ?? "null";
                    return $"[{level}] \"{msg}\"";
                });

            var logSummary = actualLogs.Any()
                ? string.Join("/n", actualLogs)
                : "No log calls were made at all.";

            Assert.IsTrue(
                didLog,
                $"Expected logger to receive log: \"{message}\"\n"
                    + $"Actual logs received:\n{logSummary}"
            );
        }
        Assert.IsTrue(
            didLog,
            $"Expected logger to receive log with message: \"{message}\", but it did not."
        );
    }
}
