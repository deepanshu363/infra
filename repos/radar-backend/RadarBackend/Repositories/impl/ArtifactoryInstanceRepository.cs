using Microsoft.EntityFrameworkCore;
using RadarBackend.Data;
using RadarBackend.Models.Entities;

namespace RadarBackend.Repositories.impl
{
    /// <summary>
    /// Default constructor
    /// </summary>
    public class ArtifactoryInstanceRepository(BaseContext context) : IArtifactoryInstanceRepository
    {
        /// <summary>
        /// Get an artifactory instance by name
        /// </summary>
        /// <param name="name">The name of the instance</param>
        /// <returns>An artifactory instance</returns>
        public ArtifactoryInstance? GetArtifactoryInstanceByName(string name)
        {
            return context.ArtifactoryInstances.AsNoTracking().SingleOrDefault(a => a.Name == name && a.Active);
        }

        /// <summary>
        /// Get an artifactory instance by url
        /// </summary>
        /// <param name="url">The url of the instance</param>
        /// <returns>An artifactory instance</returns>
        public ArtifactoryInstance? GetArtifactoryInstanceByUrl(string url)
        {
            return context.ArtifactoryInstances.AsNoTracking().SingleOrDefault(a => a.Url == url.TrimEnd('/') && a.Active);
        }

        /// <summary>
        /// Get all active artifactory instances
        /// </summary>
        /// <returns>A list of active artifactory instances</returns>
        public IEnumerable<ArtifactoryInstance> GetActiveArtifactoryInstances()
        {
            return context.ArtifactoryInstances.AsNoTracking().Where(a => a.Active).ToList();
        }
    }
}
