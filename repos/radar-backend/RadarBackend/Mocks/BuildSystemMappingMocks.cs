using RadarBackend.Models.Entities;
using RadarBackend.Models.Output.Taxonomy;

namespace RadarBackend.Mocks
{
    public class BuildSystemMappingMocks
    {
        public static BuildSystemMappingDto GetBuildSystemMappingDto(int id = 1201) =>
            new BuildSystemMappingDto { ProductName = $"test product {id}", ComponentName = $"test component {id}" };

        public static BuildSystemsMapping GetBuildSystemMapping(int id = 1201, int buildSystemId = 1301) =>
            new BuildSystemsMapping
            {
                Id = id,
                Value = $"test value {id}",
                ProductName = $"test product {id}",
                ComponentName = $"test component {id}",
                Description = $"test description {id}",
                CreatedAt = new DateOnly(2022, 1, 1),
                UpdatedAt = new DateOnly(2022, 1, 1),
                CreatedBy = 1401,
                UpdatedBy = 1401,
                BuildSystemId = buildSystemId,
            };

        public static IEnumerable<BuildSystemsMapping> GetBuildSystemMappings() =>
            [GetBuildSystemMapping(1201, 1301), GetBuildSystemMapping(1202, 1302), GetBuildSystemMapping(1203, 1303)];
    }
}
