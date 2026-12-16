using Microsoft.AspNetCore.Mvc;
using Microsoft.AspNetCore.Mvc.Filters;

namespace RadarBackend.Filters
{
    public class ValidateModelFilter : ActionFilterAttribute
    {
        public override void OnActionExecuting(ActionExecutingContext context)
        {
            // Check for any null arguments in the action parameters
            if (context.ActionArguments.Any(arg => arg.Value == null))
            {
                context.Result = new BadRequestObjectResult("The received JSON payload is null or you have a syntax error.");
                return;
            }

            // Validate the model state
            if (!context.ModelState.IsValid)
            {
                context.Result = new BadRequestObjectResult(SerializeErrors(context.ModelState));
                return;
            }

            base.OnActionExecuting(context); // Continue to the next filter or action execution
        }

        public static string SerializeErrors(Microsoft.AspNetCore.Mvc.ModelBinding.ModelStateDictionary modelState)
        {
            var response = "One or more errors occurred while validating the model. ";
            response += string.Join(" ", modelState.SelectMany(state => state.Value.Errors.Select(error => SerializeError(error))));
            return response;
        }

        private static string SerializeError(Microsoft.AspNetCore.Mvc.ModelBinding.ModelError error)
        {
            if (!string.IsNullOrEmpty(error.ErrorMessage))
            {
                return error.ErrorMessage;
            }
            else if (error.Exception != null && !string.IsNullOrEmpty(error.Exception.Message))
            {
                return error.Exception.Message;
            }
            else
            {
                return "Unspecified error.";
            }
        }
    }
}
