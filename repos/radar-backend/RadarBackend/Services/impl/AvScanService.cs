using RadarBackend.Aws;
using RadarBackend.Exceptions.impl;

namespace RadarBackend.Services.impl
{
    public class AvScanService(
        IAwsBatchJob awsBatchJob,
        IBuildConfigurationService buildConfigurationService,
        IBuildService buildService,
        IComponentService componentService,
        IProductService productService
    ) : IAvScanService
    {
        /// <summary>
        /// Trigger an av scan in aws for a build.
        /// The build is expected to exist.
        /// </summary>
        /// <param name="buildRecordId">The build record id.</param>
        /// <returns>The aws job id.</returns>
        public string TriggerScan(int buildRecordId)
        {
            var build = buildService.GetBuildRecordByBuildRecordId(buildRecordId);
            if (build == null)
            {
                throw new BuildNotFoundException(buildRecordId);
            }
            else if (build.BuildArtifactArtifactory?.ArtifactoryUrl == null)
            {
                throw new BadRequestException("The build does not contain an Artifactory URL.");
            }
            else if (build.AvScanStatus != null && build.AvScanStatus != "Failed")
            {
                throw new BadRequestException($"Invalid av scan status '{build.AvScanStatus}' for build.");
            }
            else if (build.BuildMilestoneNavigation?.PromotionState < 20)
            {
                throw new BadRequestException($"The build must be at promotion state 20 or higher to trigger the av scan.");
            }
            var product = productService.GetProductById(build.ProductId);
            var config = componentService.GetConfigByComponentId(build.ComponentId);
            var pypelineVersion = buildConfigurationService.GetValue("ORBIT_PYPELINE_VERSION").Value;
            var jobId = Task.Run(() =>
                    awsBatchJob.AvScan(buildRecordId, build.ProductId, product.ProductShortName, config.ShortName, pypelineVersion)
                )
                .GetAwaiter()
                .GetResult();
            buildService.SetAvScanJobId(buildRecordId, jobId);
            buildService.UpdateAvScanStatus(buildRecordId, "Submitted", 1, string.Empty);
            return jobId;
        }
    }
}
