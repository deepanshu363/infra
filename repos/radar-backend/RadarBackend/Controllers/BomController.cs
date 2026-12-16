using System.ComponentModel.DataAnnotations;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using RadarBackend.Attributes;
using RadarBackend.Exceptions.impl;
using RadarBackend.Filters;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Bom;
using RadarBackend.Models.Local.Bom.Graph;
using RadarBackend.Models.Local.Security;
using RadarBackend.Models.Local.Taxonomy;
using RadarBackend.Models.Output;
using RadarBackend.Models.Output.Artifactory;
using RadarBackend.Models.Output.Bom;
using RadarBackend.Models.Output.Bom.External;
using RadarBackend.Services;
using Swashbuckle.AspNetCore.Annotations;

namespace RadarBackend.Controllers
{
    /// <summary>
    /// Bom controller
    /// </summary>
    [Authorize]
    [Route("api/[controller]")]
    [Produces("application/json")]
    public class BomController(
        IArtifactoryInstanceService artifactoryInstanceService,
        IBomService bomService,
        IGithubInstanceService githubInstanceService,
        TimeProvider timeProvider
    ) : BaseController
    {
        /// <summary>
        /// Returns the BOM record for a build.
        /// </summary>
        /// <param name="buildRecordId">The build record id.</param>
        /// <returns>The BOM record.</returns>
        [HttpGet("Bom")]
        [ProducesResponseType(typeof(BomDto), 200)]
        [SwaggerResponse(404, "Bom not found.", typeof(ErrorResponse))]
        public BomDto Bom([Required] int buildRecordId)
        {
            var bom = bomService.GetBom(buildRecordId);
            if (bom == null)
            {
                throw new BomNotFoundException(buildRecordId);
            }
            return bom;
        }

        /// <summary>
        /// Creates the bom record for a build.
        /// </summary>
        /// <param name="model">The BOM model.</param>
        [HttpPost("Bom")]
        [ValidateModelFilter]
        [ProductAction(AuthorizationArgumentsType.BuildRecordIdInModel, "BuildRecordId")]
        [ProducesResponseType(204)]
        [SwaggerResponse(400, "Bom already exists", typeof(ErrorResponse))]
        public void Bom([Required] BomModel model)
        {
            // A BOM can only be submitted once for any build.
            if (bomService.DoesBomExist(model.BuildRecordId))
            {
                throw new BadRequestException("A BOM record already exists for this build.");
            }
            bomService.CreateBom(
                new Bom
                {
                    BuildRecordId = model.BuildRecordId,
                    BomType = model.BomType,
                    BuildSystem = model.BuildSystem,
                    BuildSystemVersion = model.BuildSystemVersion,
                    OriginalIdentifier = model.BuildRecordId,
                }
            );
        }

        /// <summary>
        /// Get the eCM master record ids for a build.
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <returns>The eCM master record ids.</returns>
        [HttpGet("EcmMockMasterRecord")]
        [ProducesResponseType(200)]
        [SwaggerResponse(404, "Bom not found.", typeof(ErrorResponse))]
        public IntListQueryResult EcmMockMasterRecord([Required] int buildRecordId)
        {
            if (!bomService.DoesBomExist(buildRecordId))
            {
                throw new BomNotFoundException(buildRecordId);
            }
            return new IntListQueryResult { Result = bomService.GetEcmMockMasterRecordIds(buildRecordId) };
        }

        /// <summary>
        /// Add the eCM master record ID to a build.
        /// </summary>
        /// <param name="model">The ecm master record information.</param>
        [HttpPost("EcmMockMasterRecord")]
        [ValidateModelFilter]
        [ProductAction(AuthorizationArgumentsType.BuildRecordIdInModel, "BuildRecordID")]
        [ProducesResponseType(204)]
        [SwaggerResponse(400, "Bom is locked.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Bom not found.", typeof(ErrorResponse))]
        public void EcmMockMasterRecord([Required] EcmMockMasterRecord model)
        {
            if (!bomService.DoesBomExist(model.BuildRecordID))
            {
                throw new BomNotFoundException(model.BuildRecordID);
            }
            // Ensure the BOM isn't locked.
            if (bomService.IsBomLocked(model.BuildRecordID))
            {
                throw new BomIsLockedException(model.BuildRecordID);
            }
            bomService.UpdateEcmMockMasterRecordId(model.BuildRecordID, model.EcmMockMasterRecordId);
        }

        /// <summary>
        /// Adds a code export record to a build.
        /// </summary>
        /// <param name="model">Code export details.</param>
        [HttpPost("CodeExport")]
        [ValidateModelFilter]
        [ProductAction(AuthorizationArgumentsType.BuildRecordIdInModel, "BuildRecordId")]
        [ProducesResponseType(typeof(SourceCodeDto), 200)]
        [SwaggerResponse(400, "Bom is locked.", typeof(ErrorResponse))]
        [SwaggerResponse(400, "Missing artifactory instance name.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Bom not found.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Artifactory instance not found.", typeof(ErrorResponse))]
        public SourceCodeDto CodeExport([Required] CodeExportModel model)
        {
            if (!bomService.DoesBomExist(model.BuildRecordId))
            {
                throw new BomNotFoundException(model.BuildRecordId);
            }
            // Ensure the BOM isn't locked
            if (bomService.IsBomLocked(model.BuildRecordId))
            {
                throw new BomIsLockedException(model.BuildRecordId);
            }

            // Split the SCM Url
            var scmSplit = bomService.SplitScmUrl(model.ScmUrl);

            //If LfsRepository is empty then set the artifactory instance to none
            if (string.IsNullOrEmpty(model.LfsRepository))
            {
                model.LfsArtifactoryInstance = null;
            }
            else
            {
                if (string.IsNullOrEmpty(model.LfsArtifactoryInstance))
                {
                    throw new BadRequestException("LfsArtifactoryInstance must be included when LfsRepository is not null.");
                }
            }
            ArtifactoryInstanceDto? artifactoryInstance = null;
            if (!string.IsNullOrEmpty(model.LfsArtifactoryInstance))
            {
                artifactoryInstance = artifactoryInstanceService.GetArtifactoryInstanceByName(model.LfsArtifactoryInstance);
                if (artifactoryInstance == null)
                {
                    throw new NotFoundException("artifactory instance", model.LfsArtifactoryInstance);
                }
            }
            var githubInstance = githubInstanceService.Get(scmSplit.GithubInstanceId);
            if (githubInstance == null)
            {
                throw new NotFoundException("GitHub instance", scmSplit.GithubInstanceId);
            }
            var sourceCode = bomService.CreateSourceCode(scmSplit.GithubInstanceId, scmSplit.Path, model.ScmCommit);
            var record = new CodeExport
            {
                BomId = bomService.LookupBomId(model.BuildRecordId),
                BomType = model.BomType,
                ScmType = model.ScmType,
                ScmVersion = model.ScmVersion,
                ScmProtocol = scmSplit.Protocol,
                ScmServer = scmSplit.Server,
                ScmBranch = model.ScmBranch,
                SourceCodeId = sourceCode.Id,
                Credential = model.Credential,
                TimeStamp = timeProvider.GetUtcNow().UtcDateTime,
                LfsRepository = model.LfsRepository,
                LfsArtifactoryInstance = artifactoryInstance == null ? null : artifactoryInstance.Id,
            };
            bomService.CreateCodeExportRecord(record);
            return SourceCodeDto.Create(new FlatSourceCode { SourceCode = sourceCode, GithubInstance = githubInstance });
        }

        /// <summary>
        /// Creates a record of an eCM dependency.
        /// </summary>
        /// <param name="model">Ecm dependency details.</param>
        [HttpPost("EcmDependency")]
        [ValidateModelFilter]
        [ProductAction(AuthorizationArgumentsType.BuildRecordIdInModel, "BuildRecordId")]
        [ProducesResponseType(204)]
        [SwaggerResponse(400, "Bom is locked.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Bom not found.", typeof(ErrorResponse))]
        public void EcmDependency([Required] EcmDependencyModel model)
        {
            // Check a BOM record exists for this Build Record ID (it needs to exist)
            if (!bomService.DoesBomExist(model.BuildRecordId))
            {
                throw new BomNotFoundException(model.BuildRecordId);
            }
            // Ensure the BOM isn't locked
            if (bomService.IsBomLocked(model.BuildRecordId))
            {
                throw new BomIsLockedException(model.BuildRecordId);
            }
            bomService.CreateEcmDependencyRecord(
                new EcmDependency
                {
                    BomId = bomService.LookupBomId(model.BuildRecordId),
                    BomType = model.BomType,
                    EcmMasterId = model.EcmMasterId,
                    EcmProjectName = model.EcmProjectName,
                    EcmBuildNumber = model.EcmBuildNumber,
                    EcmPackageNumber = model.EcmPackageNumber,
                    EcmVersion = model.EcmVersion,
                    TimeStamp = timeProvider.GetUtcNow().UtcDateTime,
                }
            );
        }

        /// <summary>
        /// Creates a record of an Orbit dependency for a build.
        /// </summary>
        /// <param name="model">Orbit dependency details.</param>
        [HttpPost("OrbitDependency")]
        [ValidateModelFilter]
        [ProductAction(AuthorizationArgumentsType.BuildRecordIdInModel, "BuildRecordId")]
        [ProducesResponseType(204)]
        [SwaggerResponse(400, "Bom is locked.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Bom not found.", typeof(ErrorResponse))]
        public void OrbitDependency([Required] OrbitDependencyModel model)
        {
            // Check a BOM record exists for this Build Record ID (it needs to exist)
            if (!bomService.DoesBomExist(model.BuildRecordId))
            {
                throw new BomNotFoundException(model.BuildRecordId);
            }
            // Ensure the BOM isn't locked
            if (bomService.IsBomLocked(model.BuildRecordId))
            {
                throw new BomIsLockedException(model.BuildRecordId);
            }
            bomService.CreateOrbitDependencyRecord(
                new OrbitDependency
                {
                    BomId = bomService.LookupBomId(model.BuildRecordId),
                    BuildRecordId = model.BuildRecordId,
                    BomType = model.BomType,
                    DependencyBuildRecordId = model.DependencyBuildRecordId,
                    TimeStamp = timeProvider.GetUtcNow().UtcDateTime,
                }
            );
        }

        /// <summary>
        /// Locks a BOM record, so that it can't be edited.
        /// </summary>
        /// <param name="model">The build record id to lock.</param>
        [HttpPost("LockBom")]
        [ValidateModelFilter]
        [ProductAction(AuthorizationArgumentsType.BuildRecordIdInModel, "BuildRecordId")]
        [ProducesResponseType(204)]
        [SwaggerResponse(400, "Bom is locked.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Bom not found.", typeof(ErrorResponse))]
        public void LockBom([Required] LockBomModel model)
        {
            // Should only be one BOM per BuildRecordId
            var bom = bomService.GetBomByBuildId(model.BuildRecordId);
            if (bom == null)
            {
                throw new BomNotFoundException(model.BuildRecordId);
            }
            // Check that this Bom isn't already locked
            if (bomService.IsBomLocked(model.BuildRecordId))
            {
                throw new BomIsLockedException(model.BuildRecordId);
            }
            bomService.LockBom(bom.BomId);
        }

        /// <summary>
        /// Adds a symbol transaction id to a BOM.
        /// </summary>
        /// <param name="model">The symbol transaction model.</param>
        [HttpPost("SymbolTransaction")]
        [ValidateModelFilter]
        [ProductAction(AuthorizationArgumentsType.BuildRecordIdInModel, "BuildRecordId")]
        [ProducesResponseType(204)]
        [SwaggerResponse(400, "Bom is locked.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Bom not found.", typeof(ErrorResponse))]
        public void SymbolTransaction([Required] SymbolTransactionModel model)
        {
            // Find the row we need to update
            var bomRecord = bomService.GetBomByBuildId(model.BuildRecordId);
            if (bomRecord == null)
            {
                throw new BomNotFoundException(model.BuildRecordId);
            }
            // Ensure the BOM isn't locked
            if (bomService.IsBomLocked(model.BuildRecordId))
            {
                throw new BomIsLockedException(model.BuildRecordId);
            }
            bomService.CreateSymbolTransaction(new SymbolTransaction { BomId = bomRecord.BomId, TransactionId = model.TransactionId });
        }

        /// <summary>
        /// Returns an external BOM record.
        /// </summary>
        /// <param name="buildRecordId">The build record id.</param>
        /// <returns>The external BOM record.</returns>
        [HttpGet("ExternalBom")]
        [ProducesResponseType(typeof(ExternalBomDto), 200)]
        [SwaggerResponse(404, "Bom not found.", typeof(ErrorResponse))]
        public ExternalBomDto ExternalBom([Required] int buildRecordId)
        {
            var bom = bomService.GetExternalBom(buildRecordId);
            if (bom == null)
            {
                throw new BomNotFoundException(buildRecordId);
            }
            return bom;
        }

        /// <summary>
        /// Returns the build dependency details for displaying a graph.
        /// </summary>
        /// <param name="buildRecordId">The build record id.</param>
        /// <param name="depth">Optional recursion depth.</param>
        /// <returns>The dependency graph object.</returns>
        [HttpGet("BuildDependencyGraph")]
        public DependencyGraph BuildDependencyGraph([Required] int buildRecordId, int depth = 1)
        {
            return bomService.GetDependencyGraph(buildRecordId, depth);
        }

        /// <summary>
        /// Returns the build dependency details for displaying a table.
        /// </summary>
        /// <param name="buildRecordId">The build record id.</param>
        /// <returns>The dependency table object.</returns>
        [HttpGet("BuildDependencyTable")]
        public AllBuildDependenciesDto BuildDependencyTable([Required] int buildRecordId)
        {
            return bomService.GetBuildDependencies(buildRecordId);
        }

        /// <summary>
        /// Creates a record of an artifactory dependency.
        /// </summary>
        /// <param name="model">The artifactory dependency model.</param>
        [HttpPost("ArtifactoryDependency")]
        [ValidateModelFilter]
        [ProductAction(AuthorizationArgumentsType.BuildRecordIdInModel, "BuildRecordId")]
        [ProducesResponseType(204)]
        [SwaggerResponse(404, "Bom not found.", typeof(ErrorResponse))]
        [SwaggerResponse(404, "Artifactory instance not found.", typeof(ErrorResponse))]
        public void ArtifactoryDependency([Required] ArtifactoryDependencyModel model)
        {
            var bom = bomService.GetBomByBuildId(model.BuildRecordId);
            if (bom == null)
            {
                throw new BomNotFoundException(model.BuildRecordId);
            }
            //Validate Artifactory Instance
            var ai = artifactoryInstanceService.GetArtifactoryInstanceByName(model.ArtifactoryInstanceName);
            if (ai == null)
            {
                throw new NotFoundException("artifactory instance", model.ArtifactoryInstanceName);
            }
            bomService.CreateArtifactoryDependencyRecord(
                new ArtifactoryDependency
                {
                    BomId = bom.BomId,
                    ArtifactoryInstanceId = ai.Id,
                    ArtifactoryDependencyFiles = model.Files.Select(s => new ArtifactoryDependencyFile { Name = s }).ToList(),
                    Timestamp = timeProvider.GetUtcNow().UtcDateTime,
                    Root = model.Root,
                }
            );
        }

        /// <summary>
        /// Returns a list an artifactory dependencies for a build.
        /// </summary>
        /// <param name="buildRecordId">The build record id.</param>
        /// <returns>The list of artifactory dependencies.</returns>
        [HttpGet("ArtifactoryDependencies")]
        public IEnumerable<ArtifactoryDependencyDto> ArtifactoryDependencies([Required] int buildRecordId)
        {
            return bomService.GetArtifactoryDependenciesByBuildId(buildRecordId);
        }
    }
}
