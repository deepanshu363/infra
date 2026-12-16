using RadarBackend.Models.Local.Bom;

namespace RadarBackend.Models.Output.Bom
{
    /// <summary>
    /// Represents a specific commit in a GitHub repository.
    /// This includes information related to the Github instance, project path, and the commit SHA.
    /// Code scans (Such as QwietAI) can be linked to the Source Code directly, instead of linking them to the CodeExport,
    /// which belongs to a specific build.
    /// </summary>
    public class SourceCodeDto : PathNormalizer<int>
    {
        public int Id { get; set; }
        public string GithubInstanceName { get; set; }
        public string Hash { get; set; }
        public string Path { get; set; }
        public string Url { get; set; }

        public override int Identity() => Id;

        public static SourceCodeDto Create(FlatSourceCode flatSourceCode)
        {
            if (flatSourceCode.SourceCode == null)
                return null;
            var path = NormalizePath(flatSourceCode.SourceCode.ScmPath);
            return new SourceCodeDto()
            {
                Id = flatSourceCode.SourceCode.Id,
                GithubInstanceName = flatSourceCode.GithubInstance.Name,
                Hash = flatSourceCode.SourceCode.ScmCommit,
                Path = flatSourceCode.SourceCode.ScmPath,
                Url = $"https://{flatSourceCode.GithubInstance.Domain}/{path}/commit/{flatSourceCode.SourceCode.ScmCommit}",
            };
        }
    }
}
