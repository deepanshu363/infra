using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Build;
using RadarBackend.Services;

namespace RadarBackend.Actions.impl
{
    public class Notify(INotificationService notificationService, TimeProvider timeProvider) : BaseAction(timeProvider)
    {
        private const string Name = nameof(Notify);

        public override IEnumerable<BuildMilestonesAction> Execute(ActionModel am)
        {
            return Response(Name, notificationService.Notify(am.ProductId, "Milestone Change", am));
        }
    }
}
