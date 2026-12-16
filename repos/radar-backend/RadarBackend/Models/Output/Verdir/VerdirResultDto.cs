using RadarBackend.Models.Local.KPI;

namespace RadarBackend.Models.Output.Verdir
{
    public class VerdirResultDto : Dto<int>
    {
        public int VerdirId { get; set; }
        public int BuildRecordId { get; set; }
        public int FilesAnalyzed { get; set; }
        public int FailureCount { get; set; }
        public string Status { get; set; }
        public IEnumerable<VerdirFailureDto> FailureList { get; set; }

        public override int Identity() => VerdirId;

        public static VerdirResultDto Create(FlatVerdirFailure failure) =>
            new VerdirResultDto
            {
                VerdirId = failure.Result.VerDirId,
                BuildRecordId = failure.Result.BuildRecordId,
                FilesAnalyzed = failure.Result.FileAnalyzed,
                FailureCount = failure.Result.FailureCount,
                Status = failure.Result.Status,
            };
    }
}
