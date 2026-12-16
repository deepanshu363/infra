using System.Linq.Expressions;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Trigger;

namespace RadarBackend.Repositories
{
    public interface IJobTriggerConfigRepository
    {
        IEnumerable<JobTriggerParameterConfig> getAllParameterConfigs();
        IEnumerable<JobTriggerConfig> getJobTriggerConfigsByComponentId(int componentId);
        JobTriggerConfig? getJobTriggerConfigById(int id);
        bool Exists(int id);
        bool ExistsInProduct(int id, string name, int componentId);
        int createJobTriggerConfig(JobTriggerConfig jobTriggerConfig);
        void editJobtriggerConfig(JobTriggerConfig jobTriggerConfig);
        void deleteJobTriggerConfigById(int id);
        void deleteJobtriggerConfigByJobId(int jobId);
        bool anyJobTriggerConfigByJobId(int jobId);
        IEnumerable<JobTriggerConfig> getJobTriggerConfigByJobId(int jobId);
        IEnumerable<FlatTrigger> getJobTriggerConfigs(Expression<Func<FlatTrigger, bool>> predicate);
    }
}
