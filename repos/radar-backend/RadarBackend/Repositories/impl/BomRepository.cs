using Microsoft.EntityFrameworkCore;
using RadarBackend.Data;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Bom;
using RadarBackend.Models.Local.BOM.Graph.Groups;

namespace RadarBackend.Repositories.impl
{
    public class BomRepository(BaseContext context) : IBomRepository
    {
        /// <summary>
        /// Check if we have already seen a BOM record for this BuildRecordId
        /// </summary>
        /// <param name="BuildRecordId">The BuildRecordId to check against</param>
        /// <returns>True if we have seen a BOM for this BuildRecordId, false otherwise</returns>
        public bool DoesBomExist(int BuildRecordId)
        {
            return context.Boms.Any(b => b.BuildRecordId == BuildRecordId);
        }

        /// <summary>
        /// Check if a build record BOM is locked
        /// </summary>
        /// <param name="BuildRecordId">The BuildRecordId to check against</param>
        /// <returns>True if the BOM is locked, false otherwise</returns>
        public bool IsBomLocked(int BuildRecordId)
        {
            var bomRecord = context.Boms.Single(b => b.BuildRecordId == BuildRecordId);
            return bomRecord.BomLocked == 1;
        }

        /// <summary>
        /// Lookup the BomId for the specified BuildRecordId
        /// </summary>
        /// <param name="BuildRecordId">The BuildRecordId to check against</param>
        /// <returns>The BomId for the specified BuildRecordId, -1 if none found</returns>
        public int LookupBomId(int BuildRecordId)
        {
            return context.Boms.Single(b => b.BuildRecordId == BuildRecordId).BomId;
        }

        /// <summary>
        /// Get the Orbit Dependencies for a specific build id
        /// </summary>
        /// <param name="buildId">The buildId to lookup</param>
        /// <param name="isParent">Indicates if we are getting the parent or the child level</param>
        /// <param name="ignoreId">Indicates an Id to be ignored from the obtained list (0 if none)</param>
        /// <returns>A list of Orbit Dependencies (Parent or Child)</returns>
        public IEnumerable<OrbitDependency> GetOrbitDependenciesByBuildId(int buildId, bool isParent, int ignoreId)
        {
            return context
                .OrbitDependencies.AsNoTracking()
                .Include(b => b.DependencyBuildRecord)
                .Where(oddb =>
                    buildId == (isParent ? oddb.BuildRecordId : oddb.DependencyBuildRecordId)
                    && ignoreId != (isParent ? oddb.DependencyBuildRecordId : oddb.BuildRecordId)
                )
                .ToList();
        }

        /// <summary>
        /// Get the flat Orbit Dependencies for a specific build id
        /// </summary>
        /// <param name="buildId">The buildId to lookup</param>
        /// <param name="isParent">Indicates if we are getting the parent or the child level</param>
        /// <returns>A list of Orbit Dependencies (Parent or Child)</returns>
        public IEnumerable<FlatOrbitDependency> GetFlatOrbitDependenciesByBuildId(int buildId, bool isParent)
        {
            return (
                from OrbitDependency in context.OrbitDependencies.AsNoTracking()
                join BuildRecords in context.BuildRecords.AsNoTracking()
                    on isParent ? OrbitDependency.DependencyBuildRecordId : OrbitDependency.BuildRecordId equals BuildRecords.BuildRecordId
                    into Join1
                from BuildRecord in Join1.DefaultIfEmpty()
                join Components in context.Components.AsNoTracking() on BuildRecord.ComponentId equals Components.ComponentId into Join2
                from Component in Join2.DefaultIfEmpty()
                join Products in context.Products.AsNoTracking() on Component.ProductId equals Products.ProductId into Join3
                from Product in Join3.DefaultIfEmpty()
                join Configs in context.ComponentConfigs.AsNoTracking().Include(c => c.WhitelistingExclusions)
                    on Component.ComponentConfigId equals Configs.Id
                    into Join4
                from Config in Join4.DefaultIfEmpty()
                join BuildMilestone in context.BuildMilestones.AsNoTracking()
                    on BuildRecord.BuildMilestone equals BuildMilestone.BuildMilestoneId
                join Bom in context.Boms.AsNoTracking() on BuildRecord.BuildRecordId equals Bom.BuildRecordId
                where buildId == (isParent ? OrbitDependency.BuildRecordId : OrbitDependency.DependencyBuildRecordId)
                select new FlatOrbitDependency
                {
                    OrbitDependency = OrbitDependency,
                    BuildRecord = BuildRecord,
                    Component = Component,
                    Config = Config,
                    Product = Product,
                    BuildMilestone = BuildMilestone,
                    Bom = Bom,
                }
            ).ToList();
        }

