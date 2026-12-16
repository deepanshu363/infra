using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Build;
using RadarBackend.Services;

namespace RadarBackend.Actions.impl
{
    public class SetRetainPermanentlyFlag(IBuildService buildService, ILogger<SetRetainPermanentlyFlag> logger, TimeProvider timeProvider)
        : BaseAction(timeProvider)
    {
        private const string Name = nameof(SetRetainPermanentlyFlag);

        public override IEnumerable<BuildMilestonesAction> Execute(ActionModel model)
        {
            try
            {
                var actions = buildService.SetRetainPermanentlyFlag(model.BuildRecordId, false);
                return actions.Select(a => a.Action).ToList();
            }
            catch (Exception ex)
            {
                logger.LogError(ex, "Error while setting permanent retention flag.");
                return Error(Name, ex);
            }
        }
    }
}
