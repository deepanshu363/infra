using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Bom;

namespace RadarBackend.Repositories
{
    public interface IBomRepository
    {
        bool DoesBomExist(int buildRecordId);
        bool IsBomLocked(int buildRecordId);
        int LookupBomId(int buildRecordId);
        IEnumerable<OrbitDependency> GetOrbitDependenciesByBuildId(int buildRecordId, bool isParent, int ignoreId);
        IEnumerable<FlatOrbitDependency> GetFlatOrbitDependenciesByBuildId(int buildId, bool isParent);
        IEnumerable<EcmDependency> GetEcmDependenciesByBuildId(int buildId);
        void CreateBom(Bom bom);
        Bom? GetBomByBuildId(int buildRecordId);
        void UpdateEcmMockMasterRecordId(int buildRecordId, int EcmMockMasterRecordId);
        void CreateCodeExportRecord(CodeExport newCodeExport);
        void CreateEcmDependencyRecord(EcmDependency newEcmDependency);
        void CreateOrbitDependencyRecord(OrbitDependency newOrbitDependency);
        void LockBom(int bomId);
        void CreateSymbolTransaction(SymbolTransaction symbolTransaction);
        IEnumerable<int> GetEcmMockMasterRecordIds(int buildRecordId);
        IEnumerable<CodeExport> GetGitCodeExports(int buildRecordId);
        void CreateArtifactoryDependencyRecord(ArtifactoryDependency artifactoryDependency);
        IEnumerable<FlatArtifactoryDependency> GetArtifactoryDependenciesByBuildId(int buildRecordId);
        int GetNumberOfUpstreamDependencies(int buildRecordId);
        int GetNumberOfDownstreamDependencies(int buildRecordId);
        IEnumerable<FlatCodeExport> GetCodeExports(int buildRecordId, Func<FlatCodeExport, bool> filter);
        IEnumerable<SymbolTransaction> GetSymbolTransactions(int buildRecordId);
        IEnumerable<int> GetDependencyIds(int buildRecordId);
        IEnumerable<FlatBuildInfo> GetBuildInfo(int buildRecordId, IEnumerable<int> buildRecordIds);
        SourceCode CreateSourceCode(int githubInstanceId, string scmPath, string scmCommit);
        FlatSourceCode? GetSourceCode(int id);
        IEnumerable<string> GetWhitelistExclusionFilesByBuildRecordID(int buildRecordId);
    }
}