        public IEnumerable<string> GetWhitelistExclusionFilesByBuildRecordID(int buildRecordId)
        {
            return context
                .BuildRecords.AsNoTracking()
                .Where(br => br.BuildRecordId == buildRecordId)
                .SelectMany(br => br.Component.ComponentConfig.WhitelistingExclusions)
                .Select(we => we.Value)
                .ToList();
        }

        /// <summary>
        /// Get the Ecm Dependencies for a specific build id
        /// </summary>
        /// <param name="buildId">The buildId to lookup</param>
        /// <returns>A list of Ecm Dependencies</returns>
        public IEnumerable<EcmDependency> GetEcmDependenciesByBuildId(int buildId)
        {
            return context.EcmDependencies.AsNoTracking().Include(d => d.Bom).Where(ed => ed.Bom.BuildRecordId == buildId).ToList();
        }

        /// <summary>
        /// Creates a new BOM record.
        /// </summary>
        /// <param name="bom">The BOM record to create.</param>
        public void CreateBom(Bom bom)
        {
            context.Boms.Add(bom);
            context.SaveChanges();
        }

        /// <summary>
        /// Gets a BOM By a build id
        /// </summary>
        /// <param name="buildRecordId">The Id of the build record</param>
        /// <returns>BOM record</returns>
        public Bom? GetBomByBuildId(int buildRecordId)
        {
            return context.Boms.AsNoTracking().SingleOrDefault(b => b.BuildRecordId == buildRecordId);
        }

        /// <summary>
        /// Updates the EcmMockMasterRecordId field for a BOM record
        /// </summary>
        /// <param name="buildRecordId">The build record id.</param>
        /// <param name="EcmMockMasterRecordId">The EcmMockMasterRecordId value.</param>
        public void UpdateEcmMockMasterRecordId(int buildRecordId, int EcmMockMasterRecordId)
        {
            var bom = context.Boms.Single(b => b.BuildRecordId == buildRecordId);
            context.EcmMasterRecords.Add(new EcmMasterRecord { BomId = bom.BomId, EcmMockMasterRecordId = EcmMockMasterRecordId });
            context.SaveChanges();
        }

        /// <summary>
        /// Creates a new Code Export Record
        /// </summary>
        /// <param name="newCodeExport">Code Export record to be created</param>
        public void CreateCodeExportRecord(CodeExport newCodeExport)
        {
            context.CodeExports.Add(newCodeExport);
            context.SaveChanges();
        }

        /// <summary>
        /// Creates an Ecm Depndency
        /// </summary>
        /// <param name="newEcmDependency">The Ecm Dependency record to be created</param>
        public void CreateEcmDependencyRecord(EcmDependency newEcmDependency)
        {
            context.EcmDependencies.Add(newEcmDependency);
            context.SaveChanges();
        }

        /// <summary>
        /// Creates an Orbit Depndency
        /// </summary>
        /// <param name="newOrbitDependency">The Orbit Dependency record to be created</param>
        public void CreateOrbitDependencyRecord(OrbitDependency newOrbitDependency)
        {
            context.OrbitDependencies.Add(newOrbitDependency);
            context.SaveChanges();
        }

        /// <summary>
        /// Locks the BOM
        /// </summary>
        /// <param name="bomId">The id of the record to be locked</param>
        public void LockBom(int bomId)
        {
            var record = context.Boms.Single(b => b.BomId == bomId);
            record.BomLocked = 1;
            context.SaveChanges();
        }

        /// <summary>
        /// Creates a symbol transaction record
        /// </summary>
        /// <param name="transaction">The symbol Transaction record to be created</param>
        public void CreateSymbolTransaction(SymbolTransaction transaction)
        {
            context.SymbolTransactions.Add(transaction);
            context.SaveChanges();
        }

        /// <summary>
        /// Returns a list of ecm master record ids by orbit build record id.
        /// </summary>
        /// <param name="buildRecordId">The orbit build record id</param>
        /// <returns>list of ecm master record ids</returns>
        public IEnumerable<int> GetEcmMockMasterRecordIds(int buildRecordId)
        {
            var recordIds = context
                .EcmMasterRecords.AsNoTracking()
                .Include(r => r.Bom)
                .Where(r => r.Bom.BuildRecordId == buildRecordId)
                .Select(r => r.EcmMockMasterRecordId)
                .ToList();
            return recordIds;
        }

        /// <summary>
        /// Returns a list of git code exports
        /// </summary>
        /// <param name="buildRecordId">The orbit build record id</param>
        /// <returns>list of code exports</returns>
        public IEnumerable<CodeExport> GetGitCodeExports(int buildRecordId)
        {
            return context
                .CodeExports.AsNoTracking()
                .Include(e => e.Bom)
                .Where(ce => ce.Bom.BuildRecordId == buildRecordId && ce.BomType == "SCM" && ce.ScmType == "GIT")
                .ToList();
        }

