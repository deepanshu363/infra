using RadarBackend.Models.Local.Coverage;

namespace RadarBackend.Models.Output.Coverage
{
    public class CodeCoverageResultDto : Dto<int>
    {
        public int CodeCoverageResultId { get; set; }
        public int BuildRecordId { get; set; }
        public decimal FunctionCoverage { get; set; }
        public decimal UncoveredFunctions { get; set; }
        public decimal DecisionCoverage { get; set; }
        public decimal UncoveredDecision { get; set; }
        public string CoverageType { get; set; }
        public string CoverageTool { get; set; }
        public string CoverageToolVersion { get; set; }
        public string URL { get; set; }

        public override int Identity() => CodeCoverageResultId;

        public static CodeCoverageResultDto Create(FlatCodeCoverageResult result) =>
            new CodeCoverageResultDto
            {
                CodeCoverageResultId = result.Result.CodeCoverageResultId,
                BuildRecordId = result.Result.BuildRecordId,
                FunctionCoverage = result.Result.FunctionCoverage,
                UncoveredFunctions = result.Result.UncoveredFunctions,
                DecisionCoverage = result.Result.DecisionCoverage,
                UncoveredDecision = result.Result.UncoveredDecision,
                CoverageType = result.Result.CoverageType,
                CoverageTool = result.Tool.CodeCoverageToolName,
                CoverageToolVersion = result.Result.CoverageToolVersion,
                URL = result.Result.Url ?? string.Empty,
            };
    }
}
