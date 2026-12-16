using RadarBackend.Models.Local.KPI;

namespace RadarBackend.Models.Output.Coverity
{
    public class CoverityFailureDto : Dto<int>
    {
        public int CoverityFailureId { get; set; }
        public int Cid { get; set; }
        public string Severity { get; set; }
        public string Classification { get; set; }
        public string Impact { get; set; }
        public string File { get; set; }
        public string Category { get; set; }
        public string Type { get; set; }

        public override int Identity() => CoverityFailureId;

        public static CoverityFailureDto Create(FlatCoverityFailure failure) =>
            new CoverityFailureDto
            {
                CoverityFailureId = failure.Failure.CoverityFailureId,
                Cid = failure.Failure.Cid,
                Severity = failure.Failure.Severity,
                Classification = failure.Failure.Classification,
                Impact = failure.Failure.Impact,
                File = failure.Failure.File,
                Category = failure.Failure.Category,
                Type = failure.Failure.Type,
            };
    }
}
