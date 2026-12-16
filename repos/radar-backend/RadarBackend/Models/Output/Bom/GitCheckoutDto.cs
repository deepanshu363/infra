using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.QwietAi;
using RadarBackend.Models.Output.QwietAi;

namespace RadarBackend.Models.Output.Bom
{
    /// <summary>
    /// Represents a code checkout operation.
    /// It contains information about a specific export, including the branch,
    /// commit SHA and information about qwiet AI scans
    /// performed against the commit sha.
    /// </summary>
    public class GitCheckoutDto : PathNormalizer<int>
    {
        public int CodeExportId { get; set; }
        public string Path { get; set; }
        public string Hash { get; set; }
        public string Branch { get; set; }
        public string Url { get; set; }
        public string GithubInstanceName { get; set; }
        public IEnumerable<QwietAiScanDto> QwietAIScans { get; set; }

        public override int Identity() => CodeExportId;

        public static GitCheckoutDto Create(
            CodeExport export,
            GithubInstance githubInstance,
            SourceCode sourceCode,
            IEnumerable<QwietAiScan> qwietAIScans
        )
        {
            var path = NormalizePath(sourceCode.ScmPath);
            return new GitCheckoutDto
            {
                CodeExportId = export.CodeExportId,
                Path = path,
                Hash = sourceCode.ScmCommit,
                Branch = export.ScmBranch,
                Url = $"https://{githubInstance.Domain}/{path}/commit/{sourceCode.ScmCommit}",
                GithubInstanceName = githubInstance.Name,
                QwietAIScans = qwietAIScans.Select(s => QwietAiScanDto.Create(new FlatQwietAiScan { QwietAiScan = s })),
            };
        }
    }
}
