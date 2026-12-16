using RadarBackend.Models.Entities;

namespace RadarBackend.Mocks
{
    public class EnumerateMocks
    {
        public static IEnumerable<Enumerate> GetEnumerates() => [GetEnumerate(8101), GetEnumerate(8102)];

        public static Enumerate GetEnumerate(int id = 8101) =>
            new Enumerate
            {
                Key = id.ToString(),
                Id = id,
                Description = $"test enumerate description {id}",
                PromotionState = id - 8100,
                Text = $"test enumerate value {id}",
            };
    }
}
