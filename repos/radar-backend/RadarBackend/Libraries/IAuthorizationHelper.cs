using Microsoft.AspNetCore.Mvc;
using Microsoft.AspNetCore.Mvc.Filters;
using RadarBackend.Models.Local.Security;

namespace RadarBackend.Libraries
{
    public interface IAuthorizationHelper
    {
        string GetPermission(ActionContext context);
        bool IsAlreadyAuthorized(ActionContext context);
        bool IsAllowEveryoneAttributeApplied(ActionContext filterContext);
        bool IsProductActionAttributeApplied(ActionContext filterContext);
        int GetProductIdByProductActionType(AuthorizationArgumentsType type, string property, ActionExecutingContext actionContext);
    }
}
