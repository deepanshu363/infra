using System.Reflection;
using Microsoft.AspNetCore.Mvc;
using Microsoft.AspNetCore.Mvc.Controllers;
using Microsoft.AspNetCore.Mvc.Filters;
using RadarBackend.Attributes;
using RadarBackend.Exceptions.impl;
using RadarBackend.Models.Local.Security;
using RadarBackend.Repositories;

namespace RadarBackend.Libraries.impl
{
    public class AuthorizationHelper(
        IBuildRepository buildRepository,
        IBuildSystemJobRepository buildSystemJobRepository,
        IComponentRepository componentRepository,
        IDockerImageRepository dockerImageRepository,
        IJobTriggerConfigRepository jobTriggerConfigRepository,
        IProductRepository productRepository,
        ITestRepository testRepository,
        IInterOpRepository interOpRepository
    ) : IAuthorizationHelper
    {
        /// <summary>
        /// Get the permission from HttpAction Context
        /// </summary>
        /// <param name="context">Http action context</param>
        /// <returns>Permission</returns>
        public string GetPermission(ActionContext context)
        {
            return context.RouteData?.Values["controller"]?.ToString() + "controller/" + context.RouteData?.Values["action"]?.ToString();
        }

        /// <summary>
        /// Checks if access is already granted
        /// </summary>
        /// <param name="context">Http action context</param>
        /// <returns>True if attribute is applied, else false</returns>
        public bool IsAlreadyAuthorized(ActionContext context)
        {
            context.HttpContext.Items.TryGetValue("Authorized", out object? allowAccess);
            if (allowAccess == null)
                return false;
            return true;
        }

        /// <summary>
        /// Checks if custom attribute AllowEveryone is applied to method
        /// </summary>
        /// <param name="context">Http action context</param>
        /// <returns>True if attribute is applied, else false</returns>
        public bool IsAllowEveryoneAttributeApplied(ActionContext context)
        {
            var action = context.ActionDescriptor as ControllerActionDescriptor;
            return action.MethodInfo.GetCustomAttribute<AllowEveryone>() != null;
        }

        /// <summary>
        /// Checks if custom attribute ProductAction is applied to method
        /// </summary>
        /// <param name="context">Http action context</param>
        /// <returns>True if attribute is applied, else false</returns>
        public bool IsProductActionAttributeApplied(ActionContext context)
        {
            var action = context.ActionDescriptor as ControllerActionDescriptor;
            return action.MethodInfo.GetCustomAttribute<ProductAction>() != null;
        }

        /// <summary>
        /// Get value from model by the name of the property
        /// </summary>
        /// <param name="propertyName">The name of the property</param>
        /// <param name="context">The action context</param>
        /// <returns>The value of the property</returns>
        public object GetValueFromModelByPropertyName(string propertyName, ActionExecutingContext context)
        {
            foreach (object model in context.ActionArguments.Values)
            {
                if (model.GetType().GetProperties().Any(p => p.Name.ToLower() == propertyName.ToLower()))
                {
                    var value = model
                        .GetType()
                        .GetProperty(
                            propertyName,
                            BindingFlags.SetProperty | BindingFlags.IgnoreCase | BindingFlags.Public | BindingFlags.Instance
                        )
                        ?.GetValue(model, null);
                    if (value != null)
                    {
                        return value;
                    }
                }
            }
            throw new PropertyInModelException($"Could not get the value of property '{propertyName}'.");
        }

        public int GetProductIdByProductActionType(AuthorizationArgumentsType type, string property, ActionExecutingContext actionContext)
        {
            int productId;
            int helperValue;
            string helperValueString;
            switch (type)
            {
                case AuthorizationArgumentsType.ProductIdInModel:
                    productId = (int)GetValueFromModelByPropertyName(property, actionContext);
                    break;
                case AuthorizationArgumentsType.BuildRecordIdInModel:
                    helperValue = (int)GetValueFromModelByPropertyName(property, actionContext);
                    productId = GetProductIdByBuildRecord(helperValue);
                    break;
                case AuthorizationArgumentsType.ComponentIdInModel:
                    helperValue = (int)GetValueFromModelByPropertyName(property, actionContext);
                    productId = GetProductIdByComponent(helperValue);
                    break;
                case AuthorizationArgumentsType.ComponentConfigIdInModel:
                    helperValue = (int)GetValueFromModelByPropertyName(property, actionContext);
                    productId = GetProductIdByComponentConfigId(helperValue);
                    break;
                case AuthorizationArgumentsType.TestRecordIdInModel:
                    helperValue = (int)GetValueFromModelByPropertyName(property, actionContext);
                    productId = GetProductIdByTestRecordId(helperValue);
                    break;
                case AuthorizationArgumentsType.InterOpTestRecordIdInModel:
                    helperValue = (int)GetValueFromModelByPropertyName(property, actionContext);
                    productId = GetProductIdByInterOpTestRecordId(helperValue);
                    break;
                case AuthorizationArgumentsType.BuildSystemJobIdInModel:
                    helperValue = (int)GetValueFromModelByPropertyName(property, actionContext);
                    productId = GetProductIdByBuildSystemJobId(helperValue);
                    break;
                case AuthorizationArgumentsType.JobTriggerConfigIdInModel:
                    helperValue = (int)GetValueFromModelByPropertyName(property, actionContext);
                    productId = GetProductIdByJobTriggerConfigId(helperValue);
                    break;
                case AuthorizationArgumentsType.ProductNameInModel:
                    helperValueString = (string)GetValueFromModelByPropertyName(property, actionContext);
                    productId = GetProductIdByProductName(helperValueString);
                    break;
                case AuthorizationArgumentsType.DockerImageIdInModel:
                    helperValue = (int)GetValueFromModelByPropertyName(property, actionContext);
                    productId = GetProductIdByDockerImageId(helperValue);
                    break;
                case AuthorizationArgumentsType.ServerIdInModel:
                    helperValue = (int)GetValueFromModelByPropertyName(property, actionContext);
                    productId = GetProductIdByServerId(helperValue);
                    break;
                default:
                    productId = -1;
                    break;
            }
            return productId;
        }

        private int GetProductIdByBuildRecord(int buildRecordId)
        {
            var br = buildRepository.GetBuildRecordByBuildRecordId(buildRecordId);
            if (br != null)
            {
                return br.ProductId;
            }
            return -1;
        }

        private int GetProductIdByComponent(int componentId)
        {
            var c = componentRepository.getComponentById(componentId);
            if (c != null)
            {
                return c.ProductId;
            }
            return -1;
        }

        private int GetProductIdByComponentConfigId(int componentConfigId)
        {
            var c = componentRepository.getComponentConfigById(componentConfigId);
            if (c != null)
            {
                return c.ProductId;
            }
            return -1;
        }

        private int GetProductIdByTestRecordId(int testRecordId)
        {
            return testRepository.GetProductIdForTestRecord(testRecordId);
        }

        private int GetProductIdByInterOpTestRecordId(int testRecordId)
        {
            return interOpRepository.GetProductIdForTestRecord(testRecordId);
        }

        private int GetProductIdByBuildSystemJobId(int jobId)
        {
            var job = buildSystemJobRepository.GetJob(jobId);
            if (job != null)
            {
                return job.Product.ProductId;
            }
            return -1;
        }

        private int GetProductIdByJobTriggerConfigId(int id)
        {
            var config = jobTriggerConfigRepository.getJobTriggerConfigById(id);
            if (config != null)
            {
                var job = buildSystemJobRepository.GetJob(config.BuildSystemJobId);
                if (job != null)
                {
                    return job.Product.ProductId;
                }
            }
            return -1;
        }

        private int GetProductIdByProductName(string name)
        {
            return productRepository.GetProductId(name);
        }

        private int GetProductIdByDockerImageId(int id)
        {
            return dockerImageRepository.GetProductIdForImage(id);
        }

        private int GetProductIdByServerId(int id)
        {
            return productRepository.GetProductIdByServerId(id);
        }
    }
}
