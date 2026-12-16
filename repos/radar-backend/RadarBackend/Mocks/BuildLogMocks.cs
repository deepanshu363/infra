using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Build;
using RadarBackend.Models.Output.Build;

namespace RadarBackend.Mocks
{
    public class BuildLogMocks
    {
        public static BuildLogModel GetModel() =>
            new BuildLogModel
            {
                BuildRecordId = 3401,
                Messages =
                [
                    new BuildMessage
                    {
                        Message = "test message",
                        Level = "test level",
                        Service = "test service",
                        Stage = "test stage",
                        Type = "test type",
                    },
                ],
            };

        public static IEnumerable<BuildLog> GetLogs() =>
            [
                new BuildLog
                {
                    BuildRecordId = 3401,
                    Level = "INFO",
                    Message = "test fail",
                    Service = "artifactory",
                    Stage = "Delivery",
                    Type = "test",
                },
            ];

        public static IEnumerable<BuildLogDto> GetDtos() =>
            [
                new BuildLogDto
                {
                    BuildRecordId = 3401,
                    Level = "INFO",
                    Message = "test fail",
                    Service = "artifactory",
                    Stage = "Delivery",
                    Type = "test",
                },
            ];
    }
}
