using System.Text.Json;
using Serilog.Events;
using Serilog.Formatting;
using Serilog.Formatting.Json;

namespace Provisioner.Helpers;

/// <summary>
/// Formats Serilog log events into GCP structured JSON.
/// Flattens custom scopes, enforces camel case keys, and formats HTTP request summaries.
/// </summary>
public class GcpLogFormatter : ITextFormatter
{
    private readonly JsonValueFormatter valueFormatter = new JsonValueFormatter();

    /// <summary>
    /// Formats the log event into a single-line JSON object and writes it to the output stream.
    /// </summary>
    /// <param name="logEvent">The log event to format.</param>
    /// <param name="output">The output stream.</param>
    public void Format(LogEvent logEvent, TextWriter output)
    {
        output.Write("{");
        WriteJsonProperty(output, "message", logEvent.RenderMessage());
        output.Write(",");
        WriteJsonProperty(output, "severity", GetGcpSeverity(logEvent.Level));
        output.Write(",");
        WriteJsonProperty(output, "timestamp", logEvent.Timestamp.ToString("o"));
        if (logEvent.Exception != null)
        {
            output.Write(",");
            WriteJsonProperty(output, "exception", logEvent.Exception.ToString());
        }
        bool isRequestSummaryLog =
            logEvent.Properties.ContainsKey("RequestMethod")
            && logEvent.Properties.ContainsKey("StatusCode")
            && logEvent.Properties.ContainsKey("Elapsed");
        foreach (var property in logEvent.Properties)
        {
            if (
                isRequestSummaryLog
                && (
                    property.Key == "RequestMethod"
                    || property.Key == "RequestPath"
                    || property.Key == "StatusCode"
                    || property.Key == "Elapsed"
                )
            )
            {
                continue;
            }
            output.Write(",");
            var camelCaseKey = ToCamelCase(property.Key);
            output.Write($"\"{camelCaseKey}\":");
            valueFormatter.Format(property.Value, output);
        }
        if (isRequestSummaryLog)
        {
            var method = GetScalarString(logEvent, "RequestMethod");
            var path = GetScalarString(logEvent, "RequestPath");
            var statusCode = GetScalarString(logEvent, "StatusCode");
            var elapsedMs = GetScalarDouble(logEvent, "Elapsed");
            var latency = (elapsedMs / 1000.0).ToString("0.0000") + "s";
            output.Write($",\"httpRequest\":{{");
            output.Write($"\"requestMethod\":{JsonSerializer.Serialize(method)},");
            output.Write($"\"requestUrl\":{JsonSerializer.Serialize(path)},");
            output.Write($"\"status\":{statusCode},");
            output.Write($"\"latency\":{JsonSerializer.Serialize(latency)}");
            output.Write("}");
        }
        output.WriteLine("}");
    }

    /// <summary>
    /// Safely extracts a string value from a log event property.
    /// </summary>
    /// <param name="logEvent">The log event.</param>
    /// <param name="key">The property key to extract.</param>
    /// <returns>The string value or an empty string if not found.</returns>
    private static string GetScalarString(LogEvent logEvent, string key)
    {
        if (logEvent.Properties.TryGetValue(key, out var value) && value is ScalarValue scalar)
            return scalar.Value?.ToString() ?? "";
        return "";
    }

    /// <summary>
    /// Safely extracts a string value from a log event property.
    /// </summary>
    /// <param name="logEvent">The log event.</param>
    /// <param name="key">The property key to extract.</param>
    /// <returns>The string value or an empty string if not found.</returns>
    private static double GetScalarDouble(LogEvent logEvent, string key)
    {
        if (
            logEvent.Properties.TryGetValue(key, out var value)
            && value is ScalarValue scalar
            && scalar.Value is double d
        )
            return d;
        return 0;
    }

    /// <summary>
    /// Maps a log event level to a GCP severity string.
    /// </summary>
    /// <param name="level">The log level.</param>
    /// <returns>A GCP severity string</returns>
    private static string GetGcpSeverity(LogEventLevel level) =>
        level switch
        {
            LogEventLevel.Information => "INFO",
            LogEventLevel.Warning => "WARNING",
            LogEventLevel.Error => "ERROR",
            LogEventLevel.Fatal => "CRITICAL",
            _ => "DEBUG",
        };

    /// <summary>
    /// Writes a safely serialized JSON key-value pair to the output stream.
    /// </summary>
    /// <param name="output">The output stream.</param>
    /// <param name="key">The JSON property key.</param>
    /// <param name="value">The string value to serialize.</param>
    private static void WriteJsonProperty(TextWriter output, string key, string value)
    {
        output.Write($"\"{key}\":");
        output.Write(JsonSerializer.Serialize(value));
    }

    /// <summary>
    /// Converts a string to camelCase format.
    /// </summary>
    /// <param name="key">The string to convert.</param>
    /// <returns>The formatted camelCase string.</returns>
    private static string ToCamelCase(string key)
    {
        if (string.IsNullOrEmpty(key))
            return key;
        if (key.Length == 1)
            return key.ToLowerInvariant();
        return char.ToLowerInvariant(key[0]) + key.Substring(1);
    }
}
