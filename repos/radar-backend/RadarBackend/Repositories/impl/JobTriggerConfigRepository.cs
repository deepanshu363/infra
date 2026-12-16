using System.Linq.Expressions;
using Microsoft.EntityFrameworkCore;
using RadarBackend.Data;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Trigger;

namespace RadarBackend.Repositories.impl
{
    public class JobTriggerConfigRepository(BaseContext context) : IJobTriggerConfigRepository
    {
        /// <summary>
        /// Get all the job trigger parameter configurations
        /// </summary>
        /// <returns>List of job trigger parameter configurations</returns>
        public IEnumerable<JobTriggerParameterConfig> getAllParameterConfigs()
        {
            return context.JobTriggerParameterConfigs.AsNoTracking().ToList();
        }

        /// <summary>
        /// Get job trigger configurations by component id
        /// </summary>
        /// <param name="componentId">The id of the component</param>
        /// <returns>job trigger configurations</returns>
        public IEnumerable<JobTriggerConfig> getJobTriggerConfigsByComponentId(int componentId)
        {
            return context
                .JobTriggerConfigs.AsNoTracking()
                .Include(i => i.JobTriggerParameters)
                    .ThenInclude(i => i.JobTriggerParameterValues)
                        .ThenInclude(i => i.JobParameterConfig)
                .Where(t =>
                    // If trigger specifies a component id, match it exactly
                    t.ComponentId != null
                        && t.ComponentId == componentId
                    ||
                    // Or, if the trigger does not specify a component id, match all the components that are part of the trigger's component config
                    t.ComponentId == null
                        && t.ComponentConfig.Components.Select(c => c.ComponentId).Contains(componentId)
                )
                .AsSplitQuery()
                .ToList();
        }

        /// <summary>
        /// Get  job trigger configurations by id
        /// </summary>
        /// <param name="id">The id of the config</param>
        /// <returns>job trigger configuration</returns>
        public JobTriggerConfig? getJobTriggerConfigById(int id)
        {
            return context.JobTriggerConfigs.AsNoTracking().SingleOrDefault(c => c.Id == id);
        }

        /// <summary>
        /// Check whether job trigger exists
        /// </summary>
        /// <param name="id">The id of the trigger</param>
        /// <returns>True or false</returns>
        public bool Exists(int id)
        {
            return context.JobTriggerConfigs.Any(t => t.Id == id);
        }

        /// <summary>
        /// Check whether job trigger exists
        /// </summary>
        /// <param name="id">The trigger id</param>
        /// <param name="name">The trigger name</param>
        /// <param name="configId">The id of the product to check</param>
        /// <returns>True or false</returns>
        public bool ExistsInProduct(int id, string name, int configId)
        {
            return context.JobTriggerConfigs.Any(t =>
                t.ComponentConfig.Product.ComponentConfigs.Select(c => c.Id).Contains(configId)
                && t.Name.ToLower() == name.ToLower()
                && t.Id != id
            );
        }

        /// <summary>
        /// Create a job trigger configuration
        /// </summary>
        /// <param name="jobTriggerConfig">The new job trigger configuration</param>
        /// <returns>The job trigger id</returns>
        public int createJobTriggerConfig(JobTriggerConfig jobTriggerConfig)
        {
            //Save the object
            context.JobTriggerConfigs.Add(jobTriggerConfig);
            context.SaveChanges();
            //Return the id
            return jobTriggerConfig.Id;
        }

        /// <summary>
        /// Edit job trigger configuration
        /// </summary>
        /// <param name="jobTriggerConfig">The updated config</param>
        /// <returns>job trigger configuration</returns>
        public void editJobtriggerConfig(JobTriggerConfig jobTriggerConfig)
        {
            var updateConfig = context
                .JobTriggerConfigs.Include(i => i.JobTriggerParameters)
                    .ThenInclude(i => i.JobTriggerParameterValues)
                .Single(j => j.Id == jobTriggerConfig.Id);
            //Delete all params and values
            foreach (var param in updateConfig.JobTriggerParameters)
            {
                context.JobTriggerParameterValues.RemoveRange(param.JobTriggerParameterValues);
            }
            context.JobTriggerParameters.RemoveRange(updateConfig.JobTriggerParameters);
            //Set new values
            updateConfig.Name = jobTriggerConfig.Name;
            updateConfig.ComponentId = jobTriggerConfig.ComponentId;
            updateConfig.ComponentConfigId = jobTriggerConfig.ComponentConfigId;
            updateConfig.BuildSystemJobId = jobTriggerConfig.BuildSystemJobId;
            updateConfig.BuildMilestoneId = jobTriggerConfig.BuildMilestoneId;
            updateConfig.Branch = jobTriggerConfig.Branch;
            updateConfig.JobTriggerParameters = jobTriggerConfig.JobTriggerParameters;
            //Commit
            context.SaveChanges();
        }

