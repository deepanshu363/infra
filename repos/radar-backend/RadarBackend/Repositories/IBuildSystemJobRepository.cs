using System.Linq.Expressions;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Job;

namespace RadarBackend.Repositories
{
    public interface IBuildSystemJobRepository
    {
        FlatJob? GetJob(int id);
        FlatJob? GetJob(int configId, string name);
        IEnumerable<FlatJob> GetJobs(Expression<Func<FlatJob, bool>> predicate);
        int CreateJob(BuildSystemJob job);
        void UpdateJob(BuildSystemJob job);
        void DeleteJob(int id);
    }
}
