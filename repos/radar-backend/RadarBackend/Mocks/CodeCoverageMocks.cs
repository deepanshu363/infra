using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Coverage;
using RadarBackend.Models.Local.KPI;
using RadarBackend.Models.Output.Coverage;

namespace RadarBackend.Mocks
{
    public class CodeCoverageMocks
    {
        public static IEnumerable<FlatCodeCoverageResult> GetFlatResults() => [GetFlatResult()];

        public static FlatCodeCoverageResult GetFlatResult() => new FlatCodeCoverageResult { Result = GetResult(), Tool = GetTool() };

        public static CodeCoverageResult GetResult() =>
            new CodeCoverageResult
            {
                CodeCoverageResultId = 5701,
                BuildRecordId = 3401,
                FunctionCoverage = 3,
                UncoveredFunctions = 4,
                DecisionCoverage = 5,
                UncoveredDecision = 6,
                CoverageType = "test coverage type",
                CoverageToolVersion = "test coverage tool version",
                Url = "test coverage url",
            };

        public static CodeCoverageTool GetTool() =>
            new CodeCoverageTool { CodeCoverageToolId = 5801, CodeCoverageToolName = "test coverage tool" };

        public static IEnumerable<CodeCoverageResultDto> GetResultDtos() =>
            [
                new CodeCoverageResultDto
                {
                    CodeCoverageResultId = 5701,
                    BuildRecordId = 3401,
                    FunctionCoverage = 3,
                    UncoveredFunctions = 4,
                    DecisionCoverage = 5,
                    UncoveredDecision = 6,
                    CoverageType = "test coverage type",
                    CoverageTool = "test coverage tool",
                    CoverageToolVersion = "test coverage tool version",
                    URL = "test coverage url",
                },
            ];

        public static CodeCoverageModel GetModel(string tool = "test coverage tool") =>
            new CodeCoverageModel
            {
                BuildRecordID = 3401,
                CoverageTool = tool,
                CoverageToolVersion = "test coverage tool version",
                CoverageType = "test coverage type",
                DecisionCoverage = 2,
                FunctionCoverage = 3,
                UncoveredDecision = 4,
                UncoveredFunctions = 5,
                URL = "test coverage url",
            };
    }
}
