using Microsoft.AspNetCore.Mvc;
using Microsoft.AspNetCore.Mvc.Filters;
using RadarBackend.Libraries;
using RadarBackend.Security;
using RadarBackend.Services;

namespace RadarBackend.Filters
{
    [AttributeUsage(AttributeTargets.Class)]
    public class AuthorizationFilter : Attribute, IActionFilter
    {
        public void OnActionExecuted(ActionExecutedContext context) { }

        public void OnActionExecuting(ActionExecutingContext context)
        {
            var authorizationHelper = context.HttpContext.RequestServices.GetService<IAuthorizationHelper>()!;
            var claimHandler = context.HttpContext.RequestServices.GetService<IClaimHandler>()!;
            var membershipService = context.HttpContext.RequestServices.GetService<IMembershipService>()!;
            // If authorization is required
            if (HttpMethods.IsPost(context.HttpContext.Request.Method) && !authorizationHelper.IsAllowEveryoneAttributeApplied(context))
            {
                // Get the permission
                var permission = authorizationHelper.GetPermission(context);
                var currentUserId = claimHandler.GetLoggedInUserId();
                // Get groups that the user is in
                var groupsUser = membershipService.GetGroupsByUser(currentUserId);
                // Is user in ROOT? then allow it
                if (groupsUser.Where(g => g.Group.Name == "ROOT").Any())
                {
                    // Allow access
                    context.HttpContext.Items["Authorized"] = true;
                    return;
                }
                // Get list of user groups allowed for that permission
                var groupPermissions = membershipService.GetGroupsByPermission(permission);
                // Any permissions assigned?
                if (groupPermissions.Any())
                {
                    foreach (var gp in groupPermissions)
                    {
                        // If the user is in a allowed group
                        if (groupsUser.Where(gu => gu.GroupId == gp.GroupId).Any())
                        {
                            // Allow access
                            context.HttpContext.Items["Authorized"] = true;
                            return;
                        }
                    }
                }
                // Is it product related?
                if (authorizationHelper.IsProductActionAttributeApplied(context))
                {
                    // Allow access here and product action filter will be applied for further checks
                    return;
                }
                // Forbidden
                context.Result = new ForbidResult();
            }
            // Allow access
            context.HttpContext.Items["Authorized"] = true;
            return;
        }
    }
}
