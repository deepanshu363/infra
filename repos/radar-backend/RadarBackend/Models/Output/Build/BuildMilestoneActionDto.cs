using RadarBackend.Models.Local.Build;

namespace RadarBackend.Models.Output.Build
{
    public class BuildMilestoneActionDto : Dto<int>
    {
        public int Id { get; set; }
        public required string Name { get; set; }
        public required string Type { get; set; }
        public required string Message { get; set; }
        public BuildMilestoneActionBuildDto? Build { get; set; }
        public DateTime Timestamp { get; set; }

        public override int Identity() => Id;

        public static BuildMilestoneActionDto Create(FlatBuildMilestoneAction record) =>
            new BuildMilestoneActionDto
            {
                Id = record.Action.Id,
                Name = record.Action.Name,
                Type = record.Action.Type,
                Message = record.Action.Message,
                Build = BuildMilestoneActionBuildDto.Create(record),
                Timestamp = record.Action.Timestamp,
            };
    }
}
