using RadarBackend.Models.Local.KPI;

namespace RadarBackend.Models.Output.Verdir
{
    public class VerdirFailureDto : Dto<int>
    {
        public int VerDirFailureId { get; set; }
        public string FilePath { get; set; }
        public string Error { get; set; }

        public override int Identity() => VerDirFailureId;

        public static VerdirFailureDto Create(FlatVerdirFailure failure) =>
            new VerdirFailureDto
            {
                VerDirFailureId = failure.Failure.VerDirFailureId,
                FilePath = failure.Failure.FilePath,
                Error = failure.Failure.Error,
            };
    }
}
