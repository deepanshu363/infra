using RadarBackend.Models.Entities;

namespace RadarBackend.Repositories
{
    public interface IBuildSystemsMappingRepository
    {
        BuildSystemsMapping? GetBuildSystemsMapping(string value, string buildSystemName);
    }
}
