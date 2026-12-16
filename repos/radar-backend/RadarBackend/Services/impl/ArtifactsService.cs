using RadarBackend.Exceptions.impl;
using RadarBackend.Models.Local.Artifact;
using RadarBackend.Models.Output.Artifactory;
using RadarBackend.Repositories;

namespace RadarBackend.Services.impl
{
    public class ArtifactsService(IBuildService buildService, IArtifactsRepository repository) : IArtifactsService
    {
        /// <summary>
        /// Get list of artifacts by build record id
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <returns>The list of artifacts</returns>
        public ScannedArtifactsDto Get(int buildRecordId)
        {
            buildService.AssertBuildRecordExists(buildRecordId);
            var artifacts = repository.Get(buildRecordId);
            if (artifacts.Count() == 0)
            {
                throw new NotFoundException("No artifacts were found for the requested build.");
            }
            return ScannedArtifactsDto.Create(artifacts);
        }

        /// <summary>
        /// Set the artifacts for a build record id
        /// </summary>
        /// <param name="model"></param>
        public void Set(ArtifactsModel model)
        {
            var build = buildService.GetBuildRecordByBuildRecordId(model.BuildRecordId);
            if (build == null)
            {
                throw new BuildNotFoundException(model.BuildRecordId);
            }
            var paths = model.Files.Select(f => f.Path);
            if (paths.Count() != paths.Distinct().Count())
            {
                throw new BadRequestException("Can't add multiple artifacts with the same path.");
            }
            if (build.AvScanStatus != null)
            {
                throw new BadRequestException("Can't add artifact records after the av scan has started.");
            }
            repository.Set(model);
        }
    }
}
