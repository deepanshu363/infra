using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Build;
using RadarBackend.Services;

namespace RadarBackend.Actions.impl
{
    public class TriggerAvScan(IAvScanService avScanService, ILogger<TriggerAvScan> logger, TimeProvider timeProvider)
        : BaseAction(timeProvider)
    {
        private const string Name = nameof(TriggerAvScan);

        public override IEnumerable<BuildMilestonesAction> Execute(ActionModel model)
        {
            try
            {
                //Check avscan status
                if (new List<string> { "Successful", "Submitted", "In Progress" }.Contains(model.AvScanStatus))
                {
                    return Warning(Name, $"Skipping avscan as the status is {model.AvScanStatus}.");
                }
                //Check artifactory url is not null or empty
                if (string.IsNullOrEmpty(model.ArtifactoryURL))
                {
                    return Warning(Name, "Skipping avscan as the Artifactory url is empty.");
                }
                //Trigger avscan job
                var jobId = avScanService.TriggerScan(model.BuildRecordId);
                return Info(Name, $"Successfully triggered avscan. Job id '{jobId}'.");
            }
            catch (Exception ex)
            {
                logger.LogError(ex, "Error while triggering av scan.");
                return Error(Name, ex);
            }
        }
    }
}
