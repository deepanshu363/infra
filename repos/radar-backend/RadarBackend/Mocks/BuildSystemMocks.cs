using RadarBackend.Models.Entities;

namespace RadarBackend.Mocks
{
    public class BuildSystemMocks
    {
        public static BuildSystem GetBuildSystem(int id = 1301, int user_id = 1401) =>
            new BuildSystem
            {
                Id = id,
                Name = $"test name {id}",
                Description = $"test description {id}",
                CreatedAt = new DateTime(2022, 1, 1, 1, 1, 1, DateTimeKind.Utc),
                UpdatedAt = new DateTime(2022, 1, 1, 1, 1, 1, DateTimeKind.Utc),
                CreatedBy = user_id,
                UpdatedBy = user_id,
            };

        public static IEnumerable<BuildSystem> GetBuildSystems() =>
            [GetBuildSystem(1301, 1401), GetBuildSystem(1302, 1402), GetBuildSystem(1303, 1403)];
    }
}
