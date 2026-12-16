using System.Linq.Expressions;
using RadarBackend.Libraries;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Trigger;
using RadarBackend.Models.Output.Trigger;
using RadarBackend.Repositories;

namespace RadarBackend.Services.impl
{
    public class JobTriggerConfigService(
        IJobTriggerConfigRepository jobTriggerConfigRepository,
        IComponentRepository componentRepository,
        IBuildSystemJobRepository buildSystemJobRepository,
        ITriggerHelper triggerHelper,
        INotificationService notificationService
    ) : IJobTriggerConfigService
    {
        /// <summary>
        /// Get all the job trigger parameter configurations
        /// </summary>
        /// <returns>List of job trigger parameter configurations</returns>
        public IEnumerable<string> getAllParameterConfigs()
        {
            return jobTriggerConfigRepository.getAllParameterConfigs().Where(p => p.ColumnName != null).Select(c => c.Name).ToList();
        }

        /// <summary>
        /// Create a job trigger configuration
        /// </summary>
        /// <param name="model">The new job trigger configuration</param>
        /// <returns>The job trigger configuration</returns>
        public TriggerDto createJobTriggerConfig(CreateTriggerModel model)
        {
            var configs = jobTriggerConfigRepository.getAllParameterConfigs();
            var config = new JobTriggerConfig
            {
                Name = model.Name,
                BuildMilestoneId = model.SourceMilestoneId,
                ComponentId = model.SourceComponentId,
                ComponentConfigId = model.SourceConfigId,
                BuildSystemJobId = model.TargetJobId,
                Branch = model.TargetBranch,
                JobTriggerParameters = triggerHelper.ParseParameters(model.Parameters, configs),
            };
            int id = jobTriggerConfigRepository.createJobTriggerConfig(config);
            return getJobTriggerConfigs(t => t.Trigger.Id == id).Single();
        }

        /// <summary>
        /// Edit job trigger configuration
        /// </summary>
        /// <param name="model">The updated config</param>
        /// <returns>job trigger configuration</returns>
        public TriggerDto editJobtriggerConfig(EditTriggerModel model)
        {
            var configs = jobTriggerConfigRepository.getAllParameterConfigs();
            var config = new JobTriggerConfig
            {
                Id = model.Id,
                Name = model.Name,
                BuildMilestoneId = model.SourceMilestoneId,
                ComponentId = model.SourceComponentId,
                ComponentConfigId = model.SourceConfigId,
                BuildSystemJobId = model.TargetJobId,
                Branch = model.TargetBranch,
                JobTriggerParameters = triggerHelper.ParseParameters(model.Parameters, configs),
            };
            jobTriggerConfigRepository.editJobtriggerConfig(config);
            return getJobTriggerConfigs(t => t.Trigger.Id == model.Id).Single();
        }

        /// <summary>
        /// Get job trigger configurations by component id
        /// </summary>
        /// <param name="componentId">The id of the component</param>
        /// <returns>job trigger configurations</returns>
        public IEnumerable<JobTriggerConfig> getJobTriggerConfigsByComponentId(int componentId)
        {
            return jobTriggerConfigRepository.getJobTriggerConfigsByComponentId(componentId);
        }

        /// <summary>
        /// Check whether job trigger exists
        /// </summary>
        /// <param name="id">The id of the trigger</param>
        /// <returns>True or false</returns>
        public bool Exists(int id)
        {
            return jobTriggerConfigRepository.Exists(id);
        }

        /// <summary>
        /// Check whether job trigger exists
        /// </summary>
        /// <param name="id">The trigger id</param>
        /// <param name="name">The trigger name</param>
        /// <param name="configId">The id of the config to check</param>
        /// <returns>True or false</returns>
        public bool ExistsInProduct(int id, string name, int configId)
        {
            return jobTriggerConfigRepository.ExistsInProduct(id, name, configId);
        }

        /// <summary>
        /// Delete job trigger configuration by id
        /// </summary>
        /// <param name="id">The id of the config</param>
        /// <returns>void</returns>
        public void deleteJobTriggerConfigById(int id)
        {
            jobTriggerConfigRepository.deleteJobTriggerConfigById(id);
        }

        /// <summary>
        /// Delete job trigger configuration by job id
        /// </summary>
        /// <param name="jobId">The id of the job</param>
        /// <returns>void</returns>
        public void deleteJobtriggerConfigByJobId(int jobId)
        {
            //Send an email for each component
            var job = buildSystemJobRepository.GetJob(jobId);
            string jobInfo = job.Product.ProductShortName + " -> " + job.Config.ShortName + "-> " + job.Job.Name;
            string emailBody = "The following job trigger configuration has been removed due to deletion of the job (" + jobInfo + "):\n";

            var configs = jobTriggerConfigRepository.getJobTriggerConfigByJobId(jobId);
            jobTriggerConfigRepository.deleteJobtriggerConfigByJobId(jobId);
            ComponentConfig componentConfig = null;
            foreach (var config in configs)
            {
                if (componentConfig != null && componentConfig.Id != config.ComponentConfigId)
                {
                    notificationService.Notify(componentConfig.ProductId, "Delete job trigger config", new { bodyMessage = emailBody });

                    emailBody = "The following job trigger configuration has been removed due to deletion of the job (" + jobInfo + "):\n";
                }
                if (componentConfig == null || componentConfig.Id != config.ComponentConfigId)
                {
                    emailBody += "\n\n";
                    componentConfig = componentRepository.getComponentConfigById(config.ComponentConfigId);
                    emailBody += "Component: " + componentConfig.LongName + "\n";
                    emailBody += "------\n";
                }
                emailBody += config.Name + "\n";
            }

            notificationService.Notify(componentConfig.ProductId, "Delete job trigger config", new { bodyMessage = emailBody });
        }

        /// <summary>
        /// Check if there are any configuration related to a job
        /// </summary>
        /// <param name="jobId">The id of the job</param>
        /// <returns>True if any, else false</returns>
        public bool anyJobTriggerConfigByJobId(int jobId)
        {
            return jobTriggerConfigRepository.anyJobTriggerConfigByJobId(jobId);
        }

        /// <summary>
        /// Get triggers by arbitrary predicate
        /// </summary>
        /// <param name="predicate">The filter to apply to the list of triggers</param>
        /// <returns>A list of triggers</returns>
        public IEnumerable<TriggerDto> getJobTriggerConfigs(Expression<Func<FlatTrigger, bool>> predicate)
        {
            return jobTriggerConfigRepository
                .getJobTriggerConfigs(predicate)
                .GroupBy(
                    t => TriggerDto.Create(t),
                    (trigger, group) =>
                    {
                        trigger.AddParameters(group);
                        return trigger;
                    }
                );
        }

        /// <summary>
        /// Get job trigger configurations by product id
        /// </summary>
        /// <param name="productId">The id of the product</param>
        /// <returns>A list of triggers</returns>
        public IEnumerable<TriggerDto> getJobTriggerConfigsByProductId(int productId) =>
            getJobTriggerConfigs(t => t.TargetConfig.ProductId == productId);
    }
}