        /// <summary>
        /// Creates an Artifactory dependency
        /// </summary>
        /// <param name="artifactoryDependency">The Artifactory dependency record to be created</param>
        public void CreateArtifactoryDependencyRecord(ArtifactoryDependency artifactoryDependency)
        {
            context.ArtifactoryDependencies.Add(artifactoryDependency);
            context.SaveChanges();
        }

        /// <summary>
        /// Get all artifactory depndencies by build record id
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <returns>A list of artifactory dependencies</returns>
        public IEnumerable<FlatArtifactoryDependency> GetArtifactoryDependenciesByBuildId(int buildRecordId)
        {
            return (
                from ArtifactoryDependency in context.ArtifactoryDependencies.AsNoTracking()
                // LEFT JOIN ArtifactoryDependencyFiles
                join ArtifactoryDependencyFile in context.ArtifactoryDependencyFiles.AsNoTracking()
                    on ArtifactoryDependency.Id equals ArtifactoryDependencyFile.ArtifactoryDependencyId
                    into Join1
                from ArtifactoryDependencyFile in Join1.DefaultIfEmpty()
                // INNER JOIN ArtifactoryInstances
                join ArtifactoryInstance in context.ArtifactoryInstances.AsNoTracking()
                    on ArtifactoryDependency.ArtifactoryInstanceId equals ArtifactoryInstance.Id
                // INNER JOIN BOM
                join BOM in context.Boms.AsNoTracking() on ArtifactoryDependency.BomId equals BOM.BomId
                where BOM.BuildRecordId == buildRecordId
                select new FlatArtifactoryDependency
                {
                    ArtifactoryDependency = ArtifactoryDependency,
                    ArtifactoryDependencyFile = ArtifactoryDependencyFile,
                    ArtifactoryInstance = ArtifactoryInstance,
                }
            ).ToList();
        }

        /// <summary>
        /// Returns the total number of upstream dependencies for a build
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <returns>The total number of upstream dependencies for a build</returns>
        public int GetNumberOfUpstreamDependencies(int buildRecordId)
        {
            var orbitCount = context
                .OrbitDependencies.AsNoTracking()
                .Include(i => i.Bom)
                .Count(row => row.Bom.BuildRecordId == buildRecordId);
            var ecmCount = context.EcmDependencies.AsNoTracking().Include(i => i.Bom).Count(row => row.Bom.BuildRecordId == buildRecordId);
            var artifactoryCount = context
                .Boms.AsNoTracking()
                .Where(row => row.BuildRecordId == buildRecordId)
                .Join(context.ArtifactoryDependencies, t1 => t1.BomId, t2 => t2.BomId, (t1, t2) => t2)
                .Count();
            var gitCount = context
                .CodeExports.AsNoTracking()
                .Include(i => i.Bom)
                .Count(row => row.Bom.BuildRecordId == buildRecordId && row.ScmType.ToUpper() == "GIT");
            return orbitCount + ecmCount + artifactoryCount + gitCount;
        }

        /// <summary>
        /// Returns the total number of downstream dependencies for a build
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <returns>The total number of downstream dependencies for a build</returns>
        public int GetNumberOfDownstreamDependencies(int buildRecordId)
        {
            return context.OrbitDependencies.Count(row => row.DependencyBuildRecordId == buildRecordId);
        }

        /// <summary>
        /// Returns the flat code exports for a build
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <param name="filter">The filter to apply to the query</param>
        /// <returns>The flat code exports for a build</returns>
        public IEnumerable<FlatCodeExport> GetCodeExports(int buildRecordId, Func<FlatCodeExport, bool> filter)
        {
            return (
                from CodeExport in context.CodeExports.AsNoTracking()
                // INNER JOIN Bom
                join Bom in context.Boms.AsNoTracking() on CodeExport.BomId equals Bom.BomId
                // INNER JOIN SourceCode
                join SourceCode in context.SourceCodes.AsNoTracking() on CodeExport.SourceCodeId equals SourceCode.Id
                // INNER JOIN GithubInstances
                join GithubInstance in context.GithubInstances.AsNoTracking() on SourceCode.GithubInstanceId equals GithubInstance.Id
                // LEFT JOIN ArtifactoryInstance
                join ArtifactoryInstance in context.ArtifactoryInstances.AsNoTracking()
                    on CodeExport.LfsArtifactoryInstance equals ArtifactoryInstance.Id
                    into Join1
                from ArtifactoryInstance in Join1.DefaultIfEmpty()
                // Filter by build record id
                where Bom.BuildRecordId == buildRecordId
                select new FlatCodeExport
                {
                    CodeExport = CodeExport,
                    GithubInstance = GithubInstance,
                    SourceCode = SourceCode,
                    ArtifactoryInstance = ArtifactoryInstance,
                }
            )
                .Where(filter)
                .ToList()
                .Select(c =>
                {
                    // fetch these separately otherwise the join could be very large and blow up in memory
                    c.QwietAiScans = context.QwietAiScans.AsNoTracking().Where(i => i.SourceCodeId == c.SourceCode.Id);
                    return c;
                });
        }

