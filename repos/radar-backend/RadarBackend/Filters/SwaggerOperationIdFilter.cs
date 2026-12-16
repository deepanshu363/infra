using Microsoft.OpenApi.Models;
using Swashbuckle.AspNetCore.SwaggerGen;

namespace RadarBackend.Filters
{
    // Adds the OperationId explicitly to the Swagger API docs.
    // This is added to replicate how the OperationId was set in the
    // older RadarBackend project which generated the documentation using OAS 2.0
    // and had the OperationId set for each API.
    public class SwaggerOperationIdFilter : IOperationFilter
    {
        public void Apply(OpenApiOperation operation, OperationFilterContext context)
        {
            var controller = context.MethodInfo.DeclaringType?.Name.Replace("Controller", "");
            var action = context.MethodInfo.Name;

            operation.OperationId = $"{controller}_{action}";
        }
    }
}
