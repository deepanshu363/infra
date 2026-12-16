using RadarBackend.Models.Entities;
using RadarBackend.Models.Output.Github;
using RadarBackend.Repositories;

namespace RadarBackend.Services.impl
{
    public class GithubInstanceService(IGithubInstanceRepository _githubInstanceRepository) : IGithubInstanceService
    {
        /// <summary>
        /// Gets an instance by id
        /// </summary>
        /// <param name="id">The Github instance id</param>
        /// <returns>A Github instance</returns>
        public GithubInstance? Get(int id)
        {
            return _githubInstanceRepository.Get(id);
        }

        /// <summary>
        /// Gets an instance by name
        /// </summary>
        /// <param name="name">The Github instance name</param>
        /// <returns>A Github instance</returns>
        public GithubInstance? Get(string name)
        {
            return _githubInstanceRepository.Get(name);
        }

        /// <summary>
        /// Gets all instances
        /// </summary>
        /// <returns>A list of Github instances</returns>
        public IEnumerable<GithubInstanceDto> GetAll()
        {
            return _githubInstanceRepository.GetAll().Select(GithubInstanceDto.Create);
        }
    }
}
