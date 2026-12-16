using RadarBackend.Models.Output.CostCenter;

namespace RadarBackend.Services
{
    public interface ICostCenterService
    {
        CostCenterDto GetCostCenter(string? buildSystemLogin, string productShortName);
    }
}
