using RadarBackend.Models.Local.KPI;

namespace RadarBackend.Models.Output.Coverity
{
    public class CoverityResultDto : Dto<int>
    {
        public int CoverityResultId { get; set; }
        public int BuildRecordId { get; set; }
        public int FilesAnalyzed { get; set; }
        public int TotalLOCAnalyzed { get; set; }
        public int FunctionsAnalyzed { get; set; }
        public int PathsAnalyzed { get; set; }
        public string Duration { get; set; }
        public string URL { get; set; }
        public int NewDefectsFound { get; set; }
        public int? OutstandingDefectsFound { get; set; }
        public IEnumerable<CoverityFailureDto> DefectsList { get; set; }
        public string BuildTarget { get; set; }

        public override int Identity() => CoverityResultId;

        public static CoverityResultDto Create(FlatCoverityFailure failure) =>
            new CoverityResultDto
            {
                CoverityResultId = failure.Result.CoverityResultId,
                BuildRecordId = failure.Result.BuildRecordId,
                FilesAnalyzed = failure.Result.FilesAnalyzed,
                TotalLOCAnalyzed = failure.Result.TotalLocanalyzed,
                FunctionsAnalyzed = failure.Result.FunctionsAnalyzed,
                PathsAnalyzed = failure.Result.PathsAnalyzed,
                Duration = failure.Result.Duration,
                URL = failure.Result.Url,
                NewDefectsFound = failure.Result.NewDefectsFound,
                OutstandingDefectsFound = failure.Result.OutstandingDefects,
                BuildTarget = failure.Result.BuildTarget,
            };
    }
}
