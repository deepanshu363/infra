using Microsoft.AspNetCore.Http;
using Provisioner.Libraries;
using Provisioner.Middlewares;

namespace ProvisionerTests.Middlewares
{
    public class AuthenticationMiddlewareTests
    {
        [Test]
        public void TestInvokeAsync_ApiTokenIsNullOrEmpty()
        {
            var mocker = new AutoSubstitute();
            mocker.GetSubstituteFor<ISettings>().ApiToken.Returns(string.Empty);
            var middleware = mocker.CreateInstance<AuthenticationMiddleware>();
            var ex = Assert.ThrowsAsync<ApplicationException>(async () =>
                await middleware.InvokeAsync(new DefaultHttpContext())
            );
            Assert.AreEqual("Application cannot initialize without an api token.", ex.Message);
        }

        [Test]
        public async Task TestInvokeAsync_AuthHeaderIsEmpty()
        {
            var mocker = new AutoSubstitute();
            mocker.GetSubstituteFor<ISettings>().ApiToken.Returns("test-token");
            var middleware = mocker.CreateInstance<AuthenticationMiddleware>();
            var context = new DefaultHttpContext();
            await middleware.InvokeAsync(context);
            Assert.AreEqual(401, context.Response.StatusCode);
        }

        [Test]
        public async Task TestInvokeAsync_AuthHeaderIsInvalid()
        {
            var mocker = new AutoSubstitute();
            mocker.GetSubstituteFor<ISettings>().ApiToken.Returns("test-token");
            var middleware = mocker.CreateInstance<AuthenticationMiddleware>();
            var context = new DefaultHttpContext();
            context.Request.Headers["Authorization"] = "Bearer invalid-token";
            await middleware.InvokeAsync(context);
            Assert.AreEqual(401, context.Response.StatusCode);
        }

        [Test]
        public async Task TestInvokeAsync_AuthHeaderIsValid()
        {
            var mocker = new AutoSubstitute();
            mocker.GetSubstituteFor<ISettings>().ApiToken.Returns("test-token");
            var middleware = mocker.CreateInstance<AuthenticationMiddleware>();
            var context = new DefaultHttpContext();
            context.Request.Headers["Authorization"] = "Bearer test-token";
            await middleware.InvokeAsync(context);
            Assert.AreEqual(200, context.Response.StatusCode);
            await mocker.GetSubstituteFor<RequestDelegate>().Received(1).Invoke(context);
        }
    }
}
