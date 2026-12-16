using RadarBackend.Models.Entities;

namespace RadarBackend.Services
{
    public interface IBuildSystemsMappingService
    {
        BuildSystemsMapping? GetBuildSystemsMapping(string value, string buildSystemName);
    }
}
