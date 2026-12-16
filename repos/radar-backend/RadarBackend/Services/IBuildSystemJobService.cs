using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Job;
using RadarBackend.Models.Output.Job;

namespace RadarBackend.Services
{
    public interface IBuildSystemJobService
    {
        JobDto? TryGetJob(int id);
        JobDto GetJob(int id);
        JobDto? TryGetJob(int configId, string name);
        JobDto GetJob(int configId, string name);
        FlatJob GetFlatJob(int id);
        IEnumerable<JobDto> GetJobsForConfig(int configId);
        IEnumerable<JobDto> GetJobsForProduct(int productId);
        IEnumerable<FlatJob> GetFlatJobs(int configId);
        int CreateJob(BuildSystemJob job);
        void UpdateJob(BuildSystemJob job);
        void DeleteJob(int id);
        void Validate(CreateJobModel model);
    }
}
