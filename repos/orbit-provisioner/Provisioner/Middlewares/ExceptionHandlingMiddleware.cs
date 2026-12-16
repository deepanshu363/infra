using System.Net;
using Provisioner.Exceptions;
using Provisioner.Exceptions.impl;
using Provisioner.Models;

namespace Provisioner.Middlewares;

/// <summary>
/// Global middleware for catching unhandled exceptions, logging them dynamically, and formatting HTTP error responses.
/// </summary>
public class ExceptionHandlingMiddleware(
    RequestDelegate next,
    ILogger<ExceptionHandlingMiddleware> logger
)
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
            var code = HttpStatusCode.InternalServerError;
            var message = "Internal server error.";
            if (exception is IProvisionerException radarException)
            {
                code = radarException.StatusCode;
                message = exception.Message;
            }
            LogException(exception.Message, exception);
            context.Response.StatusCode = (int)code;
            await context.Response.WriteAsJsonAsync(
                new ProvisionerError { Message = exception.Message }
            );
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
        if (error is IProvisionerException e)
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
