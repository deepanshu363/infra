using Microsoft.AspNetCore.Http;

namespace IssueToken
{
    internal class FakeContextAccessor : IHttpContextAccessor
    {
        public HttpContext? HttpContext
        {
            get => new DefaultHttpContext();
            set => throw new NotImplementedException();
        }
    }
}
