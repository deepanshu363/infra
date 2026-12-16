using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Output.Build
{
    public class BuildLogDto : Dto<int>
    {
        public int BuildRecordId { get; set; }
        public string Level { get; set; }
        public string Type { get; set; }
        public string Stage { get; set; }
        public string Service { get; set; }
        public string Message { get; set; }

        public override int Identity() => BuildRecordId;

        public static BuildLogDto Create(BuildLog buildLog) =>
            new BuildLogDto
            {
                BuildRecordId = buildLog.BuildRecordId,
                Level = buildLog.Level,
                Type = buildLog.Type,
                Stage = buildLog.Stage,
                Service = buildLog.Service,
                Message = buildLog.Message,
            };
    }
}
