using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Build;

namespace RadarBackend.Mocks
{
    public class WhitelistingMocks
    {
        public static WhitelistingStatus GetStatus(int id = 8301) =>
            new WhitelistingStatus
            {
                Id = id,
                Name = $"test status {id}",
                PromotionState = id,
                NextMaxPromotionState = id + 1,
            };

        public static WhitelistingStatusModel GetModel(string status = "test status 8301") =>
            new WhitelistingStatusModel { BuildRecordID = 3401, WhitelistingStatus = status };
    }
}
