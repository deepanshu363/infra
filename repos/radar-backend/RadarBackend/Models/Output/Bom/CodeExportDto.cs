using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Output.Bom
{
    /// <summary>
    /// Represents an exported version of the source code,
    /// capturing details about when and how the export occurred.
    /// It includes information such as the branch, timestamp, Github server,
    /// and protocol used during the export. This also tracks which specific
    /// commit of the source code was exported.
    /// </summary>
    public class CodeExportDto : Dto<int>
    {
        public int CodeExportId { get; set; }
        public string BomType { get; set; }
        public string ScmType { get; set; }
        public string ScmVersion { get; set; }
        public string ScmProtocol { get; set; }
        public string ScmServer { get; set; }
        public string ScmPath { get; set; }
        public string ScmCommit { get; set; }
        public string Credential { get; set; }
        public DateTime TimeStamp { get; set; }
        public string GithubInstanceDomain { get; set; }
        public string GithubInstanceName { get; set; }
        public string LfsRepository { get; set; }
        public string LfsArtifactoryInstance { get; set; }

        public override int Identity() => CodeExportId;

        public static CodeExportDto Create(
            CodeExport export,
            GithubInstance githubInstance,
            Entities.SourceCode sourceCode,
            ArtifactoryInstance artifactoryInstance
        ) =>
            new CodeExportDto
            {
                CodeExportId = export.CodeExportId,
                BomType = export.BomType,
                ScmType = export.ScmType,
                ScmVersion = export.ScmVersion,
                ScmProtocol = export.ScmProtocol,
                ScmServer = export.ScmServer,
                ScmPath = sourceCode.ScmPath,
                ScmCommit = sourceCode.ScmCommit,
                Credential = export.Credential,
                TimeStamp = export.TimeStamp,
                GithubInstanceDomain = githubInstance.Domain,
                GithubInstanceName = githubInstance.Name,
                LfsRepository = export.LfsRepository,
                LfsArtifactoryInstance = artifactoryInstance?.Name,
            };
    }
}
