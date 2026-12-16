using RadarBackend.Models.Entities;
using RadarBackend.Models.Output.Artifactory;
using RadarBackend.Repositories;

namespace RadarBackend.Services.impl
{
    public class ArtifactoryInstanceService(IArtifactoryInstanceRepository artifactoryInstanceRepository) : IArtifactoryInstanceService
    {
        /// <summary>
        /// Get an artifactory instance by name
        /// </summary>
        /// <param name="name">The name of the instance</param>
        /// <returns>An artifactory instance</returns>
        public ArtifactoryInstanceDto? GetArtifactoryInstanceByName(string name)
        {
            var instance = artifactoryInstanceRepository.GetArtifactoryInstanceByName(name);
            if (instance != null)
            {
                return ArtifactoryInstanceDto.Create(instance);
            }
            return null;
        }

        /// <summary>
        /// Get an artifactory instance by url
        /// </summary>
        /// <param name="url">The url of the instance</param>
        /// <returns>An artifactory instance</returns>
        public ArtifactoryInstance? GetArtifactoryInstanceByUrl(string url)
        {
            return artifactoryInstanceRepository.GetArtifactoryInstanceByUrl(url);
        }

        /// <summary>
        /// Get all active artifactory instances
        /// </summary>
        /// <returns>A list of active artifactory instances</returns>
        public IEnumerable<ArtifactoryInstanceDto> GetActiveArtifactoryInstances()
        {
            return artifactoryInstanceRepository.GetActiveArtifactoryInstances().Select(ArtifactoryInstanceDto.Create);
        }
    }
}
