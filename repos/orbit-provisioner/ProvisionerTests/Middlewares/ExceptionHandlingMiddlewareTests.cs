using System.Text.Json;
using Microsoft.AspNetCore.Http;
using Microsoft.Extensions.Logging;
using Provisioner.Exceptions.impl;
using Provisioner.Middlewares;
using Provisioner.Models;

namespace ProvisionerTests.Middlewares
{
    public class ExceptionHandlingMiddlewareTests
    {
        [Test]
        public async Task ReturnsSuccess()
        {
            var mocker = new AutoSubstitute();
            var nextDelegate = mocker.GetSubstituteFor<RequestDelegate>();
            nextDelegate.Invoke(Arg.Any<HttpContext>()).Returns(Task.CompletedTask);
            var middleware = mocker.CreateInstance<ExceptionHandlingMiddleware>();
            var context = new DefaultHttpContext();
            await middleware.InvokeAsync(context);
            await nextDelegate.Received(1).Invoke(context);
            Assert.AreEqual(200, context.Response.StatusCode);
        }

        [Test]
        public async Task ReturnsInternalServerError()
        {
            var mocker = new AutoSubstitute();
            var nextDelegate = mocker.GetSubstituteFor<RequestDelegate>();
            nextDelegate
                .Invoke(Arg.Any<HttpContext>())
                .Returns(Task.FromException(new ApplicationException("oops")));
            var middleware = mocker.CreateInstance<ExceptionHandlingMiddleware>();
            var context = new DefaultHttpContext();
            context.Response.Body = new MemoryStream();
            await middleware.InvokeAsync(context);
            Assert.AreEqual(500, context.Response.StatusCode);
            mocker
                .GetSubstituteFor<ILogger<ExceptionHandlingMiddleware>>()
                .Received(LogLevel.Error, "oops");
            context.Response.Body.Position = 0;
            var content = await new StreamReader(context.Response.Body).ReadToEndAsync();
            StringAssert.Contains("oops", content);
        }

        [Test]
        public async Task ReturnsNotFound()
        {
            var mocker = new AutoSubstitute();
            var nextDelegate = mocker.GetSubstituteFor<RequestDelegate>();
            nextDelegate
                .Invoke(Arg.Any<HttpContext>())
                .Returns(Task.FromException(new NotFoundException()));
            var middleware = mocker.CreateInstance<ExceptionHandlingMiddleware>();
            var context = new DefaultHttpContext();
            context.Response.Body = new MemoryStream();
            await middleware.InvokeAsync(context);
            Assert.AreEqual(404, context.Response.StatusCode);
            mocker
                .GetSubstituteFor<ILogger<ExceptionHandlingMiddleware>>()
                .Received(LogLevel.Information, "Not found");
            context.Response.Body.Position = 0;
            var content = await new StreamReader(context.Response.Body).ReadToEndAsync();
            StringAssert.Contains("Not found", content);
        }

        [Test]
        public async Task ReturnsBadRequest()
        {
            var mocker = new AutoSubstitute();
            var nextDelegate = mocker.GetSubstituteFor<RequestDelegate>();
            nextDelegate
                .Invoke(Arg.Any<HttpContext>())
                .Returns(Task.FromException(new ValidationException("validation failed")));
            var middleware = mocker.CreateInstance<ExceptionHandlingMiddleware>();
            var context = new DefaultHttpContext();
            context.Response.Body = new MemoryStream();
            await middleware.InvokeAsync(context);
            Assert.AreEqual(400, context.Response.StatusCode);
            mocker
                .GetSubstituteFor<ILogger<ExceptionHandlingMiddleware>>()
                .Received(LogLevel.Information, "validation failed");
            context.Response.Body.Position = 0;
            var content = await new StreamReader(context.Response.Body).ReadToEndAsync();
            StringAssert.Contains("validation failed", content);
        }
    }
}