        /// <summary>
        /// Delete job trigger configuration by id
        /// </summary>
        /// <param name="id">The id of the config</param>
        /// <returns>void</returns>
        public void deleteJobTriggerConfigById(int id)
        {
            var config = context
                .JobTriggerConfigs.Include(i => i.JobTriggerParameters)
                    .ThenInclude(i => i.JobTriggerParameterValues)
                .Single(j => j.Id == id);
            //Delete all params and values
            foreach (var param in config.JobTriggerParameters)
            {
                context.JobTriggerParameterValues.RemoveRange(param.JobTriggerParameterValues);
            }
            context.JobTriggerParameters.RemoveRange(config.JobTriggerParameters);
            //Delete config
            context.JobTriggerConfigs.Remove(config);
            //Submit
            context.SaveChanges();
        }

        /// <summary>
        /// Delete job trigger configuration by job id
        /// </summary>
        /// <param name="jobId">The id of the job</param>
        /// <returns>void</returns>
        public void deleteJobtriggerConfigByJobId(int jobId)
        {
            var configs = context
                .JobTriggerConfigs.Include(i => i.JobTriggerParameters)
                    .ThenInclude(i => i.JobTriggerParameterValues)
                .Where(j => j.BuildSystemJobId == jobId)
                .ToList();
            foreach (var config in configs)
            {
                //Delete all params and values
                foreach (var param in config.JobTriggerParameters)
                {
                    context.JobTriggerParameterValues.RemoveRange(param.JobTriggerParameterValues);
                }
                context.JobTriggerParameters.RemoveRange(config.JobTriggerParameters);
            }
            //Delete configs
            context.JobTriggerConfigs.RemoveRange(configs);
            //Submit
            context.SaveChanges();
        }

        /// <summary>
        /// Check if there are any configuration related to a job
        /// </summary>
        /// <param name="jobId">The id of the job</param>
        /// <returns>True if any, else false</returns>
        public bool anyJobTriggerConfigByJobId(int jobId)
        {
            return context.JobTriggerConfigs.Any(j => j.BuildSystemJobId == jobId);
        }

        /// <summary>
        /// Get  job trigger configurations by job id
        /// </summary>
        /// <param name="jobId">The id of the job</param>
        /// <returns>job trigger configurations</returns>
        public IEnumerable<JobTriggerConfig> getJobTriggerConfigByJobId(int jobId)
        {
            return context
                .JobTriggerConfigs.AsNoTracking()
                .Where(c => c.BuildSystemJobId == jobId)
                .OrderBy(c => c.ComponentConfigId)
                .ToList();
        }

        /// <summary>
        /// Get triggers by arbitrary predicate
        /// </summary>
        /// <param name="predicate">The filter to apply to the list of triggers</param>
        /// <returns>A list of triggers</returns>
        public IEnumerable<FlatTrigger> getJobTriggerConfigs(Expression<Func<FlatTrigger, bool>> predicate)
        {
            return (
                from Trigger in context.JobTriggerConfigs.AsNoTracking()

                join SourceConfigs in context.ComponentConfigs.AsNoTracking()
                    on Trigger.ComponentConfigId equals SourceConfigs.Id
                    into Join1
                from SourceConfig in Join1.DefaultIfEmpty()

                join SourceComponents in context.Components.AsNoTracking()
                    on Trigger.ComponentId equals SourceComponents.ComponentId
                    into Join2
                from SourceComponent in Join2.DefaultIfEmpty()

                join SourceProducts in context.Products.AsNoTracking() on SourceConfig.ProductId equals SourceProducts.ProductId into Join3
                from SourceProduct in Join3.DefaultIfEmpty()

                join TargetJobs in context.BuildSystemJobs.AsNoTracking() on Trigger.BuildSystemJobId equals TargetJobs.Id into Join4
                from TargetJob in Join4.DefaultIfEmpty()

                join SourceMilestones in context.BuildMilestones.AsNoTracking()
                    on Trigger.BuildMilestoneId equals SourceMilestones.BuildMilestoneId
                    into Join5
                from SourceMilestone in Join5.DefaultIfEmpty()

                join TargetConfigs in context.ComponentConfigs.AsNoTracking()
                    on TargetJob.ComponentConfigId equals TargetConfigs.Id
                    into Join6
                from TargetConfig in Join6.DefaultIfEmpty()

                join Parameters in context.JobTriggerParameters.AsNoTracking() on Trigger.Id equals Parameters.JobTriggerConfigId into Join7
                from Parameter in Join7.DefaultIfEmpty()

                join ParameterValues in context.JobTriggerParameterValues.AsNoTracking()
                    on Parameter.Id equals ParameterValues.JobTriggerParameterId
                    into Join8
                from ParameterValue in Join8.DefaultIfEmpty()

                join ParameterConfigs in context.JobTriggerParameterConfigs.AsNoTracking()
                    on ParameterValue.JobParameterConfigId equals ParameterConfigs.Id
                    into Join9
                from ParameterConfig in Join9.DefaultIfEmpty()

                select new FlatTrigger
                {
                    Trigger = Trigger,
                    SourceProduct = SourceProduct,
                    SourceConfig = SourceConfig,
                    SourceComponent = SourceComponent,
                    SourceMilestone = SourceMilestone,
                    TargetConfig = TargetConfig,
                    TargetJob = TargetJob,
                    Parameter = Parameter,
                    ParameterValue = ParameterValue,
                    ParameterConfig = ParameterConfig,
                }
            )
                // apply predicate before loading the results into memory
                .Where(predicate)
                .ToList();
        }
    }
}
