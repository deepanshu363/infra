using System.Net;
using RadarBackend.Configuration;
using RadarBackend.Exceptions;
using RadarBackend.Exceptions.impl;

namespace RadarBackend.Middlewares;

/// <summary>
/// Global middleware for catching unhandled exceptions, logging them dynamically, and formatting HTTP error responses.
/// </summary>
public class ExceptionHandlingMiddleware(RequestDelegate next, ILogger<ExceptionHandlingMiddleware> logger)
{
    /// <summary>
    /// Intercepts the HTTP request to catch and handle any exceptions thrown by downstream middleware or controllers.
    /// </summary>
    /// <param name="context">The current HTTP context.</param>
    public async Task InvokeAsync(HttpContext context)
    {
        try
        {
            await next(context);
        }
        catch (Exception exception)
        {
            var configuration = context.RequestServices.GetRequiredService<IRadarConfiguration>();
            object message;
            if (configuration.IsProd)
            {
                message = new { Error = exception.Message };
            }
            else
            {
                message = new { Error = exception.Message, Stack = exception.StackTrace };
            }
            var code = HttpStatusCode.InternalServerError;
            if (exception is RetainedWithErrorsException retainedWithErrorsException)
            {
                LogException("Retained with errors.", exception);
                code = HttpStatusCode.BadRequest;
                message = retainedWithErrorsException.Actions;
            }
            else if (!configuration.IsProd && exception is WebException webException)
            {
                LogException("Web exception.", webException);
                var webResponse = webException.Response;
                if (webResponse != null)
                {
                    using var reader = new StreamReader(webResponse.GetResponseStream());
                    message = new
                    {
                        Error = exception.Message,
                        Response = reader.ReadToEnd(),
                        Stack = exception.StackTrace,
                    };
                }
            }
            else if (exception is IRadarException radarException)
            {
                LogException(exception.Message, exception);
                code = radarException.StatusCode;
            }
            else
            {
                LogException("Internal server error.", exception);
            }
            var response = context.Response;
            response.StatusCode = (int)code;
            await response.WriteAsJsonAsync(message);
        }
    }

    /// <summary>
    /// Logs an exception at the appropriate severity level based on its type.
    /// </summary>
    /// <param name="message">The log message.</param>
    /// <param name="error">The exception to log.</param>
    private void LogException(string message, Exception error)
    {
        var severity = LogLevel.Error;
        if (error is IRadarException e)
        {
            severity = e.Severity;
        }
        if (severity == LogLevel.Information)
        {
            logger.LogInformation(error, message);
        }
        else if (severity == LogLevel.Warning)
        {
            logger.LogWarning(error, message);
        }
        else
        {
            logger.LogError(error, message);
        }
    }
}
