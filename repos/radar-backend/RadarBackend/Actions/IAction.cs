using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Build;

namespace RadarBackend.Actions
{
    public interface IAction
    {
        IEnumerable<BuildMilestonesAction> Execute(ActionModel model);
    }
}