        /// <summary>
        /// Get symbol transactions for a build record
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <returns>The symbol transactions</returns>
        public IEnumerable<SymbolTransaction> GetSymbolTransactions(int buildRecordId)
        {
            return context.SymbolTransactions.AsNoTracking().Include(i => i.Bom).Where(t => t.Bom.BuildRecordId == buildRecordId).ToList();
        }

        /// <summary>
        /// Returns the build record ids of orbit dependencies
        /// </summary>
        /// <param name="buildRecordId">The parent build</param>
        /// <returns>ids of orbit dependencies for the parent build</returns>
        public IEnumerable<int> GetDependencyIds(int buildRecordId)
        {
            return context
                .OrbitDependencies.AsNoTracking()
                .Where(d => d.BuildRecordId == buildRecordId)
                .Select(d => d.DependencyBuildRecordId)
                .ToList();
        }

        /// <summary>
        /// Returns extended information for a collection of builds
        /// </summary>
        /// <param name="buildRecordId">The build record id of "this" build</param>
        /// <param name="buildRecordIds">The list of build record ids</param>
        /// <returns>extended information for a collection of builds</returns>
        public IEnumerable<FlatBuildInfo> GetBuildInfo(int buildRecordId, IEnumerable<int> buildRecordIds)
        {
            return (
                from BuildRecord in context.BuildRecords.AsNoTracking()
                join BuildMilestone in context.BuildMilestones.AsNoTracking()
                    on BuildRecord.BuildMilestone equals BuildMilestone.BuildMilestoneId
                join Product in context.Products.AsNoTracking() on BuildRecord.ProductId equals Product.ProductId
                join Component in context.Components.AsNoTracking() on BuildRecord.ComponentId equals Component.ComponentId
                join Config in context.ComponentConfigs.AsNoTracking() on Component.ComponentConfigId equals Config.Id
                where buildRecordIds.Contains(BuildRecord.BuildRecordId)
                orderby BuildRecord.BuildRecordId descending
                select new FlatBuildInfo
                {
                    BuildRecord = BuildRecord,
                    BuildMilestone = BuildMilestone,
                    Product = Product,
                    Config = Config,
                    Component = Component,
                    Group =
                        BuildRecord.BuildRecordId == buildRecordId ? GraphGroup.THIS_BUILD
                        : BuildRecord.PackageNumber.HasValue ? GraphGroup.ORBIT_PACKAGE
                        : GraphGroup.ORBIT_BUILD,
                }
            ).ToList();
        }

        /// <summary>
        /// Creates a source code
        /// </summary>
        /// <param name="githubInstanceId">The id of the Github instance</param>
        /// <param name="scmPath">The path of the repository</param>
        /// <param name="scmCommit">The sha of the commit</param>
        /// <returns>The created or existing source code</returns>
        public SourceCode CreateSourceCode(int githubInstanceId, string scmPath, string scmCommit)
        {
            var sourceCode = context.SourceCodes.SingleOrDefault(sc =>
                sc.GithubInstanceId == githubInstanceId && sc.ScmPath == scmPath && sc.ScmCommit == scmCommit
            );
            if (sourceCode == null)
            {
                sourceCode = new SourceCode
                {
                    GithubInstanceId = githubInstanceId,
                    ScmPath = scmPath,
                    ScmCommit = scmCommit,
                };
                context.SourceCodes.Add(sourceCode);
                context.SaveChanges();
            }
            return sourceCode;
        }

        /// <summary>
        /// Returns a source code
        /// </summary>
        /// <param name="id">The source code id</param>
        /// <returns>The source code</returns>
        public FlatSourceCode? GetSourceCode(int id)
        {
            return (
                from SourceCode in context.SourceCodes.AsNoTracking()

                join GithubInstance in context.GithubInstances.AsNoTracking()
                    on SourceCode.GithubInstanceId equals GithubInstance.Id
                    into join1
                from GithubInstance in join1.DefaultIfEmpty()

                where SourceCode.Id == id

                select new FlatSourceCode { SourceCode = SourceCode, GithubInstance = GithubInstance }
            ).SingleOrDefault();
        }
    }
}
