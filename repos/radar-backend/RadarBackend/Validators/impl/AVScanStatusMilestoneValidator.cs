using RadarBackend.Models.Local.Validation;
using RadarBackend.Services;

namespace RadarBackend.Validators.impl
{
    public class AvScanStatusMilestoneValidator(IBuildService buildService) : IValidator
    {
        /// <summary>
        /// Validate that the av scan status is successful
        /// </summary>
        /// <param name="model">The validator model</param>
        /// <returns>Error message if av scan status is not successful, else empty string</returns>
        public string Validate(ValidatorModel model)
        {
            if (model.BuildRecord.BuildArtifactArtifactory != null && !buildService.IsAvScanSuccessful(model.BuildRecord.BuildRecordId))
            {
                return "The AV scan must complete successfully to proceed.";
            }
            return string.Empty;
        }
    }
}
