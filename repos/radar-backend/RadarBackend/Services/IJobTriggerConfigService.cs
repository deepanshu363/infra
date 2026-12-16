using System.Linq.Expressions;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Trigger;
using RadarBackend.Models.Output.Trigger;

namespace RadarBackend.Services
{
    public interface IJobTriggerConfigService
    {
        IEnumerable<string> getAllParameterConfigs();
        TriggerDto createJobTriggerConfig(CreateTriggerModel jobTriggerConfig);
        TriggerDto editJobtriggerConfig(EditTriggerModel jobTriggerConfig);
        IEnumerable<JobTriggerConfig> getJobTriggerConfigsByComponentId(int componentId);
        bool Exists(int id);
        bool ExistsInProduct(int id, string name, int componentId);
        void deleteJobTriggerConfigById(int id);
        void deleteJobtriggerConfigByJobId(int jobId);
        bool anyJobTriggerConfigByJobId(int jobId);
        IEnumerable<TriggerDto> getJobTriggerConfigs(Expression<Func<FlatTrigger, bool>> predicate);
        IEnumerable<TriggerDto> getJobTriggerConfigsByProductId(int productId);
    }
}
