using Microsoft.EntityFrameworkCore;
using RadarBackend.Data;
using RadarBackend.Models.Entities;

namespace RadarBackend.Repositories.impl
{
    public class GithubInstanceRepository(BaseContext context) : IGithubInstanceRepository
    {
        /// <summary>
        /// Gets an instance by id
        /// </summary>
        /// <param name="id">The Github instance id</param>
        /// <returns>A Github instance</returns>
        public GithubInstance? Get(int id)
        {
            return context.GithubInstances.AsNoTracking().SingleOrDefault(g => g.Id == id && g.Active);
        }

        /// <summary>
        /// Gets an instance by name
        /// </summary>
        /// <param name="name">The Github instance name</param>
        /// <returns>A Github instance</returns>
        public GithubInstance? Get(string name)
        {
            return context.GithubInstances.AsNoTracking().SingleOrDefault(g => g.Name.ToLower() == name.ToLower() && g.Active);
        }

        /// <summary>
        /// Gets all instances
        /// </summary>
        /// <returns>A list of Github instances</returns>
        public IEnumerable<GithubInstance> GetAll()
        {
            return context.GithubInstances.AsNoTracking().Where(g => g.Active).ToList();
        }
    }
}
