using Microsoft.AspNetCore.Mvc;
using Microsoft.AspNetCore.Mvc.Filters;
using RadarBackend.Libraries;
using RadarBackend.Models.Local.Security;
using RadarBackend.Models.Output;
using RadarBackend.Security;
using RadarBackend.Services;

namespace RadarBackend.Attributes
{
    [AttributeUsage(AttributeTargets.Method)]
    public class ProductAction(AuthorizationArgumentsType type, string variableNameToCheck) : Attribute, IActionFilter
    {
        public void OnActionExecuted(ActionExecutedContext context) { }

        public void OnActionExecuting(ActionExecutingContext context)
        {
            var authorizationHelper = context.HttpContext.RequestServices.GetService<IAuthorizationHelper>()!;
            var claimHandler = context.HttpContext.RequestServices.GetService<IClaimHandler>()!;
            var membershipService = context.HttpContext.RequestServices.GetService<IMembershipService>()!;
            // If the authorization is on or access is already granted
            if (!authorizationHelper.IsAlreadyAuthorized(context))
            {
                int productId = authorizationHelper.GetProductIdByProductActionType(type, variableNameToCheck, context);
                if (productId == -1)
                {
                    context.Result = new BadRequestObjectResult(
                        new ErrorResponse
                        {
                            Error =
                                "Could not find the related product to check the permissions. Make sure that the record you are trying to access exists.",
                        }
                    );
                    return;
                }
                // Get the permission
                var permission = authorizationHelper.GetPermission(context);
                var currentUserId = claimHandler.GetLoggedInUserId();
                // Get product group permission associated with permission
                var pgpList = membershipService.GetProductGroupsByPermission(permission);
                if (pgpList.Any())
                {
                    foreach (var pgp in pgpList)
                    {
                        var pgu = membershipService.GetProductGroupUserByProductAndGroupAndUser(
                            productId,
                            pgp.ProductGroupId,
                            currentUserId
                        );
                        if (pgu != null)
                        {
                            return;
                        }
                    }
                }
                context.Result = new ForbidResult();
                return;
            }
        }
    }
}
