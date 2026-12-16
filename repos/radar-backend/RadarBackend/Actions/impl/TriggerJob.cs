using RadarBackend.Configuration;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Build;
using RadarBackend.Services;

namespace RadarBackend.Actions.impl
{
    public class TriggerJob(
        IAuthenticationConfiguration authenticationConfiguration,
        IBuildService buildService,
        IBuildSystemJobService buildSystemJobService,
        IComponentService componentService,
        IJenkinsService jenkinsService,
        IJobTriggerConfigService jobTriggerConfigService,
        INotificationService notificationService,
        IProductService productService,
        ILogger<TriggerJob> logger,
        TimeProvider timeProvider
    ) : BaseAction(timeProvider)
    {
        private const string Name = nameof(TriggerJob);

        public override IEnumerable<BuildMilestonesAction> Execute(ActionModel model)
        {
            try
            {
                logger.LogInformation("Trigger job action has started.");
                //Get all configuration for the component
                var configs = jobTriggerConfigService.getJobTriggerConfigsByComponentId(model.ComponentId);
                var component = componentService.getComponentById(model.ComponentId);
                var responses = new List<BuildMilestonesAction>();
                foreach (var config in configs)
                {
                    responses.AddRange(TriggerSingleJob(model, component, config));
                }
                logger.LogInformation("Trigger job action has finished.");
                return responses;
            }
            catch (Exception ex)
            {
                logger.LogError(ex, "Error while triggering job.");
                return Error(Name, ex);
            }
        }

        private IEnumerable<BuildMilestonesAction> TriggerSingleJob(ActionModel model, Component component, JobTriggerConfig config)
        {
            if (config.BuildMilestoneId == model.BuildMilestoneId)
            {
                //Get the job info which needs to be triggered
                var job = buildSystemJobService.GetFlatJob(config.BuildSystemJobId);
                logger.LogInformation($"Triggering job {job.Job.Name}.");

                var status = productService.GetServerStatus(model.ProductId);
                if (status == "none")
                {
                    var error = "The job can't be triggered because there is no server provisioned for the specified product.";
                    logger.LogError(error);
                    return Error(Name, error);
                }
                if (status != "ready")
                {
                    var error = $"The job can't be triggered because the server is at status '{status}'.";
                    logger.LogError(error);
                    return Error(Name, error);
                }

                // Prepare the job details
                var jobDetails = new List<string>
                {
                    job.Product.ProductShortName.Replace(' ', '_'),
                    job.Config.ShortName,
                    job.Job.Name,
                    config.Branch,
                }.Where(part => !string.IsNullOrWhiteSpace(part));

                var parameters = new Dictionary<string, object>();
                foreach (var parameter in config.JobTriggerParameters)
                {
                    parameters.Add(parameter.Key, string.Empty);
                    foreach (var value in parameter.JobTriggerParameterValues.OrderBy(v => v.Seq))
                    {
                        string valueAsString = string.Empty;
                        switch (value.JobParameterConfig.Type)
                        {
                            case "Literal":
                                valueAsString = value.Value;
                                if (string.IsNullOrEmpty(valueAsString))
                                {
                                    // Ignore any empty string literals. They are valid and should not result in an error.
                                    continue;
                                }
                                break;
                            case "BuildReflection":
                                var br = buildService.GetBuildRecordByBuildRecordId(model.BuildRecordId);
                                valueAsString = GetValueFromObject(br, value.JobParameterConfig.ColumnName);
                                break;
                            case "ComponentReflection":
                                var c = componentService.getComponentById(model.ComponentId);
                                valueAsString = GetValueFromObject(c, value.JobParameterConfig.ColumnName);
                                break;
                            case "ComponentConfigReflection":
                                var cc = componentService.GetConfigByComponentId(model.ComponentId);
                                valueAsString = GetValueFromObject(cc, value.JobParameterConfig.ColumnName);
                                break;
                            case "ProductReflection":
                                var p = productService.GetProductById(model.ProductId);
                                valueAsString = GetValueFromObject(p, value.JobParameterConfig.ColumnName);
                                break;
                            default:
                                var error =
                                    "Parameter is not configured correctly. Unknown type: '"
                                    + value.JobParameterConfig.Type
                                    + "'. Failed to trigger job '"
                                    + job.Job.Name
                                    + "'.";
                                logger.LogError(error);
                                SendFailureEmail(component, error);
                                return Error(Name, error);
                        }
                        if (string.IsNullOrEmpty(valueAsString))
                        {
                            var error =
                                "Could not determine the value of parameter '" + parameter.Key + "' for job '" + job.Job.Name + "'.";
                            logger.LogError(error);
                            SendFailureEmail(component, error);
                            return Error(Name, error);
                        }
                        else
                        {
                            parameters[parameter.Key] += valueAsString;
                        }
                    }
                }

                try
                {
                    jenkinsService.TriggerBuild(
                        job.Product.ProductShortName,
                        authenticationConfiguration.OrbitServiceAccountName,
                        jobDetails,
                        parameters
                    );
                }
                catch (Exception e)
                {
                    var componentConfig = componentService.GetConfigByComponentId(component.ComponentId)!;
                    var error =
                        "Failed to trigger job "
                        + job.Product.ProductShortName
                        + "/"
                        + job.Config.ShortName
                        + "/"
                        + job.Job.Name
                        + " on milestone change for component "
                        + componentConfig.ShortName
                        + "/"
                        + component.ComponentVersion;
                    logger.LogError(e, error);
                    SendFailureEmail(component, error);
                    return Error(Name, error);
                }
                logger.LogInformation($"Successfully triggered downstream job '{job.Job.Name}'.");
                return Info(Name, $"Successfully triggered downstream job '{job.Job.Name}'.");
            }
            return new List<BuildMilestonesAction>();
        }

        private static string GetValueFromObject(object model, string propertyName)
        {
            var property = model.GetType().GetProperty(propertyName);
            if (property != null)
            {
                var value = property.GetValue(model);
                if (value != null)
                {
                    return value.ToString();
                }
            }
            return string.Empty;
        }

        private void SendFailureEmail(Component component, string errorMessage)
        {
            notificationService.Notify(component.ProductId, "Trigger Job Failure", new { bodyMessage = errorMessage });
        }
    }
}
