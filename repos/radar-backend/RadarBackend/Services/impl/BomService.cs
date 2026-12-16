using System.Text.RegularExpressions;
using RadarBackend.Configuration;
using RadarBackend.Exceptions.impl;
using RadarBackend.Libraries;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Bom;
using RadarBackend.Models.Local.Bom.Graph;
using RadarBackend.Models.Local.Github;
using RadarBackend.Models.Output.Bom;
using RadarBackend.Models.Output.Bom.External;
using RadarBackend.Repositories;

namespace RadarBackend.Services.impl
{
    public class BomService(
        IApiUtils apiUtils,
        IBomRepository bomRepository,
        IBuildRepository buildRepository,
        IGithubInstanceRepository githubRepository,
        IGraphHelper graphHelper,
        IProductRepository productRepository,
        IRadarConfiguration radarConfiguration,
        IEcmConfiguration ecmConfiguration
    ) : IBomService
    {
        /// <summary>
        /// Check if we have already seen a BOM record for this BuildRecordId
        /// </summary>
        /// <param name="BuildRecordId">The BuildRecordId to check against</param>
        /// <returns>True if we have seen a BOM for this BuildRecordId, false otherwise</returns>
        public bool DoesBomExist(int BuildRecordId)
        {
            return bomRepository.DoesBomExist(BuildRecordId);
        }

        /// <summary>
        /// Check if a build record BOM is locked
        /// </summary>
        /// <param name="BuildRecordId">The BuildRecordId to check against</param>
        /// <returns>True if the BOM is locked, false otherwise</returns>
        public bool IsBomLocked(int BuildRecordId)
        {
            return bomRepository.IsBomLocked(BuildRecordId);
        }

        /// <summary>
        /// Lookup the BomId for the specified BuildRecordId
        /// </summary>
        /// <param name="buildRecordId">The BuildRecordId to check against</param>
        /// <returns>The BomId for the specified BuildRecordId, -1 if none found</returns>
        public int LookupBomId(int buildRecordId)
        {
            return bomRepository.LookupBomId(buildRecordId);
        }

        /// <summary>
        /// Get the Orbit Dependencies for a specific build id
        /// </summary>
        /// <param name="buildId">The buildId to lookup</param>
        /// <param name="isParent">Indicates if we are getting the parent or the child level</param>
        /// <returns>A list of Orbit Dependencies (Parent or Child)</returns>
        public IEnumerable<OrbitDependencyDto> GetOrbitDependenciesByBuildId(int buildId, bool isParent)
        {
            return bomRepository
                .GetFlatOrbitDependenciesByBuildId(buildId, isParent)
                .Select(o => OrbitDependencyDto.Create(o, radarConfiguration.RadarClientUrl))
                .ToList();
        }

        /// <summary>
        /// Get the Ecm Dependencies for a specific build id
        /// </summary>
        /// <param name="buildId">The buildId to lookup</param>
        /// <returns>A list of Ecm Dependencies</returns>
        public IEnumerable<EcmDependencyDto> GetEcmDependenciesByBuildId(int buildId)
        {
            return bomRepository
                .GetEcmDependenciesByBuildId(buildId)
                .Select(e => EcmDependencyDto.Create(e, ecmConfiguration.Url))
                .ToList();
        }

        /// <summary>
        /// Create a new BOM record.
        /// </summary>
        /// <param name="bom">The BOM record to create.</param>
        public void CreateBom(Bom bom)
        {
            bomRepository.CreateBom(bom);
        }

        /// <summary>
        /// Gets a BOM By a build id
        /// </summary>
        /// <param name="buildRecordId">The Id of the build record</param>
        /// <returns>BOM record</returns>
        public Bom? GetBomByBuildId(int buildRecordId)
        {
            return bomRepository.GetBomByBuildId(buildRecordId);
        }

        /// <summary>
        /// Updates the EcmMockMasterRecordId field for a BOM record.
        /// </summary>
        /// <param name="buildRecordId">The build record id.</param>
        /// <param name="ecmMockMasterRecordId">The Ecm mock master record id.</param>
        public void UpdateEcmMockMasterRecordId(int buildRecordId, int ecmMockMasterRecordId)
        {
            bomRepository.UpdateEcmMockMasterRecordId(buildRecordId, ecmMockMasterRecordId);
        }

        /// <summary>
        /// Creates a new Code Export Record
        /// </summary>
        /// <param name="newCodeExport">Code Export record to be created</param>
        public void CreateCodeExportRecord(CodeExport newCodeExport)
        {
            bomRepository.CreateCodeExportRecord(newCodeExport);
        }

        /// <summary>
        /// Creates an Ecm Depndency
        /// </summary>
        /// <param name="newEcmDependency">The Ecm Dependency record to be created</param>
        public void CreateEcmDependencyRecord(EcmDependency newEcmDependency)
        {
            bomRepository.CreateEcmDependencyRecord(newEcmDependency);
        }

        /// <summary>
        /// Creates an Orbit Dependency
        /// </summary>
        /// <param name="newOrbitDependency">The Orbit Dependency record to be created</param>
        public void CreateOrbitDependencyRecord(OrbitDependency newOrbitDependency)
        {
            bomRepository.CreateOrbitDependencyRecord(newOrbitDependency);
        }

        /// <summary>
        /// Locks the BOM
        /// </summary>
        /// <param name="bomId">The id of the record to be locked</param>
        public void LockBom(int bomId)
        {
            bomRepository.LockBom(bomId);
        }

        /// <summary>
        /// Returns the list of all dependencies for a build
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <returns>the list of all dependencies for a build</returns>
        public AllBuildDependenciesDto GetBuildDependencies(int buildRecordId) =>
            new AllBuildDependenciesDto
            {
                ArtifactoryDependencies = GetArtifactoryDependenciesByBuildId(buildRecordId),
                OrbitDependencies = GetOrbitDependenciesByBuildId(buildRecordId, false),
                UpstreamOrbitDependencies = GetOrbitDependenciesByBuildId(buildRecordId, true),
                EcmDependencies = GetEcmDependenciesByBuildId(buildRecordId),
                GitCheckouts = GetGitCheckouts(buildRecordId),
            };

        /// <summary>
        /// Get the BOM
        /// </summary>
        /// <param name="buildRecordId">the Build Record Id</param>
        /// <returns>The BOM</returns>
        public BomDto? GetBom(int buildRecordId)
        {
            var bom = bomRepository.GetBomByBuildId(buildRecordId);
            if (bom == null)
            {
                return null;
            }
            var ecm = bomRepository.GetEcmDependenciesByBuildId(buildRecordId);
            var orbit = bomRepository.GetFlatOrbitDependenciesByBuildId(buildRecordId, true);
            var exports = bomRepository.GetCodeExports(buildRecordId, x => true);
            var symbols = bomRepository.GetSymbolTransactions(buildRecordId);
            var whitelistExclusions = bomRepository.GetWhitelistExclusionFilesByBuildRecordID(buildRecordId);
            return BomDto.Create(bom, exports, ecm, orbit, symbols, radarConfiguration, ecmConfiguration, whitelistExclusions);
        }

        /// <summary>
        /// Get the external BOM
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <returns>The external BOM</returns>
        public ExternalBomDto? GetExternalBom(int buildRecordId)
        {
            var build = buildRepository.GetBuildRecordByBuildRecordId(buildRecordId);
            if (build == null)
            {
                return null;
            }
            var bom = bomRepository.GetBomByBuildId(buildRecordId);
            var milestone = build.BuildMilestoneNavigation.BuildMilestoneName;
            var product = productRepository.GetProductById(build.ProductId);
            var exports = bomRepository.GetCodeExports(buildRecordId, x => true);
            var externalBom = ExternalBomDto.Create(product.ProductLongName, build, milestone, bom, exports);
            var ecm = bomRepository.GetEcmDependenciesByBuildId(buildRecordId);
            externalBom.Dependencies.AddRange(
                ecm.Select(dependency => ExternalBomDependencyDto.CreateEcmDependency(dependency, ecmConfiguration.Url))
            );
            var orbit = bomRepository.GetFlatOrbitDependenciesByBuildId(buildRecordId, true);
            externalBom.Dependencies.AddRange(
                orbit.Select(dependency => ExternalBomDependencyDto.CreateOrbitDependency(dependency, radarConfiguration.RadarClientUrl))
            );
            return externalBom;
        }

        /// <summary>
        /// Create a symbol transaction record
        /// </summary>
        /// <param name="transaction">the symbol transaction data</param>
        public void CreateSymbolTransaction(SymbolTransaction transaction)
        {
            bomRepository.CreateSymbolTransaction(transaction);
        }

        /// <summary>
        /// Get Ecm Mock Master Record Ids
        /// </summary>
        /// <param name="buildRecordId">the Build Record Id</param>
        /// <returns>List of ecm master records ids</returns>
        public IEnumerable<int> GetEcmMockMasterRecordIds(int buildRecordId)
        {
            return bomRepository.GetEcmMockMasterRecordIds(buildRecordId);
        }

        /// <summary>
        /// Returns a list of git code exports
        /// </summary>
        /// <param name="buildRecordId">The orbit build record id</param>
        /// <returns>list of code exports</returns>
        public IEnumerable<CodeExport> GetGitCodeExports(int buildRecordId)
        {
            return bomRepository.GetGitCodeExports(buildRecordId);
        }

        /// <summary>
        /// Returns a list of git code exports
        /// </summary>
        /// <param name="buildRecordId">The orbit build record id</param>
        /// <returns>list of code exports</returns>
        public IEnumerable<FlatCodeExport> GetFlatGitCodeExports(int buildRecordId)
        {
            return bomRepository.GetCodeExports(buildRecordId, ce => ce.CodeExport.BomType == "SCM" && ce.CodeExport.ScmType == "GIT");
        }

        /// <summary>
        /// Tag a git code export
        /// </summary>
        /// <param name="codeExport">The code export</param>
        /// <param name="tagName">The name of the tag</param>
        /// <returns>empty string if successful, else an error</returns>
        public string TagGitCodeExport(FlatCodeExport codeExport, string tagName)
        {
            var sourceCode = codeExport.SourceCode;
            var githubInstance = codeExport.GithubInstance;
            //Get creds for authentication with Github
            string username = githubInstance.Username;
            string token = githubInstance.Token;
            string encodedAuth = Convert.ToBase64String(System.Text.Encoding.GetEncoding("ISO-8859-1").GetBytes(username + ":" + token));
            //Check if the tag name exists already and if it is for the correct commit
            var refTag = apiUtils.GetTag(sourceCode.ScmPath, encodedAuth, tagName, githubInstance);
            if (refTag != null && refTag.@object.sha != sourceCode.ScmCommit)
            {
                return $"The given tag name '{tagName}' is already applied to a different commit '{refTag.@object.sha}' for '{sourceCode.ScmPath}'.";
            }
            else if (refTag != null && refTag.@object.sha == sourceCode.ScmCommit)
            {
                //The tag already exists for the correct commit
                return string.Empty;
            }
            //Tag the repository in Github
            apiUtils.TagGithubRepository(sourceCode.ScmPath, encodedAuth, tagName, sourceCode.ScmCommit, githubInstance);
            return string.Empty;
        }

        /// <summary>
        /// Creates an Artifactory Dependency
        /// </summary>
        /// <param name="artifactoryDependency">The Artifactory Dependency record to be created</param>
        public void CreateArtifactoryDependencyRecord(ArtifactoryDependency artifactoryDependency)
        {
            bomRepository.CreateArtifactoryDependencyRecord(artifactoryDependency);
        }

        /// <summary>
        /// Get all artifactory dependencies by build record id
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <returns>A list of artifactory dependencies</returns>
        public IEnumerable<ArtifactoryDependencyDto> GetArtifactoryDependenciesByBuildId(int buildRecordId)
        {
            return bomRepository
                .GetArtifactoryDependenciesByBuildId(buildRecordId)
                .GroupBy(
                    r => ArtifactoryDependencyDto.Create(r.ArtifactoryDependency, r.ArtifactoryInstance),
                    (artifactoryDependency, group) =>
                    {
                        artifactoryDependency.Files = group
                            .Where(r => r.ArtifactoryDependencyFile != null)
                            .Select(s => s.ArtifactoryDependencyFile.Name)
                            .ToList();
                        return artifactoryDependency;
                    }
                );
        }

        /// <summary>
        /// Get all git checkouts by build record id
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <returns>A list of git checkouts</returns>
        public IEnumerable<GitCheckoutDto> GetGitCheckouts(int buildRecordId)
        {
            return bomRepository
                .GetCodeExports(buildRecordId, x => x.CodeExport.ScmType.ToUpper() == "GIT")
                .Select(r => GitCheckoutDto.Create(r.CodeExport, r.GithubInstance, r.SourceCode, r.QwietAiScans));
        }

        /// <summary>
        /// Parses SCM url
        /// </summary>
        /// <param name="url">The SCM URL to parse</param>
        /// <returns>The parsed URL</returns>
        public ParsedGithubUrl SplitScmUrl(string url)
        {
            var instances = githubRepository.GetAll();
            if (string.IsNullOrEmpty(url))
            {
                throw new BadRequestException("URL cannot be null.");
            }
            else if (instances == null)
            {
                throw new BadRequestException("Instances cannot be null.");
            }
            if (url.StartsWith("git@"))
            {
                // Values starting with "git@" are not valid URLs.
                // The domain name is followed by a colon, which in proper URLs
                // precedes the port number, but in this case it's preceding the path.
                // Replace only the first occurrence of ':' with '/' and
                // prepend with the ssh protocol to make the value a valid URL.
                url = "ssh://" + new Regex(Regex.Escape(":")).Replace(url, "/", 1);
            }
            var uri = new Uri(url);
            var instance = instances.SingleOrDefault(i => i.Domain == uri.Host || uri.Host.EndsWith(string.Format(".{0}", i.Domain)));
            if (instance == null)
            {
                throw new BadRequestException($"Failed to validate hostname for SCM Url '{url}'.");
            }
            var path = uri.LocalPath;
            if (path.EndsWith(".git"))
            {
                path = path.Substring(0, path.Length - 4);
            }
            if (path.Length < 4)
            {
                throw new BadRequestException($"Failed to parse repository path from SCM url '{url}'.");
            }
            else
            {
                path = path.Substring(1);
            }
            if (new List<string> { "ssh", "https" }.IndexOf(uri.Scheme) < 0)
            {
                throw new BadRequestException($"Failed to parse SCM url '{url}', invalid protocol '{uri.Scheme}'.");
            }
            return new ParsedGithubUrl
            {
                Protocol = uri.Scheme + "://",
                Server = uri.Host,
                Path = path,
                GithubInstanceId = instance.Id,
            };
        }

        /// <summary>
        /// Returns the dependency graph for a build
        /// </summary>
        /// <param name="buildRecordId">The root of the graph</param>
        /// <param name="depth">Maximum recursion depth</param>
        /// <returns>the dependency graph for a build</returns>
        public DependencyGraph GetDependencyGraph(int buildRecordId, int depth)
        {
            depth = Math.Min(depth, 10); // limit maximum depth to 10
            return graphHelper.GetDependencyGraph(buildRecordId, depth);
        }

        /// <summary>
        /// Creates a source code
        /// </summary>
        /// <param name="githubInstance">The id of the Github instance</param>
        /// <param name="repositoryPath">The path of the repository</param>
        /// <param name="commitSha">The sha of the commit</param>
        /// <returns>The created or existing source code</returns>
        public SourceCode CreateSourceCode(int githubInstance, string repositoryPath, string commitSha)
        {
            return bomRepository.CreateSourceCode(githubInstance, repositoryPath, commitSha);
        }
    }
}
