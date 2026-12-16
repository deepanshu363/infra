using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Output.Servers
{
    public class ServerLogDto : Dto<int>
    {
        public int Id { get; set; }
        public required string Type { get; set; }
        public required string Operation { get; set; }
        public required string Message { get; set; }
        public DateTime Timestamp { get; set; }

        public override int Identity() => Id;

        public static ServerLogDto Create(ServerLogging log) =>
            new ServerLogDto
            {
                Id = log.Id,
                Type = log.Type,
                Operation = log.Operation,
                Timestamp = log.CreatedOn,
                Message = log.Message,
            };
    }
}
