using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Bom;
using RadarBackend.Models.Local.Bom.Graph;
using RadarBackend.Models.Local.Github;
using RadarBackend.Models.Output.Bom;
using RadarBackend.Models.Output.Bom.External;

namespace RadarBackend.Services
{
    public interface IBomService
    {
        bool DoesBomExist(int buildRecordId);
        bool IsBomLocked(int buildRecordId);
        int LookupBomId(int buildRecordId);
        IEnumerable<OrbitDependencyDto> GetOrbitDependenciesByBuildId(int buildId, bool isParent);
        IEnumerable<EcmDependencyDto> GetEcmDependenciesByBuildId(int buildId);
        void CreateBom(Bom bom);
        Bom? GetBomByBuildId(int buildRecordId);
        void UpdateEcmMockMasterRecordId(int buildRecordId, int ecmMockMasterRecordId);
        void CreateCodeExportRecord(CodeExport newCodeExport);
        void CreateEcmDependencyRecord(EcmDependency newEcmDependency);
        void CreateOrbitDependencyRecord(OrbitDependency newOrbitDependency);
        void LockBom(int bomId);
        AllBuildDependenciesDto GetBuildDependencies(int buildRecordId);
        BomDto? GetBom(int buildRecordId);
        ExternalBomDto? GetExternalBom(int buildRecordId);
        void CreateSymbolTransaction(SymbolTransaction transaction);
        IEnumerable<int> GetEcmMockMasterRecordIds(int buildRecordId);
        IEnumerable<CodeExport> GetGitCodeExports(int buildRecordId);
        IEnumerable<FlatCodeExport> GetFlatGitCodeExports(int buildRecordId);
        string TagGitCodeExport(FlatCodeExport codeExport, string tagName);
        void CreateArtifactoryDependencyRecord(ArtifactoryDependency artifactoryDependency);
        IEnumerable<ArtifactoryDependencyDto> GetArtifactoryDependenciesByBuildId(int buildRecordId);
        IEnumerable<GitCheckoutDto> GetGitCheckouts(int buildRecordId);
        ParsedGithubUrl SplitScmUrl(string scmUrl);
        DependencyGraph GetDependencyGraph(int buildRecordId, int depth);
        SourceCode CreateSourceCode(int githubInstance, string repositoryPath, string commitSha);
    }
}
