using System.Reflection;
using Microsoft.AspNetCore.Mvc.Controllers;
using Microsoft.AspNetCore.Mvc.Filters;
using RadarBackend.Attributes;
using Serilog;

namespace RadarBackend.Filters
{
    /// <summary>
    /// A global filter that captures request parameters, build record id and product id.
    /// </summary>
    public class LogEnrichmentFilter : ActionFilterAttribute
    {
        /// <summary>
        /// Captures the action parameters, build record id and product id.
        /// This data is used by the logger and to print the request summary.
        /// </summary>
        /// <param name="context">The action executing context.</param>
        public override void OnActionExecuting(ActionExecutingContext context)
        {
            var controller = context.ActionDescriptor.RouteValues["controller"];
            if (controller == null)
            {
                throw new ArgumentNullException("controller");
            }
            var action = context.ActionDescriptor.RouteValues["action"];
            if (action == null)
            {
                throw new ArgumentNullException("action");
            }
            var diagnosticContext = context.HttpContext.RequestServices.GetRequiredService<IDiagnosticContext>();
            diagnosticContext.Set("actionParameters", GetParameters(context), true);
            var buildRecordId = GetBuildRecordId(context);
            if (buildRecordId > 0)
            {
                context.HttpContext.Items["buildRecordId"] = buildRecordId;
            }
            var productId = GetProductId(context);
            if (productId > 0)
            {
                context.HttpContext.Items["productId"] = productId;
            }
            base.OnActionExecuting(context);
        }

        /// <summary>
        /// Extracts and serializes the action parameters, masking any sensitive values.
        /// </summary>
        /// <param name="context">The action executing context.</param>
        /// <returns>A JSON serialized string of the parameters.</returns>
        private static Dictionary<string, object> GetParameters(ActionExecutingContext context)
        {
            try
            {
                var parameters = new Dictionary<string, object>();
                var descriptor = context.ActionDescriptor as ControllerActionDescriptor;
                if (descriptor != null)
                {
                    foreach (var parameterInfo in descriptor.MethodInfo.GetParameters())
                    {
                        context.ActionArguments.TryGetValue(parameterInfo.Name, out var value);
                        var properties = parameterInfo.ParameterType.GetProperties(BindingFlags.Instance | BindingFlags.Public);
                        if (properties == null || properties.All(prop => prop.GetCustomAttribute<MaskValueInLogs>() == null))
                        {
                            parameters.Add(parameterInfo.Name, value);
                        }
                        else
                        {
                            var filtered = new Dictionary<string, object>();
                            foreach (var propertyInfo in properties)
                            {
                                if (propertyInfo.GetCustomAttribute<MaskValueInLogs>() != null)
                                {
                                    filtered.Add(propertyInfo.Name, "******");
                                }
                                else
                                {
                                    filtered.Add(propertyInfo.Name, propertyInfo.GetValue(value));
                                }
                            }
                            parameters.Add(parameterInfo.Name, filtered);
                        }
                    }
                }
                return parameters;
            }
            catch (Exception e)
            {
                return new Dictionary<string, object> { { "Error", "ERROR_PARSING_PARAMETERS" }, { "Message", e.Message } };
            }
        }

        /// <summary>
        /// Extracts the buildRecordId from the request context.
        /// </summary>
        /// <param name="context">The filter context.</param>
        /// <returns>The build record id, or 0 if not found.</returns>
        private static int GetBuildRecordId(FilterContext context) => GetIntegerParameterValueFromRequest(context, "buildRecordId");

        /// <summary>
        /// Extracts the productId from the request context.
        /// </summary>
        /// <param name="context">The filter context.</param>
        /// <returns>The product id, or 0 if not found.</returns>
        private static int GetProductId(FilterContext context) => GetIntegerParameterValueFromRequest(context, "productId");

        /// <summary>
        /// Parses an integer parameter from the request route, arguments, or nested object properties.
        /// </summary>
        /// <param name="context">The filter context.</param>
        /// <param name="name">The name of the parameter to extract.</param>
        /// <returns>The parsed integer value. 0 if parsing fails or the parameter is not found.</returns>
        private static int GetIntegerParameterValueFromRequest(FilterContext context, string name)
        {
            IDictionary<string, object?> arguments;
            if (context is ActionExecutingContext actionContext)
            {
                arguments = actionContext.ActionArguments;
            }
            else if (context is ExceptionContext exceptionContext)
            {
                arguments = exceptionContext.RouteData.Values;
            }
            else
            {
                return 0;
            }
            foreach (var argument in arguments)
            {
                if (argument.Key.Equals(name, StringComparison.OrdinalIgnoreCase))
                {
                    // Try to parse the value of the parameter
                    try
                    {
                        return int.Parse(argument.Value.ToString());
                    }
                    catch
                    {
                        return 0;
                    }
                }
                else if (argument.Value != null)
                {
                    // Check if it's an object with the named property
                    var type = argument.Value.GetType();
                    var property = type.GetProperty(name, BindingFlags.Public | BindingFlags.Instance | BindingFlags.IgnoreCase);
                    if (property != null)
                    {
                        var value = property.GetValue(argument.Value);
                        if (value != null)
                        {
                            // Try to parse the value of the parameter
                            try
                            {
                                return int.Parse(value.ToString());
                            }
                            catch
                            {
                                return 0;
                            }
                        }
                    }
                }
            }
            return 0;
        }
    }
}
