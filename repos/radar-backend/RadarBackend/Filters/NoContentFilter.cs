using Microsoft.AspNetCore.Mvc;
using Microsoft.AspNetCore.Mvc.Filters;

namespace RadarBackend.Filters
{
    /// <summary>
    /// For legacy backwards compatibility reasons
    /// we want to result 204 for empty responses
    /// </summary>
    public class NoContentFilter : IResultFilter
    {
        public void OnResultExecuted(ResultExecutedContext context) { }

        public void OnResultExecuting(ResultExecutingContext context)
        {
            if (context.Result is EmptyResult)
            {
                context.Result = new NoContentResult();
            }
        }
    }
}
