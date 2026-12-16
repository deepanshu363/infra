using RadarBackend.Models.Local.Build;

namespace RadarBackend.Models.Output.Build
{
    public class BuildMilestoneRecordDto : Dto<int>
    {
        public int BuildMilestonesRecordId { get; set; }
        public int BuildRecordId { get; set; }
        public string PreviousBuildMilestone { get; set; }
        public string NewBuildMilestone { get; set; }
        public string Username { get; set; }
        public string Comment { get; set; }
        public DateTime? Timestamp { get; set; }
        public IEnumerable<BuildMilestoneActionDto> Actions { get; set; }

        public override int Identity() => BuildMilestonesRecordId;

        public static BuildMilestoneRecordDto Create(FlatBuildMilestoneRecord record) =>
            new BuildMilestoneRecordDto
            {
                BuildMilestonesRecordId = record.MilestoneRecord.BuildMilestonesRecordId,
                BuildRecordId = record.MilestoneRecord.BuildRecordId,
                PreviousBuildMilestone = record.PreviousMilestone.BuildMilestoneName,
                NewBuildMilestone = record.NewMilestone.BuildMilestoneName,
                Username = record.MilestoneRecord.Username,
                Comment = record.MilestoneRecord.Comment,
                Timestamp = record.MilestoneRecord.CreatedOn,
                Actions = new List<BuildMilestoneActionDto>(),
            };
    }
}
