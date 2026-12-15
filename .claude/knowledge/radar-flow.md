# Radar - how it actually works (flow reference)

_Generated 2026-06-10T06:47:36Z by ``build-radar-flow-doc.ps1`` from ``state/radar-domains-research.json`` (the 10-domain ``radar-deep-research-for-mcp`` workflow). Re-run the script to regenerate. The companion file is ``radar-api.md`` which covers the controller surface + auth deep-dive._

This doc is organised by **domain**, not by controller. Each section answers "how does X work end-to-end in Radar" with entities + endpoints + ordered flow steps + key file:line citations.

## Table of contents

1. [Mental model](#mental-model)
2. [Quick stats](#quick-stats)
3. [BOM (Bill of Materials)](#bom-bill-of-materials)
4. [BuildRecord lifecycle (BuildController + BuildService + BuildRepository + entire BuildRecords/* satellite-table family)](#buildrecord-lifecycle-buildcontroller-buildservice-buildrepository-entire-buildrecords-satellitetable-family)
5. [Jenkins -> Radar callbacks (how Jenkins / pipeline-common talks to Radar)](#jenkins-radar-callbacks-how-jenkins-pipelinecommon-talks-to-radar)
6. [Promotion / Milestones / Build Lifecycle Stages](#promotion-milestones-build-lifecycle-stages)
7. [Test / Quality / Security results (Radar Backend)](#test-quality-security-results-radar-backend)
8. [Permissions & Authorization Resolution](#permissions-authorization-resolution)
9. [Server lifecycle (provisioning, configure, reboot, destroy, blue/green standby, script execution)](#server-lifecycle-provisioning-configure-reboot-destroy-bluegreen-standby-script-execution)
10. [BuildSystem / ComponentConfig catalog (configuration plane)](#buildsystem-componentconfig-catalog-configuration-plane)
11. [Notifications, Webhooks, Events](#notifications-webhooks-events)
12. [Miscellaneous Controllers + Dependent-Chain Composite Tools](#miscellaneous-controllers-dependentchain-composite-tools)
13. [Dependent-chain catalogue](#dependent-chain-catalogue)
14. [Composite-tool suggestions (drives the MCP design)](#composite-tool-suggestions)

## Mental model

Radar is the **source-of-truth registry** behind Orbit: it owns Products, the Components inside them, the BuildSystemJobs that build those components, the Servers (Jenkins instances) those jobs run on, and the BuildRecords those jobs produce. Jenkins is the **execution layer**: it runs the jobs, calls back into Radar over REST to register every state change, and reads from Radar whenever it needs config that the dev wrote in the Radar UI.

Roughly:

```
 Product
   |
   +-- Server (Jenkins instance, 1:1 active)
   |
   +-- Component
         |
         +-- ComponentConfig (variant - branch strategy, retention, etc)
               |
               +-- BuildSystemJob (a Jenkins pipeline)
                     |
                     +-- BuildRecord (one per Jenkins build)
                           |
                           +-- BuildSteps[]   (pipeline-common posts each stage)
                           +-- Bom            (Bill of Materials - what went in)
                           |     +-- CodeExport[]               (git checkouts)
                           |     +-- OrbitDependency[]          (upstream Orbit builds)
                           |     +-- EcmDependency[]            (ECM packages)
                           |     +-- ArtifactoryDependency[]    (binary deps)
                           |     +-- SymbolTransaction[]        (symbol-server pushes)
                           +-- TestResults / AVScan / Defects / CodeCoverage
                           +-- Promotion[]    (advance through milestones)
```

## Quick stats

| Metric | Count |
|---|---:|
| Domains documented | 10 |
| Entities | 99 |
| API endpoints | 248 |
| Multi-step flows | 58 |
| Composite-tool suggestions | 84 |

## BOM (Bill of Materials)

### Summary

A BOM in Radar is a **per-BuildRecord** ledger of how a build was assembled: the build system used, every dependency the build pulled in (other Orbit builds, ECM packages, Artifactory artifacts, Git checkouts), the symbol-server transaction, AV DAT version, and a one-way `BomLocked` flag that freezes amendments. The root row is the `BOM` table (`Bom.cs:9-56`); around it sit child tables for each dependency class (`CodeExport`, `OrbitDependency`, `EcmDependency`, `ArtifactoryDependency` + `ArtifactoryDependencyFile`, `SymbolTransaction`, `EcmMasterRecord`). The BOM is created by `pipeline-common/vars/bom.groovy:4-18` (`initBOM()`) immediately after the build record exists, then accreted to throughout the pipeline by `scmBOM`, `orbitBOM`, `eCMBOM`, `avDatVersion`, `ecmMockedRecordID`, and finally sealed by `lockBOM()` -- once locked, every mutating endpoint throws `BomIsLockedException`. Read side is consumed by the Radar UI (build-details Dependencies tab via `Bom/BuildDependencyTable` and the dependency graph via `Bom/BuildDependencyGraph`) and by downstream/external consumers via `Bom/ExternalBom`. There is one BOM per build (`POST Bom/Bom` rejects with 400 if `DoesBomExist(BuildRecordId)`), no versioning, no soft-delete, no diff/compare endpoint.

### Entities

**Bom** (`repos/radar-backend/RadarBackend/Models/Entities/Bom.cs:9-56`)
- _Purpose:_ Root per-BuildRecord BOM row. One per build; rejects second insert. Owns Lock flag.
- _Fields:_ `BomId (PK)`, `BuildRecordId (FK, 1:1 via uniqueness check)`, `BomType (e.g. 'BuildSystem Environment')`, `BuildSystem (e.g. 'Orbit')`, `BuildSystemVersion`, `AntiVirusDatVer (nullable, set later via Build/AntivirusDatVer)`, `BomLocked (nullable int; 1 means locked)`, `EcmMockMasterRecordId (nullable scalar -- separate from EcmMasterRecord child table)`, `OriginalIdentifier (copy of BuildRecordId at create time)`
- _FKs:_ `BuildRecordId -> BuildRecord`
- _Enums/statuses:_
  - BomLocked = NULL -> editable
  - BomLocked = 1 -> frozen, all mutating endpoints 400
- _Lifecycle:_ Created by pipeline-common/vars/bom.groovy initBOM() right after BuildRecord exists; amended by CodeExport/Orbit/Ecm/Artifactory/Symbol calls; sealed by LockBom; never deleted; no versioning.

**CodeExport** (`repos/radar-backend/RadarBackend/Models/Entities/CodeExport.cs:9-57`)
- _Purpose:_ One row per source-control checkout that fed the build. Links Bom -> SourceCode (composite-unique GitHub+path+commit) -> GithubInstance.
- _Fields:_ `CodeExportId (PK)`, `BomId (FK, nullable)`, `BomType (e.g. 'SCM', 'Build')`, `ScmType ('GIT', 'SVN')`, `ScmVersion`, `ScmProtocol`, `ScmServer`, `ScmBranch`, `Credential`, `SourceCodeId (FK)`, `LfsRepository`, `LfsArtifactoryInstance (FK nullable)`, `TimeStamp`
- _FKs:_ `BomId -> Bom`, `SourceCodeId -> SourceCode`, `LfsArtifactoryInstance -> ArtifactoryInstance`
- _Lifecycle:_ Appended via POST bom/CodeExport per checkout; tagging side-effect when scmBOM is given a tag name (TagGithubRef). Refused after lock.

**SourceCode** (`repos/radar-backend/RadarBackend/Models/Entities/SourceCode.cs:9-33`)
- _Purpose:_ Deduped record of a (GitHubInstance, repo path, commit SHA) tuple. Many CodeExports can share one SourceCode if the same commit is checked out by multiple builds.
- _Fields:_ `Id (PK)`, `GithubInstanceId (FK)`, `ScmPath`, `ScmCommit`
- _FKs:_ `GithubInstanceId -> GithubInstance`
- _Lifecycle:_ Created or fetched by BomRepository.CreateSourceCode -- get-or-create on the composite unique index IX_SourceCode_Composite.

**OrbitDependency** (`repos/radar-backend/RadarBackend/Models/Entities/OrbitDependency.cs:9-37`)
- _Purpose:_ Edge from this build to another Orbit build that it depended on. Powers the dependency graph and 'upstream/downstream' views.
- _Fields:_ `OrbitDependencyId (PK)`, `BomId (FK)`, `BuildRecordId (parent)`, `DependencyBuildRecordId (child)`, `BomType (e.g. 'Orbit')`, `TimeStamp`
- _FKs:_ `BomId -> Bom`, `BuildRecordId -> BuildRecord (OrbitDependencyBuildRecords inverse)`, `DependencyBuildRecordId -> BuildRecord (OrbitDependencyDependencyBuildRecords inverse)`
- _Lifecycle:_ POST bom/OrbitDependency per upstream dependency; never updated; consumed by graph + dependency table.

**EcmDependency** (`repos/radar-backend/RadarBackend/Models/Entities/EcmDependency.cs:9-38`)
- _Purpose:_ ECM-system dependency (project/build/package/version triple).
- _Fields:_ `EcmDependencyId (PK)`, `BomId (FK)`, `BomType (always 'SCM' in pipeline-common)`, `EcmMasterId`, `EcmProjectName`, `EcmBuildNumber`, `EcmPackageNumber (nullable)`, `EcmVersion`, `TimeStamp`
- _FKs:_ `BomId -> Bom`
- _Lifecycle:_ POST bom/EcmDependency per ECM upstream; rendered as ECM_BUILD / ECM_PACKAGE nodes in the dependency graph (negative node ids).

**EcmMasterRecord** (`repos/radar-backend/RadarBackend/Models/Entities/EcmMasterRecord.cs:9-22`)
- _Purpose:_ Secondary join row holding any additional ECM mock master record ids for the BOM (the BOM also has a single scalar EcmMockMasterRecordId column on Bom itself, but updates accumulate here).
- _Fields:_ `Id (PK)`, `BomId (FK)`, `EcmMockMasterRecordId`
- _FKs:_ `BomId -> Bom`
- _Lifecycle:_ Each POST bom/EcmMockMasterRecord appends one row (no upsert) via BomRepository.UpdateEcmMockMasterRecordId despite the method name; surfaced via GET bom/EcmMockMasterRecord -> IntListQueryResult.

**ArtifactoryDependency** (`repos/radar-backend/RadarBackend/Models/Entities/ArtifactoryDependency.cs:9-34`)
- _Purpose:_ One row per Artifactory upload root that fed the build.
- _Fields:_ `Id (PK)`, `BomId (FK)`, `Root (path/AQL root)`, `ArtifactoryInstanceId (FK)`, `Timestamp`
- _FKs:_ `BomId -> Bom`, `ArtifactoryInstanceId -> ArtifactoryInstance`
- _Lifecycle:_ POST bom/ArtifactoryDependency; controller validates the Artifactory instance name exists; child files inserted at the same time.

**ArtifactoryDependencyFile** (`repos/radar-backend/RadarBackend/Models/Entities/ArtifactoryDependencyFile.cs:9-22`)
- _Purpose:_ File names under an ArtifactoryDependency.Root. Owned by ArtifactoryDependency.
- _Fields:_ `Id (PK)`, `ArtifactoryDependencyId (FK)`, `Name`
- _FKs:_ `ArtifactoryDependencyId -> ArtifactoryDependency`
- _Lifecycle:_ Inserted in the same SaveChanges as the parent ArtifactoryDependency.

**SymbolTransaction** (`repos/radar-backend/RadarBackend/Models/Entities/SymbolTransaction.cs:9-23`)
- _Purpose:_ Holds the Microsoft Symbol Server transaction id used by the build, so signed binaries can be retrieved/retired later.
- _Fields:_ `Id (PK)`, `BomId (FK)`, `TransactionId (string, max 10)`
- _FKs:_ `BomId -> Bom`
- _Lifecycle:_ POST bom/SymbolTransaction once per symbol push; refused after lock.

**ComponentFilesToExcludeWhitelist (a.k.a. WhitelistingExclusions)** (`repos/radar-backend/RadarBackend/Repositories/impl/BomRepository.cs:100-108`)
- _Purpose:_ Lives on ComponentConfig (not on Bom), but materialized into the BOM read DTO as WhitelistingExclusions. Files that AV scan / VerDir should ignore for this component.
- _Fields:_ `See WhitelistingStatus.cs + ComponentConfig.WhitelistingExclusions`
- _FKs:_ `ComponentConfigId`
- _Lifecycle:_ Per-component config; surfaced in BomDto by BomRepository.GetWhitelistExclusionFilesByBuildRecordID joining BuildRecord -> Component -> ComponentConfig.

### Endpoints

| Method | Path | Purpose | Auth | Callers | Prerequisites |
|---|---|---|---|---|---|
| GET | `/api/Bom/Bom?buildRecordId={int}` | Fetch the assembled BomDto for one build (root BOM row + all code exports + ecm deps + orbit deps + symbol txns + whitelisting exclusions). 404 if no BOM yet. | JWT (no [ProductAction] -- any logged-in user) | Radar UI build-details view (implicit via dependencies/graph epics) | A BuildRecord must exist (POST Build/BuildRecord) and POST Bom/Bom must have been called first |
| POST | `/api/Bom/Bom` | INITIALIZE the BOM for a build. Called once per build immediately after BuildRecord create. Rejects duplicate with 400. Sets OriginalIdentifier = BuildRecordId. | JWT + [ProductAction(BuildRecordIdInModel, 'BuildRecordId')] | pipeline-common bom.groovy initBOM (line 4-18); orbit-pypeline radar bom create-bom (orbit_pypeline/lib/radar/bom/create_bom.py:39 -- posts to 'bom/bom' lowercase, ASP.NET routing case-insensitive) | POST Build/BuildRecord (need a BuildRecordId) |
| GET | `/api/Bom/EcmMockMasterRecord?buildRecordId={int}` | Return all ECM-mock master record ids attached to the BOM via EcmMasterRecord child rows. | JWT | Unknown UI; data exposure for ECM mock integrations | POST Bom/Bom |
| POST | `/api/Bom/EcmMockMasterRecord` | Append an ECM-mock master record id to the BOM (does NOT overwrite -- inserts an EcmMasterRecord row each call). | JWT + [ProductAction(BuildRecordIdInModel, 'BuildRecordID')] | pipeline-common bom.groovy ecmMockedRecordID (line 175-186); orbit-pypeline radar bom set-ecm-mock-master-record | POST Bom/Bom |
| POST | `/api/Bom/CodeExport` | Record a source-control checkout. Parses ScmUrl into GitHubInstance/path, get-or-creates SourceCode (dedup), validates LFS Artifactory instance if LfsRepository given, inserts CodeExport. | JWT + [ProductAction(BuildRecordIdInModel, 'BuildRecordId')] | pipeline-common bom.groovy scmBOM (line 43-67); orbit-pypeline radar bom add-code-export | POST Bom/Bom; GitHub instance for the URL host must be registered in GithubInstances; If LfsRepository: ArtifactoryInstance with that name must exist |
| POST | `/api/Bom/EcmDependency` | Record an ECM upstream dependency. | JWT + [ProductAction] | pipeline-common bom.groovy eCMBOM (line 89-108); orbit-pypeline radar bom add-ecm-dependency | POST Bom/Bom |
| POST | `/api/Bom/OrbitDependency` | Record an Orbit-to-Orbit upstream dependency (used to build the dependency graph). | JWT + [ProductAction] | pipeline-common bom.groovy orbitBOM (line 121-133); orbit-pypeline radar bom add-orbit-dependency | POST Bom/Bom for THIS build; POST Build/BuildRecord for DependencyBuildRecordId (FK enforced) |
| POST | `/api/Bom/LockBom` | ONE-WAY freeze. Sets Bom.BomLocked = 1. All subsequent CodeExport/Ecm/Orbit/Artifactory/Symbol/EcmMockMasterRecord POSTs return 400. | JWT + [ProductAction] | pipeline-common bom.groovy lockBOM (line 195-203); orbit-pypeline radar bom lock-bom | All amendments must be done first |
| POST | `/api/Bom/SymbolTransaction` | Record a Microsoft Symbol Server transaction id. | JWT + [ProductAction] | pipeline-common (radar.groovy / signing flows); orbit-pypeline radar bom add-symbol-transaction | POST Bom/Bom |
| GET | `/api/Bom/ExternalBom?buildRecordId={int}` | Read-only EXTERNAL-AUDIT view: flattens BOM into a single doc with product long name, build number(+package), milestone, build date, build-script SHA, source-code SHAs[], and combined Ecm+Orbit dependency list with display fields and Trellix-URL links. | JWT | External/audit consumers (not the in-app dependencies tab -- that uses BuildDependencyTable) | BuildRecord + BOM exist; milestone, product, code exports inferred |
| GET | `/api/Bom/BuildDependencyGraph?buildRecordId={int}&depth={int,default=1,max=10}` | Build a renderable graph (nodes+edges+groups+legend+tooltips+urls) covering Orbit AND ECM upstreams up to N levels deep. Backed by CompleteGraphHelper = OrbitGraphHelper + EcmGraphHelper merged. Orbit ids positive, ECM master id * -1 = negative ids. | JWT | radar-client redux/epics/build/fetchGraphEpic.ts:16 -> bom/BuildDependencyGraph | BOM rows exist for the root and any traversed parents |
| GET | `/api/Bom/BuildDependencyTable?buildRecordId={int}` | Tabular view of every dependency class for one build, used by the Dependencies tab of the build-details page. | JWT | radar-client redux/epics/build/fetchDependenciesEpic.ts:10 -> Bom/BuildDependencyTable | BOM exists; otherwise lists are empty (no 404) |
| POST | `/api/Bom/ArtifactoryDependency` | Record an Artifactory dependency (root + list of files), validating the Artifactory instance exists. | JWT + [ProductAction] | pipeline-common (artifacts.groovy / bom.groovy patterns) | POST Bom/Bom; Artifactory instance must exist (GET ArtifactoryInstance/getByName) |
| GET | `/api/Bom/ArtifactoryDependencies?buildRecordId={int}` | List all Artifactory dependencies (with files grouped) for a build. | JWT | Indirectly via BuildDependencyTable; direct callers not found | BOM + ArtifactoryDependency rows |

#### Request / response shapes

`GET /api/Bom/Bom?buildRecordId={int}`
- _Request:_ Query: buildRecordId (required int)
- _Response:_ BomDto { BuildRecordID, BomType, BuildSystem, BuildSystemVersion, AntiVirusDatVer, EcmMockMasterRecordId, WhitelistingExclusions[], CodeExports[CodeExportDto], EcmDependencies[EcmDependencyDto], OrbitDependencies[OrbitDependencyDto], SymbolTransactions[SymbolTransactionDto] }

`POST /api/Bom/Bom`
- _Request:_ BomModel { BuildRecordId, BomType, BuildSystem, BuildSystemVersion } -- all required
- _Response:_ 204 No Content; 400 'A BOM record already exists for this build.'

`GET /api/Bom/EcmMockMasterRecord?buildRecordId={int}`
- _Request:_ Query: buildRecordId
- _Response:_ IntListQueryResult { Result: int[] }

`POST /api/Bom/EcmMockMasterRecord`
- _Request:_ EcmMockMasterRecord { BuildRecordID, EcmMockMasterRecordId }
- _Response:_ 204; 400 'Bom is locked'; 404 BomNotFound

`POST /api/Bom/CodeExport`
- _Request:_ CodeExportModel { BuildRecordId, BomType, ScmType ('GIT'\|'SVN'), ScmVersion, ScmCommit, ScmBranch?, Credential, ScmUrl, LfsRepository?, LfsArtifactoryInstance? }
- _Response:_ SourceCodeDto (200); 400 if LFS pair inconsistent; 404 if GitHub instance not registered; 400 if locked

`POST /api/Bom/EcmDependency`
- _Request:_ EcmDependencyModel { BuildRecordId, BomType, EcmMasterId, EcmProjectName, EcmBuildNumber, EcmPackageNumber, EcmVersion }
- _Response:_ 204; 400 locked; 404 BomNotFound

`POST /api/Bom/OrbitDependency`
- _Request:_ OrbitDependencyModel { BuildRecordId, BomType, DependencyBuildRecordId }
- _Response:_ 204; 400 locked; 404 BomNotFound

`POST /api/Bom/LockBom`
- _Request:_ LockBomModel { BuildRecordId }
- _Response:_ 204; 400 if already locked; 404 BomNotFound

`POST /api/Bom/SymbolTransaction`
- _Request:_ SymbolTransactionModel { BuildRecordId, TransactionId (<=10 chars) }
- _Response:_ 204; 400 locked; 404 BomNotFound

`GET /api/Bom/ExternalBom?buildRecordId={int}`
- _Request:_ Query: buildRecordId
- _Response:_ ExternalBomDto { Name, BuildRecordID, BuildNumber, BuildMilestone, BuildSystem, BuildDate, BuildScriptScmSHA, SourceCodeScmSHA[], Dependencies[ExternalBomDependencyDto{Source,Name,Version,BuildNumber,BuildMilestone,Link,DependencyBuildRecordId}] }

`GET /api/Bom/BuildDependencyGraph?buildRecordId={int}&depth={int,default=1,max=10}`
- _Request:_ Query: buildRecordId, depth (capped at 10)
- _Response:_ DependencyGraph { depth, nodes[Node{id,name,group,color}], edges[[int,int]], groups[string], tooltips{id:html}, urls{id:string}, legend[LegendEntry] }

`GET /api/Bom/BuildDependencyTable?buildRecordId={int}`
- _Request:_ Query: buildRecordId
- _Response:_ AllBuildDependenciesDto { ArtifactoryDependencies, OrbitDependencies (downstream), UpstreamOrbitDependencies, EcmDependencies, GitCheckouts }

`POST /api/Bom/ArtifactoryDependency`
- _Request:_ ArtifactoryDependencyModel { BuildRecordId, ArtifactoryInstanceName, Root, Files[] (min 1) }
- _Response:_ 204; 404 BomNotFound / artifactory instance not found

`GET /api/Bom/ArtifactoryDependencies?buildRecordId={int}`
- _Request:_ Query: buildRecordId
- _Response:_ IEnumerable<ArtifactoryDependencyDto> (each with Files[])

### Flows (multi-step operations)

**BOM lifecycle for one build (pipeline-common driven)**
- _Trigger:_ Jenkins pipeline reaches the BOM stage after BuildRecord create.
- _Steps:_
  1. POST Build/BuildRecord -> get BuildRecordId (NOT a BOM endpoint, but prerequisite)
  2. POST Bom/Bom { BuildRecordId, BomType:'BuildSystem Environment', BuildSystem:'Orbit', BuildSystemVersion } -- pipeline-common/vars/bom.groovy:4-18
  3. Loop per Git checkout: POST Bom/CodeExport { BuildRecordId, BomType, ScmType:'GIT', ScmCommit, ScmBranch, Credential, ScmUrl, LfsRepository? } -- bom.groovy:43-67
  4. Loop per upstream Orbit build: POST Bom/OrbitDependency { BuildRecordId, BomType:'Orbit', DependencyBuildRecordId } -- bom.groovy:121-133
  5. Loop per ECM dep: POST Bom/EcmDependency { ... } -- bom.groovy:89-108
  6. Loop per Artifactory upload root: POST Bom/ArtifactoryDependency { BuildRecordId, ArtifactoryInstanceName, Root, Files[] }
  7. Symbol push (Windows builds): POST Bom/SymbolTransaction { BuildRecordId, TransactionId }
  8. Mocked ECM (if applicable): POST Bom/EcmMockMasterRecord { BuildRecordID, EcmMockMasterRecordId } -- bom.groovy:175-186
  9. AV scan done: POST Build/AntivirusDatVer { BuildRecordId, Version } -- NOT a BomController route despite pipeline-common naming it 'bom/AntiVirusDatVer' (URL is dead; the actual updater is BuildController.AntivirusDatVer at BuildController.cs:815-824 calling BuildService.UpdateAvDatVersion)
  10. POST Bom/LockBom { BuildRecordId } -- bom.groovy:195-203 -- BOM is now immutable
- _Outputs:_ BOM, CodeExport(s), OrbitDependency(s), EcmDependency(s), ArtifactoryDependency(s) + ArtifactoryDependencyFile(s), SymbolTransaction(s), EcmMasterRecord(s) rows all written; Bom.BomLocked=1.
- _Failure modes:_
  - Calling POST Bom/Bom twice for same BuildRecordId -> 400 'A BOM record already exists for this build.'
  - Any mutating call after Lock -> 400 BomIsLockedException
  - POST Bom/CodeExport with ScmUrl whose host doesn't match any registered GithubInstance -> 400 'Failed to validate hostname'
  - POST Bom/CodeExport with LfsRepository but no LfsArtifactoryInstance -> 400 'LfsArtifactoryInstance must be included when LfsRepository is not null.'
  - POST Bom/OrbitDependency with non-existent DependencyBuildRecordId -> FK violation 500 (no pre-check)

**UI dependency view render**
- _Trigger:_ User opens the Dependencies tab on a build detail page in radar-client.
- _Steps:_
  1. fetchDependenciesEpic dispatches GET Bom/BuildDependencyTable?BuildRecordId=N (radar-client/src/redux/epics/build/fetchDependenciesEpic.ts:10)
  2. BomController.BuildDependencyTable -> BomService.GetBuildDependencies -> 5 sub-queries (ArtifactoryDeps, OrbitDeps downstream, UpstreamOrbitDeps, EcmDeps, GitCheckouts)
  3. Each row is decorated with Trellix-URL links via TrellixUrl.ForRadar for click-through to the dependency build
- _Outputs:_ AllBuildDependenciesDto rendered as table.
- _Failure modes:_
  - If BOM doesn't exist yet the lists are empty (no error)

**UI dependency graph render**
- _Trigger:_ User opens the dependency-graph view.
- _Steps:_
  1. fetchGraphEpic dispatches GET bom/BuildDependencyGraph?buildRecordId=N&depth=D (radar-client/src/redux/epics/build/fetchGraphEpic.ts:16)
  2. BomController.BuildDependencyGraph -> BomService.GetDependencyGraph -> IGraphHelper (CompleteGraphHelper = OrbitGraphHelper + EcmGraphHelper merged via GraphHelper)
  3. OrbitGraphHelper recursively walks OrbitDependencies via BomRepository.GetDependencyIds up to depth (capped 10), builds edges, then BomRepository.GetBuildInfo enriches each id with product/component/config/milestone, classifies node group (THIS_BUILD / ORBIT_BUILD / ORBIT_PACKAGE / ECM_BUILD / ECM_PACKAGE) and assigns color per GraphGroup enum
  4. EcmGraphHelper adds ECM nodes (negative ids = ecm master id * -1)
  5. Result merged -> DependencyGraph with nodes/edges/groups/tooltips/urls/legend
- _Outputs:_ DependencyGraph JSON the UI renders as a node-link diagram.
- _Failure modes:_
  - Depth implicitly capped at 10 even if caller requests more (BomService.GetDependencyGraph: Math.Min(depth,10))
  - Recursive walks could be expensive for deep dependency trees -- no caching

**External BOM export**
- _Trigger:_ External/audit consumer calls GET Bom/ExternalBom.
- _Steps:_
  1. BomController.ExternalBom -> BomService.GetExternalBom
  2. Loads BuildRecord, Bom, BuildMilestone, Product, CodeExports, EcmDeps, FlatOrbitDeps
  3. Builds ExternalBomDto -- pulls BuildScriptScmSHA from CodeExport whose BomType lower-case == 'build', SourceCodeScmSHA[] from BomType == 'scm'
  4. Appends all Ecm + Orbit dependencies into a single flat Dependencies list with Trellix URLs
- _Outputs:_ ExternalBomDto JSON.
- _Failure modes:_
  - Returns null -> 404 BomNotFound if no BOM yet

### Key files in radar-backend

- `repos/radar-backend/RadarBackend/Controllers/BomController.cs` - All 14 BOM HTTP endpoints (GET Bom, POST Bom, GET/POST EcmMockMasterRecord, POST CodeExport, POST EcmDependency, POST OrbitDependency, POST LockBom, POST SymbolTransaction, GET ExternalBom, GET BuildDependencyGraph, GET BuildDependencyTable, POST ArtifactoryDependency, GET ArtifactoryDependencies). Lock + 404 + product-action gating applied per route. (`39-403`)
- `repos/radar-backend/RadarBackend/Services/IBomService.cs` - BOM service interface -- the exact surface other code wires to (24 methods). (`10-38`)
- `repos/radar-backend/RadarBackend/Services/impl/BomService.cs` - BOM business logic: dedup SourceCode, build ParsedGithubUrl, assemble BomDto and ExternalBomDto, hand graph work off to IGraphHelper. (`1-404`)
- `repos/radar-backend/RadarBackend/Repositories/IBomRepository.cs` - Data-access surface -- 24 EF methods. Includes GetNumberOfUpstreamDependencies / GetNumberOfDownstreamDependencies + GetWhitelistExclusionFilesByBuildRecordID that are not exposed via HTTP but called internally. (`6-35`)
- `repos/radar-backend/RadarBackend/Repositories/impl/BomRepository.cs` - EF Core 9 implementation. Multiple AsNoTracking joins; GetCodeExports does post-query QwietAiScans fetch separately (line 339-344) to avoid join blow-up. (`16-450`)
- `repos/radar-backend/RadarBackend/Models/Entities/Bom.cs` - Root entity with [Table('BOM')]; navs to ArtifactoryDependencies, CodeExports, EcmDependencies, EcmMasterRecords, OrbitDependencies, SymbolTransactions. (`9-56`)
- `repos/radar-backend/RadarBackend/Models/Output/Bom/BomDto.cs` - Read DTO assembled from 6 separate queries. (`6-50`)
- `repos/radar-backend/RadarBackend/Models/Output/Bom/AllBuildDependenciesDto.cs` - Build-details Dependencies tab payload. (`3-13`)
- `repos/radar-backend/RadarBackend/Models/Output/Bom/External/ExternalBomDto.cs` - External-audit flat BOM (product name + build SHA + dep list with links). (`6-44`)
- `repos/radar-backend/RadarBackend/Models/Output/Bom/External/ExternalBomDependencyDto.cs` - Per-dep external row with click-through Trellix URL. (`6-52`)
- `repos/radar-backend/RadarBackend/Models/Local/BOM/Graph/DependencyGraph.cs` - Graph wire shape (nodes/edges/groups/tooltips/urls/legend) + Merge() used by CompleteGraphHelper. (`6-65`)
- `repos/radar-backend/RadarBackend/Models/Local/BOM/Graph/Groups/GraphGroup.cs` - Node color + label palette (THIS_BUILD blue, ORBIT_BUILD green, ORBIT_PACKAGE orange, ECM_BUILD purple, ECM_PACKAGE pink). (`7-29`)
- `repos/radar-backend/RadarBackend/Libraries/impl/OrbitGraphHelper.cs` - Recursive edge collection (max depth 10), node enrichment with product/component/milestone, group classification. (`14-141`)
- `repos/radar-backend/RadarBackend/Libraries/impl/CompleteGraphHelper.cs` - Wires Orbit + ECM graph helpers; IGraphHelper registered as Scoped via Dependencies.cs:65. (`11-13`)
- `repos/radar-backend/RadarBackend/Dependencies.cs` - DI: IGraphHelper->CompleteGraphHelper (L65), IBomService->BomService (L91), IBomRepository->BomRepository (L124). All Scoped. (`65, 91, 124`)
- `repos/pipeline-common/vars/bom.groovy` - Pipeline-common steps that write the BOM: initBOM, scmBOM, eCMBOM, orbitBOM, avDatVersion, ecmMockedRecordID, lockBOM. Token: orbit_radar_cred. (`4-203`)
- `repos/pipeline-common/vars/global.groovy` - URL map -- which Radar route each BOM step posts to (RADAR_API base + path). Note: 'AntiVirusDatVer' maps to 'bom/AntiVirusDatVer' but no such controller route exists. (`85-127`)
- `repos/orbit-pypeline/orbit_pypeline/lib/radar/bom/` - Python CLI counterparts (create-bom, add-code-export, add-ecm-dependency, add-orbit-dependency, add-symbol-transaction, lock-bom, set-ecm-mock-master-record, set-av-dat-version, set-agent). 'set-agent' POSTs to 'bom/agent' which has NO matching controller route -- likely dead/aspirational. (`create_bom.py:39, set_agent.py:34`)
- `repos/radar-client/src/redux/epics/build/fetchDependenciesEpic.ts` - UI consumer -- GET Bom/BuildDependencyTable?BuildRecordId=N for the Dependencies tab. (`10`)
- `repos/radar-client/src/redux/epics/build/fetchGraphEpic.ts` - UI consumer -- GET bom/BuildDependencyGraph?buildRecordId=N&depth=D for the graph view. (`16`)

### Open questions / things to verify

- pipeline-common/vars/global.groovy:95 maps 'AntiVirusDatVer' to 'bom/AntiVirusDatVer', but BomController has no such route -- the only AV-DAT writer is BuildController.AntivirusDatVer at /api/Build/AntivirusDatVer (BuildController.cs:815). Either the groovy is buggy (sends to a non-existent URL and quietly 404s) or there is a reverse-proxy rewrite that prepends /api and case-folds segments to land on Build/AntivirusDatVer. Needs verification with a live request.
- orbit-pypeline/orbit_pypeline/lib/radar/bom/set_agent.py POSTs to 'bom/agent' but there is NO BomController.Agent route and NO Agents/Bom join entity. Either the endpoint exists in a controller not yet read, was removed and the CLI is dead, or this is a planned-but-not-implemented feature. The CLI is described as 'Set build agents for a BOM record' but Bom.cs has no Agents collection.
- BomService.UpdateEcmMockMasterRecordId is named 'Update' but actually INSERTS into EcmMasterRecord every call (BomRepository.UpdateEcmMockMasterRecordId line 145-150). Meanwhile Bom.cs has a single scalar EcmMockMasterRecordId column that is never written by the service today. Open: which value should consumers trust -- the scalar or the joined IntListQueryResult?
- There is no native BOM compare/diff endpoint -- confirmed by absence of any 'BomComparison'/'CompareBom' in the codebase. Worth raising to the Radar team: is this an explicit non-feature, or just missing?
- Lock is one-way -- there is no unlock endpoint. If a build's BOM is locked in error, the only recovery is direct DB UPDATE. Confirm whether ops has a known procedure (out of scope for this repo).
- BomController.Bom (the read) has NO [ProductAction] gate -- it relies only on [Authorize]. So any authenticated user can read any product's BOM. Confirm this matches the security model (likely intentional: BOMs are not sensitive, just metadata).
- BomRepository.GetFlatOrbitDependenciesByBuildId uses an in-memory join with .DefaultIfEmpty patterns that produce LEFT JOINs; for deeply-connected builds with many upstream parents this may be slow. No caching is present (per repo-level CLAUDE.md). MCP composite tools should consider depth/page caps.

---

## BuildRecord lifecycle (BuildController + BuildService + BuildRepository + entire BuildRecords/* satellite-table family)

### Summary

A BuildRecord is the central row that ties together a Jenkins job run, the component it built, the BOM snapshot, the artifacts it produced, the milestone state machine it walks, and every downstream scan/sign/AV/test result. Two creation endpoints exist for two different callers: POST /Build/BuildRecord is the pipeline-common path (Jenkins jobs auto-creating a record at "Queued" milestone with auto-generated BuildNumber via row lock + max+1), and POST /Build/Create is the import/Orbit-side path that allows callers to specify an existing BuildNumber, full milestone history, and pre-existing artifact records (used to re-import or seed records). After creation the record is mutated in place by ~14 satellite endpoints (BuildStep, BuildResult, BuildLog, BuildMilestone, AvScanStatus, AntivirusDatVer, ArtifactoryUrl, Node, UpdateWhitelistStatus, RetainBuildPermanently, SetS3Copied, Note, RescheduleAvScan, CleanUp). The lifecycle is driven by a milestone state machine: each milestone has a numeric BuildMilestoneLevel (monotonic, non-decreasing unless CanRepeatMilestoneLevel matches) plus a PromotionState (clustered "altitude") — promotion fires a chain of configured validators (MilestoneProgressionValidator, AVScanStatusMilestoneValidator, CleanedUpRecordValidator, ValidateUserGroup) and post-validation actions (TriggerJob, TagGithub, Notify, TriggerAvScan, SetRetainPermanentlyFlag) selected from the MilestoneActionConfig table whose MinPromotionState <= new milestone's promotion state. The record's "final" status lives in TWO fields: BuildResult (free-string set by POST /BuildResult — typically SUCCESS/FAILED/IN_PROGRESS/ABORTED) and BuildMilestone (e.g. "BUILD PASSED", "BUILD FAILED", "BUILD ABORTED" added 2026-05-14). There's no single "complete" hook — the build is complete when the pipeline POSTs both a BuildResult and a terminal milestone.

### Entities

**BuildRecord** (`RadarBackend/Models/Entities/BuildRecord.cs:12-196`)
- _Purpose:_ The central row — one per Jenkins build, snapshot of Product/Component/BuildNumber/Branch + current milestone + result.
- _Fields:_ `BuildRecordId (PK int auto-inc)`, `ProductId (FK Products)`, `ComponentId (FK Components)`, `BuildNumber (int, unique per Component via IX_BuildRecords_BuildNumber_ComponentId)`, `PackageNumber (nullable; sub-build for packaging)`, `BuildMilestone (FK BuildMilestones — denormalized current state)`, `Branch`, `TimeStamp (string 50)`, `BuildUrl (Jenkins URL)`, `BuildResult (free string — SUCCESS/FAILED/IN_PROGRESS/ABORTED)`, `BuildComment`, `Type (Default/Build/Package/BuildAndPackage)`, `PackageType`, `BuildSystemNumber (Jenkins job's own build #)`, `BuildSystemJobName`, `Guid (orbitGUID, max 36)`, `S3copied (byte)`, `RetainPermanently (int? — set by RetainPermanently endpoint or by milestone action)`, `AvScanStatus / AvScanJobId / AvScanDatVersion / AvScanError / ScannedOn`, `WhitelistingStatus (FK WhitelistingStatus)`, `CleanUpComplete (int?)`, `BugTrackingProjectName/Version/Components`, `KickOffComment / UserInfo`, `OpenProjectDefects`, `CreatedBy/CreatedOn/UpdatedBy/UpdatedOn (audit)`
- _FKs:_ `ProductId -> Product`, `ComponentId -> Component`, `BuildMilestone -> BuildMilestone`, `WhitelistingStatus -> WhitelistingStatus`, `CreatedBy/UpdatedBy -> User`
- _Enums/statuses:_
  - Type values: Default, Build, Package, BuildAndPackage (validated in BuildController.BuildRecord lines 130-159, BuildController.Create lines 1058-1084)
  - BuildResult typical values: IN_PROGRESS (initial, set at BuildService.AddNewBuildRecord:147), SUCCESS, FAILED, ABORTED (free-string field — no DB enum)
  - S3copied: 0 = not copied, 1 = copied (SetS3Copied endpoint)
- _Lifecycle:_ Created by BuildController.BuildRecord (Queued) or BuildController.Create (with history). Mutated by ~14 satellite POSTs as pipeline progresses. Soft-flagged via CleanUpComplete (no hard delete). Cancelled in bulk via BuildService.CancelAllBuildsForProduct when a product is decommissioned.

**BuildMilestone** (`RadarBackend/Models/Entities/BuildMilestone.cs:9-40`)
- _Purpose:_ Lookup table of named milestone states. Drives the state machine.
- _Fields:_ `BuildMilestoneId (PK)`, `BuildMilestoneName (e.g. 'Queued', 'BUILD PASSED', 'BUILD FAILED', 'BUILD ABORTED')`, `BuildMilestoneLevel (numeric; controls forward-only progression)`, `PromotionState (separate numeric altitude — used for filter/search and to gate actions)`, `Searchable (bool)`, `Active (bool — only active milestones appear in dropdowns)`, `CanRepeatMilestoneLevel (allows going back to one specific level)`
- _Enums/statuses:_
  - Known seed values include 'Queued' (initial — from pipeline-common radar.groovy:33), 'BUILD PASSED', 'BUILD FAILED', 'BUILD ABORTED' (added by migration RadarBackend/Migrations/20260514104619_BuildMilestoneAborted.cs — Level=10, PromotionState=0, Active=1, Searchable=0)
  - Full milestone list NOT in code — table is data-seeded via migrations; the codebase only references names by string lookup at BuildRepository.GetBuildMilestoneId line 81-87
- _Lifecycle:_ Static lookup, mutated only by migrations (or DB admin). Promotion rule: newLevel >= currentLevel OR currentMilestone.CanRepeatMilestoneLevel == newLevel — see BuildService.CheckBuildMilestoneProgressionIsValid:224-236.

**BuildMilestonesRecord** (`RadarBackend/Models/Entities/BuildMilestonesRecord.cs:9-48`)
- _Purpose:_ Audit log of every milestone transition for a build (history table). Each row = one transition.
- _Fields:_ `BuildMilestonesRecordId (PK)`, `BuildRecordId (FK)`, `PreviousBuildMilestoneId`, `NewBuildMilestoneId`, `Username (50)`, `Comment (text)`, `Timestamp (string 50)`, `CreatedOn (datetime)`
- _FKs:_ `BuildRecordId -> BuildRecord`, `PreviousBuildMilestoneId / NewBuildMilestoneId -> BuildMilestone`
- _Lifecycle:_ Inserted by BuildRepository.CreateBuildMilestone:132-142 which ALSO updates BuildRecord.BuildMilestone in the same SaveChanges — so the denormalized current state and the history row are atomic.

**BuildMilestonesAction** (`RadarBackend/Models/Entities/BuildMilestonesAction.cs:9-37`)
- _Purpose:_ Per-transition log of post-promotion actions that ran (TriggerJob succeeded, Notify failed, etc.) — used to display milestone-action results in UI.
- _Fields:_ `Id (PK)`, `BuildMilestonesRecordId (FK)`, `BuildRecordId (nullable FK)`, `Name (action class name, 100)`, `Type ('Info', 'Warning', 'Error' — 10 chars)`, `Message (text)`, `Timestamp`
- _FKs:_ `BuildMilestonesRecordId -> BuildMilestonesRecord`, `BuildRecordId -> BuildRecord (nullable)`
- _Enums/statuses:_
  - Type: 'Info' (BaseAction.Info), 'Warning', 'Error' (BaseAction.Error) — see RadarBackend/Actions/impl/BaseAction.cs
- _Lifecycle:_ Inserted via BuildService.AddActionsToBuildMilestone:1131 after each milestone-change action runs. One BuildMilestonesRecord -> N BuildMilestonesActions.

**BuildStep** (`RadarBackend/Models/Entities/BuildStep.cs:9-30`)
- _Purpose:_ Stage-level result rows (per Jenkins stage). 'Step' name + 'StepResult' string.
- _Fields:_ `BuildStepId (PK)`, `BuildRecordId (FK)`, `StepName (500 ASCII)`, `StepResult (500 ASCII, free-string)`, `TimeStamp`
- _FKs:_ `BuildRecordId -> BuildRecord`
- _Enums/statuses:_
  - StepResult is a free-form string set by the pipeline. Examples from pipeline-common/vars/radar.groovy: 'Pass', 'SUCCESS' (line 205); deprecated updateJobStatusInRadar mapped 'stepResult' to StepResult. No DB-side enum constraint.
- _Lifecycle:_ Upsert: BuildService.UpdateBuildStep:61-72 looks up by (BuildRecordId, StepName) — if missing INSERT, else UPDATE the StepResult in place. There is NO separate BuildStepResult entity — the result is just a column on BuildStep. No timeline of step result changes is preserved (each update overwrites).

**BuildLog** (`RadarBackend/Models/Entities/BuildLog.cs:9-41`)
- _Purpose:_ Pipeline-emitted structured log lines (Service/Stage/Level/Type/Message). Separate from Jenkins console log.
- _Fields:_ `Id (PK)`, `BuildRecordId (FK)`, `Type (50)`, `Level (50 — INFO/WARN/ERROR-style)`, `Stage (50)`, `Service (200)`, `Message (text)`, `CreatedOn`
- _FKs:_ `BuildRecordId -> BuildRecord`
- _Lifecycle:_ Bulk insert from BuildLogModel.Messages via BuildRepository.CreateBuildLog:349-364. Many rows per build.

**BuildNode** (`RadarBackend/Models/Entities/BuildNode.cs:9-68`)
- _Purpose:_ Records the build agent/node assigned to a build. One build can have N nodes (Seq column distinguishes).
- _Fields:_ `Id (PK)`, `BuildRecordId (FK)`, `Name (255 — node name)`, `Seq (sequence per build)`, `AntiVirusDatVer`, `AvscanStatus`, `JobGuid`, `NodeLabel / GuestNodeLabel / GuestImage`, `audit fields`
- _FKs:_ `BuildRecordId -> BuildRecord`
- _Lifecycle:_ Created by POST /Build/Node returning the new NodeId. Required before any BuildSigning rows (which reference BuildNode by Id).

**BuildSigning** (`RadarBackend/Models/Entities/BuildSigning.cs:9-46`)
- _Purpose:_ Per-file signing audit log: which file was signed, by which cert, on which node.
- _Fields:_ `Id (PK)`, `BuildRecordId (FK)`, `FileName`, `CertificateIdentity (100)`, `Tool (50 — e.g. signtool, jarsigner)`, `Status (10)`, `Message`, `TimestampServer (100)`, `BuildNode (FK)`, `Timestamp`
- _FKs:_ `BuildRecordId -> BuildRecord`, `BuildNode -> BuildNode.Id`
- _Lifecycle:_ Created via POST /BuildSigning/Create. Always associated with both a build and a build node.

**BuildParameter** (`RadarBackend/Models/Entities/BuildParameter.cs:9-26`)
- _Purpose:_ Key/value params captured from the Jenkins job (params map passed via radar.groovy line 43).
- _Fields:_ `Id (PK)`, `BuildRecordId (FK)`, `Name (100)`, `Value (text)`, `UNIQUE(BuildRecordId, Name)`
- _FKs:_ `BuildRecordId -> BuildRecord`
- _Lifecycle:_ Inserted in batch at AddNewBuildRecord time when Parameters dict is non-empty (BuildService.AddNewBuildRecord:164-167 -> buildRepository.SaveBuildParameters). Read back via GET /Build/GetParameters.

**BuildArtifactArtifactory** (`RadarBackend/Models/Entities/BuildArtifactArtifactory.cs:9-42`)
- _Purpose:_ One-to-zero-or-one artifact pointer (per build) to Artifactory location.
- _Fields:_ `BuildRecordId (PK and FK — one row per build)`, `ArtifactoryUrl`, `ArtifactoryBuildUrl`, `ArtifactsRoot`, `ArtifactoryInstanceId (FK)`, `CreatedBy/CreatedOn`
- _FKs:_ `BuildRecordId -> BuildRecord`, `ArtifactoryInstanceId -> ArtifactoryInstance`, `CreatedBy -> User`
- _Lifecycle:_ Set either at Create-time (BuildController.Create:1213-1224) or later via POST /Build/ArtifactoryUrl which inserts (NOT updates) — note BuildRepository.SetArtifactoryUrl:20-36 calls Add, will collide on duplicate.

**BuildArtifactFileshare** (`RadarBackend/Models/Entities/BuildArtifactFileshare.cs:9-33`)
- _Purpose:_ Alternative to Artifactory — pointer to fileshare-stored artifacts.
- _Fields:_ `BuildRecordId (PK/FK)`, `Server (250)`, `RelativePath`, `CreatedBy/CreatedOn`
- _FKs:_ `BuildRecordId -> BuildRecord`
- _Lifecycle:_ Mutually exclusive with BuildArtifactArtifactory — BuildController.Create:1170 nulls out fileshare when artifactory is provided.

**Bom** (`Referenced from BuildRecord.Boms collection at BuildRecord.cs:110-111; full definition in Models/Entities/Bom.cs (not shown)`)
- _Purpose:_ Build's BOM record — links the build to its build-system metadata (which build system, version, BOMLocked flag).
- _Fields:_ `BuildRecordId (FK; relation Boms is collection but typical 1-per-build)`, `BuildSystem (e.g. 'orbit', 'cda')`, `BuildSystemVersion`, `OriginalIdentifier`, `BomLocked`, `BomType (e.g. 'BuildSystem Environment')`
- _FKs:_ `BuildRecordId -> BuildRecord`
- _Lifecycle:_ Created at Create-time alongside BuildRecord in BuildController.Create:1205-1212 -> SaveBuildData. The BomController handles separate downstream BOM ops (CodeExport etc — see CLAUDE.md).

**WhitelistingStatus** (`RadarBackend/Models/Entities/WhitelistingStatus.cs:9-24`)
- _Purpose:_ Lookup table for whitelist progression — each row defines a status name and its max forward-progression cap.
- _Fields:_ `Id (PK)`, `Name (50)`, `PromotionState (own state level)`, `NextMaxPromotionState (cap on next allowed status's PromotionState)`
- _Enums/statuses:_
  - Status values are data-seeded; codebase only references them by name string in UpdateWhitelistStatus payload (BuildController.cs:734)
- _Lifecycle:_ Static lookup. Transition validated by BuildController.UpdateWhitelistStatus:734-753 — current.NextMaxPromotionState must be >= requested.PromotionState.

**MilestoneActionConfig** (`RadarBackend/Models/Entities/MilestoneActionConfig.cs:9-44`)
- _Purpose:_ Config table mapping action class names to the minimum PromotionState at which they fire — drives BuildController.BuildMilestone POST line 363.
- _Fields:_ `Id (PK)`, `Name (30, unique)`, `Description`, `ClassInfo (100 — short class name resolved by ActionFactory)`, `MinPromotionState`, `audit fields`
- _Lifecycle:_ Configured per environment in DB. At promotion, BuildService.GetMilestoneActionConfigs(promotionState) returns all rows where MinPromotionState <= promotionState; each is instantiated by ActionFactory.CreateAction (RadarBackend/Actions/impl/ActionFactory.cs:9-22) which resolves Type.GetType('RadarBackend.Actions.impl.' + name) from DI.

**JobTriggerConfig** (`RadarBackend/Models/Entities/JobTriggerConfig.cs:9-47`)
- _Purpose:_ Per-component config — when component X reaches milestone Y, trigger downstream job Z on branch B with parameters. Drives the TriggerJob milestone-action.
- _Fields:_ `Id (PK)`, `Name (100)`, `BuildMilestoneId (FK)`, `ComponentId (nullable FK)`, `ComponentConfigId (FK)`, `BuildSystemJobId (FK to BuildSystemJob)`, `Branch (512)`
- _FKs:_ `BuildMilestoneId -> BuildMilestone`, `ComponentId -> Component`, `ComponentConfigId -> ComponentConfig`, `BuildSystemJobId -> BuildSystemJob`
- _Lifecycle:_ Read by Actions/impl/TriggerJob.cs:29 (jobTriggerConfigService.getJobTriggerConfigsByComponentId) — filtered to only the configs whose BuildMilestoneId equals the just-reached milestone (TriggerJob.cs:48). Parameter values are resolved via reflection over BuildRecord/Component/ComponentConfig/Product objects (TriggerJob.cs:84-119).

**V_BuildRecordWithComponentAndMilestoneInfo (SQL view, mapped as VBuildRecordWithComponentAndMilestoneInfo entity)** (`RadarBackend/Models/Entities/VBuildRecordWithComponentAndMilestoneInfo.cs:9-83`)
- _Purpose:_ Flat read-model joining BuildRecord + Component + ComponentConfig + Product + BuildMilestone + ArtifactoryUrl + WhitelistingStatus/PromotionState. Used for all listing queries (GET /BuildRecords).
- _Fields:_ `[Keyless]`, `BuildRecordId, ProductId, ComponentId, ComponentName, ComponentVersion, BuildNumber, Type, PackageNumber, PackageType, BuildSystemNumber, BuildMilestoneName, BuildMilestoneId, PromotionState, Branch, TimeStamp, BuildUrl, ArtifactoryUrl, BuildResult, BuildComment, OpenProjectDefects, KickOffComment, UserInfo, RetainPermanently, WhitelistingStatus, S3copied, WhitelistingPromotionState, S3PromotionState`
- _Lifecycle:_ Read-only view. Heavily used in BuildRepository.GetBuildRecords:382-498 via raw SQL because EF Core 9 can't sort after group-by (see the famous comment in the file at lines 397-410 referencing PDSBUIL-3457).

### Endpoints

| Method | Path | Purpose | Auth | Callers | Prerequisites |
|---|---|---|---|---|---|
| POST | `/api/Build/BuildRecord` | PRIMARY CREATE for Jenkins jobs. Auto-generates BuildNumber (and PackageNumber if type Package/BuildAndPackage) under a syncLock. Sets BuildResult='IN_PROGRESS', BuildMilestone='Queued' implicitly (caller supplies milestone name). | [Authorize] + [ProductAction(ProductNameInModel,'Product')] | pipeline-common/vars/radar.groovy (private call() at line 11-95) — every Orbit Jenkins build invokes this via @Library on pipeline start | Product must exist; ComponentConfig (product+component name) must exist; Component (config+version) auto-created if missing (BuildService.AddNewBuildRecord:104-114); BuildMilestone with the given name must exist; If Type=Package: PackageToBuildNumber must reference an existing build OR PackageToLatestBuildMilestone must resolve via GetBuildNumberByLatestBuildMilestone |
| POST | `/api/Build/Create` | ALTERNATE CREATE — used for imports/migrations. Caller supplies the BuildNumber (no auto-gen), full milestone history, BOM + artifact records. Saves all in one SaveBuildData call. | [Authorize] + [ProductAction(ProductNameInModel,'ProductName')] | Cross-system imports (e.g. when a build system other than Orbit Jenkins reports back). Optionally taxonomy-mapped via TaxonomyConfiguration.Mappers (BuildController.Create:1001-1020). | Product + Component must exist (else 404); If Type=Package, existing build with BuildNumber must exist; If Type in (Default/Build/BuildAndPackage), build number must NOT already exist (409 BadRequest); If ArtifactoryInstance referenced — must exist by URL |
| GET | `/api/Build/BuildRecord` | Fetch one build by buildRecordId OR by (componentName, componentVersion, buildNumber, packageNumber?, type). | [Authorize] | radar-client UI build-detail page; pipeline-common radar.getBuildRecord (vars/radar.groovy:246-256) | - |
| POST | `/api/Build/BuildResult` | Update the BuildResult string (SUCCESS/FAILED/etc). Free-string — no validation against an enum. | [Authorize] + [ProductAction(BuildRecordIdInModel,'BuildRecordID')] | pipeline-common radar.updateBuildResultInRadar (vars/radar.groovy:110-122) — typically at pipeline end | Build record must exist (AssertBuildRecordExists) |
| POST | `/api/Build/BuildMilestone` | MILESTONE TRANSITION. Runs configured validators -> creates BuildMilestonesRecord (history row) + updates BuildRecord.BuildMilestone (denormalized) -> mirrors to ECM mocked records -> fires configured actions (TriggerJob, Notify, TagGithub, SetRetainPermanentlyFlag, TriggerAvScan) -> records each action result as BuildMilestonesAction row. | [Authorize] + [ProductAction(BuildRecordIdInModel,'BuildRecordID')] | pipeline-common radar.updateBuildMileStoneInRadar (vars/radar.groovy:139-152); also UI promotions | BuildRecord exists; Target milestone exists; Validators pass (RadarConfiguration.MileStoneChangeValidation defines validators per-(milestone,buildSystem) — see BuildController.BuildMilestone:279-302) |
| GET | `/api/Build/BuildMilestone` | List active build milestones (optionally filtered by min promotion state). | [Authorize] | UI dropdowns | - |
| GET | `/api/Build/BuildMilestoneHistory` | Full milestone-transition history for one build (joins BuildMilestonesRecord + actions). | [Authorize] | UI timeline panel | - |
| GET | `/api/Build/BuildMilestoneProgressions` | List of next-allowed milestones from the build's current state (factors in CanRepeatMilestoneLevel). | [Authorize] | UI 'promote' dropdown | - |
| POST | `/api/Build/BuildStep` | Upsert a build-step result. Looks up by (BuildRecordID, StepName) — INSERTs if missing, UPDATEs StepResult if present. | [Authorize] + [ProductAction(BuildRecordIdInModel,'BuildRecordID')] | pipeline-common radar.markBuildStep (vars/radar.groovy:222-234) — once per pipeline stage | Build record exists |
| POST | `/api/Build/BuildLog` | Bulk append structured log entries (Type, Level, Stage, Service, Message) to a build. | [Authorize] + [ProductAction(BuildRecordIdInModel,'BuildRecordId')] | Pipeline steps that want structured logging into Radar (separate from Jenkins console log) | Build record exists |
| GET | `/api/Build/Logs` | Read all BuildLog rows for one build. | [Authorize] | UI log panel | - |
| POST | `/api/Build/ArtifactoryUrl` | Insert a BuildArtifactArtifactory row pointing the build to artifactory storage. Uses lookup-by-name on ArtifactoryInstance. | [Authorize] + [ProductAction(BuildRecordIdInModel,'BuildRecordID')] | pipeline-common radar.setArtifactoryUrlInRadar (vars/radar.groovy:171-185) — after artifacts uploaded | Build exists; Artifactory instance with given name exists |
| POST | `/api/Build/Node` | Register a build-agent assignment. Returns NodeId used by BuildSigning rows. | [Authorize] + [ProductAction(BuildRecordIdInModel,'BuildRecordID')] | Pipeline node-allocation step | Build exists |
| POST | `/api/BuildSigning/Create` | Append a signing-event row (one file signed on one node). | [AuthorizationFilter] + [ProductAction(BuildRecordIdInModel,'BuildRecordID')] | Pipeline signing step | Build exists; BuildNode row with given Id exists |
| POST | `/api/Build/AvScanStatus` | Transition AvScanStatus on the build with validation that next status' promotion-state > current's. | [Authorize] + [ProductAction(BuildRecordIdInModel,'BuildRecordId')] | AvScanService callbacks; manual UI | Build exists; Status string must match an Enumerate row in AvScan domain (RadarConfiguration.AVScanStatusDomain) |
| POST | `/api/Build/AntivirusDatVer` | Store the AV signature/DAT version used to scan this build. | [Authorize] + [ProductAction(BuildRecordIdInModel,'BuildRecordId')] | AvScanService | Build exists |
| POST | `/api/Build/RescheduleAvScan` | Re-trigger AV scan via AvScanService.TriggerScan (which submits an AWS Batch job). | [Authorize] + [ProductAction(BuildRecordIdInModel,'BuildRecordId')] | UI retry button | Build exists |
| POST | `/api/Build/UpdateWhitelistStatus` | Transition WhitelistingStatus with progression validation. | [Authorize] + [ProductAction(BuildRecordIdInModel,'BuildRecordID')] | UI / security-review workflows | Build exists; Status name maps to a WhitelistingStatus row; current.NextMaxPromotionState >= requested.PromotionState |
| POST | `/api/Build/RetainBuildPermanently` | Mark build (and all its orbit-dependency builds, recursively) as RetainPermanently=1 via SetRetainPermanentlyFlag action chain. Returns list of FlatBuildMilestoneAction with Info/Warning/Error types. | [Authorize] + [ProductAction(BuildRecordIdInModel,'BuildRecordId')] | UI 'retain forever' / by TriggerJob action chain at promotion to RTW | Build exists |
| POST | `/api/Build/SetS3Copied` | Mark BuildRecord.S3copied = 1 (cleanup hook used by external S3-copy job). | [Authorize] | External S3 archive job | Build exists |
| POST | `/api/Build/Note` | Set/update BuildComment. | [Authorize] + [ProductAction(BuildRecordIdInModel,'BuildRecordId')] | UI comment field | Build exists |
| POST | `/api/Build/CleanUp` | Mark a batch of builds as CleanUpComplete=1 (soft-deleted from cleanup standpoint; row stays). | [Authorize] | Scheduled cleanup job | - |
| GET | `/api/Build/BuildRecords` | Search/filter builds. Hits V_BuildRecordWithComponentAndMilestoneInfo view via raw SQL (EF Core 9 group-by bug workaround). | [Authorize] | UI list page, automation | - |
| GET | `/api/Build/GetLatestPromotedBuilds` | Builds promoted within last N minutes at >= given promotionState. Used by downstream consumers (e.g. CDA) to discover new artifacts. | [Authorize] | CDA poller, validation pollers | - |
| GET | `/api/Build/GetLatestBuildMilestones` | Recent milestone transitions across all builds within N minutes. | [Authorize] | Notifications, dashboards | - |
| GET | `/api/Build/GetBuildMilestones` | List milestones associated with a component (or all if version is null/'null'). | [Authorize] | UI per-component view | - |
| GET | `/api/Build/BuildSearch` | Quick search by (product,component,version,milestone). Returns minimal BuildSearchResponseDto {BuildRecordId,BuildNumber,ArtifactoryUrl}. | [Authorize] | Tools needing the latest artifact URL | - |
| GET | `/api/Build/BuildSearchByType` | Full search with build/package/milestone/branch filters. Returns full BuildRecordDto. | [Authorize] | pipeline-common radar.buildSearch (vars/radar.groovy:280-300) — downstream pipelines locating an upstream artifact | - |
| GET | `/api/Build/HighLevelBuildReport` | Composite KPI report — build + previous/next + milestone name + Coverity/VerDir/QwietAi/test/coverage/protex counts + dependency counts. | [Authorize] | UI overview | - |
| GET | `/api/Build/GetBuildsForComponent` | Paginated/sorted/filtered list scoped by ComponentConfig (all versions). | [AllowEveryone] | UI table | - |
| GET | `/api/Build/GetBuildsForComponentVersion` | Paginated list scoped by a single Component (specific version). | [AllowEveryone] | UI table | - |
| GET | `/api/Build/GetBuildsByComponentForAllVersion` | List of version+build-number strings (formatted '<version>.<buildNumber>[.<packageNumber>]') across all versions. | [Authorize] | UI dropdowns | - |
| GET | `/api/Build/GetBuildsWithIDsByComponentForAllVersions` | Same as above but returns {BuildRecordID, Version} pairs. | [Authorize] | UI dropdown that needs ID for follow-up calls | - |
| GET | `/api/Build/GetParameters` | Return BuildParameter rows for a build (Jenkins params captured at create time). | [Authorize] | UI | - |
| GET | `/api/Build/GetBuildByGuid` | Lookup by GUID (orbitGUID — the trace ID propagated through pipelines). Critical for chaining triggers across systems. | [Authorize] | Cross-system trace / 'find the build I just triggered' | - |
| GET | `/api/Build/GetBugTrackingBuildInfo` | Return only the bug-tracking fields (project name/version/components) for a build. | [Authorize] | JIRA integration helpers | - |
| GET | `/api/Build/ConsoleLog` | Proxy through to Jenkins to fetch the cleaned/progressive console text for the build. Validates server status='ready' and that the build pre-dates server re-provisioning. | [Authorize] | radar-client UI live-log panel | Build exists; Provisioning record's server-creation time is before build CreatedOn; Product server status = 'ready' |

#### Request / response shapes

`POST /api/Build/BuildRecord`
- _Request:_ BuildRecordModel { Product, Component, ComponentVersion, BuildMilestone (e.g. 'Queued'), URL (Jenkins BUILD_URL), BuildSystemNumber (Jenkins BUILD_NUMBER), Branch?, BuildSystemJobName?, GUID?, Type? (Default/Build/Package/BuildAndPackage — default 'Default'), PackageToBuildNumber?, PackageToLatestBuildMilestone?, PackageType?, BugTracking* fields, KickOffComment, UserInfo, Parameters: Dictionary<string,object> }
- _Response:_ BuildNumberDto<string> { BuildNumber, BuildRecordID, PackageNumber }

`POST /api/Build/Create`
- _Request:_ CreateBuildRecordModel { ProductName, ComponentName, ComponentVersion, BuildNumber (REQUIRED, not generated), PackageNumber?, Branch?, BuildMilestone, BuildMilestoneHistory: IEnumerable<BuildMilestoneModel>, BuildUrl, BuildResult, Type?, BuildSystemJobName?, BuildSystemName, BuildSystemVersion, BOMLocked, OriginalIdentifier, BuildArtifactArtifactory? OR BuildArtifactFileshare? }
- _Response:_ BuildNumberDto<int> { BuildNumber, BuildRecordID, PackageNumber }

`GET /api/Build/BuildRecord`
- _Request:_ Query: buildRecordId? OR componentName + componentVersion + buildNumber [+ packageNumber + type]
- _Response:_ BuildRecordDto — flat composite of BuildRecord + Bom + Component + Config + Milestone + Artifactory + WhitelistingStatus + BuildSteps + RadarBuildURL

`POST /api/Build/BuildResult`
- _Request:_ BuildResultModel { BuildRecordID, BuildResult }
- _Response:_ 204 No Content

`POST /api/Build/BuildMilestone`
- _Request:_ BuildMilestoneData { BuildRecordID, BuildMilestone (name), Comment, TagGithub bool, CustomTag? }
- _Response:_ IEnumerable<BuildMilestoneRecordDto> — the full history after this transition (each with its Actions array)

`GET /api/Build/BuildMilestone`
- _Request:_ Query: minPromotionState?
- _Response:_ IEnumerable<BuildMilestoneDto>

`GET /api/Build/BuildMilestoneHistory`
- _Request:_ Query: buildRecordId
- _Response:_ IEnumerable<BuildMilestoneRecordDto> with .Actions populated

`GET /api/Build/BuildMilestoneProgressions`
- _Request:_ Query: buildRecordId
- _Response:_ IEnumerable<BuildMilestoneDto> with .Actions list of configured MilestoneActionConfig per milestone

`POST /api/Build/BuildStep`
- _Request:_ BuildStepModel { BuildRecordID, StepName, StepResult }
- _Response:_ 204

`POST /api/Build/BuildLog`
- _Request:_ BuildLogModel { BuildRecordId, Messages: [{Type, Level, Stage, Service, Message}] }
- _Response:_ 204

`GET /api/Build/Logs`
- _Request:_ Query: buildRecordId
- _Response:_ IEnumerable<BuildLogDto>

`POST /api/Build/ArtifactoryUrl`
- _Request:_ ArtifactoryUrlModel { BuildRecordID, ArtifactoryUrl, ArtifactoryBuildURL, ArtifactsRoot, ArtifactoryInstanceName }
- _Response:_ 204

`POST /api/Build/Node`
- _Request:_ NodeModel { BuildRecordID, NodeName, JobGuid?, NodeLabel?, NodeId?, GuestNodeLabel?, GuestImage? }
- _Response:_ NodeIdDto { NodeId }

`POST /api/BuildSigning/Create`
- _Request:_ BuildSigningModel { BuildRecordID, FileName, CertificateIdentity, Tool, Status, Message?, TimestampServer?, BuildNode (NodeId) }
- _Response:_ 204

`POST /api/Build/AvScanStatus`
- _Request:_ AvScanStatusModel { BuildRecordId, Status, Error? }
- _Response:_ 204

`POST /api/Build/AntivirusDatVer`
- _Request:_ AvScanDatVersionModel { BuildRecordId, Version }
- _Response:_ 204

`POST /api/Build/RescheduleAvScan`
- _Request:_ ActionByBuildRecordId { BuildRecordId }
- _Response:_ 204

`POST /api/Build/UpdateWhitelistStatus`
- _Request:_ WhitelistingStatusModel { BuildRecordID, WhitelistingStatus (name) }
- _Response:_ 204

`POST /api/Build/RetainBuildPermanently`
- _Request:_ ActionByBuildRecordId { BuildRecordId }
- _Response:_ IEnumerable<BuildMilestoneActionDto>; throws RetainedWithErrorsException on Error rows

`POST /api/Build/SetS3Copied`
- _Request:_ Query: buildRecordId
- _Response:_ 204

`POST /api/Build/Note`
- _Request:_ BuildNoteModel { BuildRecordId, Note }
- _Response:_ 204

`POST /api/Build/CleanUp`
- _Request:_ int[] buildRecordIds (body)
- _Response:_ 204

`GET /api/Build/BuildRecords`
- _Request:_ Query: componentName (req) + componentVersion? + type? (default Build) + branch? + buildNumber? + packageNumber? + onlyMaxPackage (default true) + milestoneId? + milestoneHistory? + promotionState? + exactPromotionState? + limit? (default 100)
- _Response:_ IEnumerable<BuildRecordWithComponentAndMilestoneDto>

`GET /api/Build/GetLatestPromotedBuilds`
- _Request:_ Query: minutes (req), promotionState (default 0), type (default Build)
- _Response:_ IEnumerable<BuildRecordWithComponentAndMilestoneDto>

`GET /api/Build/GetLatestBuildMilestones`
- _Request:_ Query: minutes (req), type (default Build)
- _Response:_ IEnumerable<BuildRecordWithComponentAndMilestoneDto>

`GET /api/Build/GetBuildMilestones`
- _Request:_ Query: componentName, componentVersion
- _Response:_ IEnumerable<BuildMilestoneDto>

`GET /api/Build/BuildSearch`
- _Request:_ Query: productName, componentName, componentVersion, milestone, useExactMilestone (default false)
- _Response:_ BuildSearchResponseDto

`GET /api/Build/BuildSearchByType`
- _Request:_ Query: productName, componentName, componentVersion, milestone (default 'BUILD PASSED'), buildNumber?, type (default Build), packageType?, packageNumber?, useExactMilestone (default true)
- _Response:_ BuildRecordDto

`GET /api/Build/HighLevelBuildReport`
- _Request:_ Query: productName, componentName, componentVersion, buildNumber, branch
- _Response:_ HighLevelBuildReportDto

`GET /api/Build/GetBuildsForComponent`
- _Request:_ POST body GetBuildsByComponentModel { Product, Component, paging+sort fields }
- _Response:_ BuildsForComponentDto { Builds, Count, Columns }

`GET /api/Build/GetBuildsForComponentVersion`
- _Request:_ POST body GetBuildsByVersionModel { Product, Component, Version, paging+sort }
- _Response:_ BuildsForComponentDto

`GET /api/Build/GetBuildsByComponentForAllVersion`
- _Request:_ Query: componentName, type (default Build), promotionState (default 0)
- _Response:_ IEnumerable<string>

`GET /api/Build/GetBuildsWithIDsByComponentForAllVersions`
- _Request:_ Query: componentName, type, promotionState
- _Response:_ IEnumerable<BuildIdAndVersionDto>

`GET /api/Build/GetParameters`
- _Request:_ Query: buildRecordId
- _Response:_ IEnumerable<BuildParameterDto>

`GET /api/Build/GetBuildByGuid`
- _Request:_ Query: guid
- _Response:_ BuildRecordDto

`GET /api/Build/GetBugTrackingBuildInfo`
- _Request:_ Query: buildRecordId
- _Response:_ BugTrackingInfoDto

`GET /api/Build/ConsoleLog`
- _Request:_ Query: buildRecordId, start (long byte offset, default 0)
- _Response:_ HttpResponseMessage from Jenkins — text/plain on 200, application/json on errors

### Flows (multi-step operations)

**Jenkins build lifecycle (create -> step updates -> milestone promotions -> finalization)**
- _Trigger:_ Jenkins pipeline start (radar.groovy private call() at vars/radar.groovy:11)
- _Steps:_
  1. 1. POST /Build/BuildRecord with BuildMilestone='Queued', BuildSystemNumber=Jenkins BUILD_NUMBER, GUID=orbitGUID, Type from env.ORBIT_JOB_TYPE — server auto-generates BuildNumber (and PackageNumber if type allows) under syncLock; BuildResult is forced to 'IN_PROGRESS'
  2. 2. Response: { BuildRecordID, BuildNumber, PackageNumber } — saved by pipeline via orbit.buildRecordId(response.BuildRecordID) at radar.groovy:57
  3. 3. bom.initBOM() creates the CMDB BOM record (radar.groovy:94)
  4. 4. As stages execute: repeated POST /Build/BuildStep with (StepName, StepResult) — upsert pattern
  5. 5. POST /Build/ArtifactoryUrl after artifacts upload (vars/radar.groovy:171-185)
  6. 6. Optional POST /Build/Node + POST /BuildSigning/Create for signed artifacts
  7. 7. AvScan flow: AvScanService submits AWS Batch job -> SetAvScanJobId; on callback POST /Build/AvScanStatus + POST /Build/AntivirusDatVer
  8. 8. POST /Build/BuildResult to set 'SUCCESS' or 'FAILED' (vars/radar.groovy:110-122)
  9. 9. POST /Build/BuildMilestone to transition to a terminal milestone ('BUILD PASSED', 'BUILD FAILED', 'BUILD ABORTED') — this runs validators + actions and writes a BuildMilestonesRecord + N BuildMilestonesAction rows
  10. 10. (Optional) Later milestone promotions: POST /Build/BuildMilestone repeatedly as the build is promoted to higher PromotionStates (e.g. RTQA, RTW). Each promotion fires its action chain (TriggerJob to launch downstream component builds, TagGithub, Notify, SetRetainPermanentlyFlag at RTW, TriggerAvScan)
- _Outputs:_ BuildRecord row + Boms + BuildMilestonesRecord chain + BuildMilestonesAction logs + BuildSteps + BuildLogs + BuildArtifactArtifactory + BuildNode(s) + BuildSigning(s) + BuildParameter rows. Downstream: child JobTriggerConfig jobs kicked off on milestone transitions create their own BuildRecord rows.
- _Failure modes:_
  - Validators fail (e.g. AVScanStatusMilestoneValidator denies promotion if AvScanStatus != 'successful' AND BuildArtifactArtifactory exists — Validators/impl/AVScanStatusMilestoneValidator.cs:15)
  - MilestoneProgressionValidator denies going backwards (newLevel < currentLevel and not in CanRepeatMilestoneLevel)
  - ECM mock update fails — only logged, doesn't fail promotion (BuildController.BuildMilestone:330-334)
  - TriggerJob action: server not in 'ready' state -> Error row in BuildMilestonesAction (TriggerJob.cs:60-66)
  - TriggerJob action: jobTriggerConfig.BuildMilestoneId mismatch -> action silently no-ops (TriggerJob.cs:48)

**Build number generation (race-safe)**
- _Trigger:_ POST /Build/BuildRecord with Type in (Default/Build/BuildAndPackage)
- _Steps:_
  1. 1. Controller enters `lock (syncLock)` block (BuildController.cs:204)
  2. 2. BuildService.AddNewBuildRecord called
  3. 3. If component.NextBuildNumber is set (caller-pinned): use it once, clear it (BuildService.cs:116-125)
  4. 4. Else BuildRepository.GetNextBuildNumber: MAX(BuildNumber) WHERE ComponentId=X + 1 (BuildRepository.cs:307-312)
  5. 5. SaveBuildRecord -> INSERT
  6. 6. Controller exits lock
- _Outputs:_ Unique BuildNumber per Component (enforced both by the lock AND by IX_BuildRecords_BuildNumber_ComponentId index)
- _Failure modes:_
  - Static syncLock is process-local — does NOT protect against concurrent Radar instances. The unique index on (BuildNumber, ComponentId, PackageNumber) is the only true safeguard across instances.

**Package-number generation**
- _Trigger:_ Type=Package or BuildAndPackage
- _Steps:_
  1. 1. GetLatestPackageByComponentAndBuildNumber to find max PackageNumber for that (componentId, buildNumber)
  2. 2. Return latestPackage.PackageNumber + 1, or 1 if none (BuildService.GeneratePackageNumber:826-845)
- _Outputs:_ PackageNumber unique within (component, buildNumber)

**Milestone promotion (full action+validator chain)**
- _Trigger:_ POST /Build/BuildMilestone
- _Steps:_
  1. 1. Lookup BuildRecord (BuildController.BuildMilestone:260)
  2. 2. Lookup new milestone by name -> get NewBuildMilestoneId
  3. 3. Get nextPromotionState = promotion state of new milestone
  4. 4. Parse RadarConfiguration.MileStoneChangeValidation (format `promotionState,validatorClass,buildSystems~separated`)
  5. 5. For each validation config where nextPromotionState >= validationMilestone AND build's BOM.BuildSystem matches: instantiate validator via ValidatorFactory.CreateValidator (reflection over RadarBackend.Validators.impl.*), call Validate(model) — non-empty response -> 400 (BuildController.BuildMilestone:281-302)
  6. 6. INSERT BuildMilestonesRecord (history) and UPDATE BuildRecord.BuildMilestone, UpdatedBy/UpdatedOn — atomic SaveChanges (BuildRepository.CreateBuildMilestone:132-142)
  7. 7. Lookup any ECM mocked master record IDs (bomRepository.GetEcmMockMasterRecordIds) and call IEcmApiHelper.UpdateEcmBuildMilestone for each
  8. 8. Build ActionModel (BuildController.BuildMilestone:343-361) populated with current Component/Product/Config/Build values
  9. 9. GetMilestoneActionConfigs(promotionState) — all rows where MinPromotionState <= new promotion state (BuildRepository.GetMilestoneActionConfigs:1152-1155)
  10. 10. For each action config: ActionFactory.CreateAction(ClassInfo) -> action.Execute(actionModel) -> AddActionsToBuildMilestone with the returned BuildMilestonesAction rows (BuildController.BuildMilestone:365-373)
  11. 11. Return full BuildMilestoneHistory
- _Outputs:_ 1 new BuildMilestonesRecord + N BuildMilestonesAction rows + side effects (Jenkins job triggered, GitHub tag created, email sent, RetainPermanently flagged, AV scan re-queued, ECM mock updated)
- _Failure modes:_
  - Validator returns non-empty -> BadRequestException, no transition
  - Action exception -> Error-type BuildMilestonesAction row but transition itself already committed
  - ECM mock update failure -> logged only (does not fail)

**Downstream job trigger via JobTriggerConfig**
- _Trigger:_ Milestone promotion fires TriggerJob action (configured in MilestoneActionConfig with ClassInfo='TriggerJob')
- _Steps:_
  1. 1. TriggerJob.Execute pulls all JobTriggerConfig rows for the component (TriggerJob.cs:29)
  2. 2. Filter to configs where BuildMilestoneId equals just-reached milestone (TriggerJob.cs:48)
  3. 3. Check product server status == 'ready' (TriggerJob.cs:54-66)
  4. 4. Build parameters dict by iterating JobTriggerParameter rows; resolve values per Type (Literal / BuildReflection / ComponentReflection / ComponentConfigReflection / ProductReflection) — reflection over the relevant entity's column (TriggerJob.cs:77-134)
  5. 5. jenkinsService.TriggerBuild with (productShortName, OrbitServiceAccountName, jobDetails, parameters) (TriggerJob.cs:138-144)
  6. 6. Return Info/Error BuildMilestonesAction row
- _Outputs:_ Downstream Jenkins job started (which will itself POST /Build/BuildRecord, creating a new chained BuildRecord). Use orbitGUID for trace correlation.
- _Failure modes:_
  - Job missing -> NotFoundException up the stack
  - Server not ready -> Error row, no trigger
  - Unknown parameter Type -> sends failure email + Error row
  - Empty resolved parameter -> sends failure email + Error row

**Cleanup**
- _Trigger:_ POST /Build/CleanUp with list of buildRecordIds (called by external scheduled job)
- _Steps:_
  1. Bulk update: set CleanUpComplete=1, UpdatedOn=now, UpdatedBy=caller for each build (BuildRepository.CleanUp around line 1017-1030)
  2. Does NOT delete rows
  3. Once flagged, CleanedUpRecordValidator will block further milestone promotions on these records
- _Outputs:_ BuildRecord.CleanUpComplete = 1; build effectively frozen

### Key files in radar-backend

- `RadarBackend/Controllers/BuildController.cs` - All 30+ build endpoints (POST/GET) — the wire surface for the BuildRecord lifecycle (`112-219 BuildRecord (create), 252-375 BuildMilestone (transition w/ validators+actions), 409-418 BuildResult, 225-234 BuildStep, 481-490 BuildLog, 759-793 AvScanStatus, 994-1246 Create (alternate import path)`)
- `RadarBackend/Controllers/BuildSigningController.cs` - POST /BuildSigning/Create — signing audit (`33-55 Create`)
- `RadarBackend/Services/impl/BuildService.cs` - All BuildController orchestration logic — creation, milestone, search, action/validator interaction (`37-44 AssertBuildRecordExists, 79-169 AddNewBuildRecord (the create flow w/ auto build number), 224-236 CheckBuildMilestoneProgressionIsValid (the only milestone-level enforcement), 1002-1022 SetRetainPermanentlyFlag (recursive over orbit dependencies), 1166-1175 SaveBuildData (alt create path)`)
- `RadarBackend/Repositories/impl/BuildRepository.cs` - EF Core data access — all SQL & raw SQL for builds (`55-79 CreateBuildStep/UpdateBuildStep (upsert), 132-142 CreateBuildMilestone (history row + update current state atomically), 249-265 FlatBuildRecords (graph load with split queries), 307-312 GetNextBuildNumber (MAX+1), 382-498 GetBuildRecords (raw SQL w/ infamous EF Core 9 group-by comment), 1069-1108 SaveBuildData (multi-table insert for /Build/Create), 1129-1133 IsAvScanSuccessful, 1152-1155 GetMilestoneActionConfigs`)
- `RadarBackend/Models/Entities/BuildRecord.cs` - Central entity — defines all columns + every navigation property (~25 related entities) (`9-11 indexes, 14-108 columns, 110-195 navigation collections (Boms, BuildArtifact*, BuildLogs, BuildMilestonesActions, BuildMilestonesRecords, BuildNodes, BuildParameters, BuildSignings, BuildSteps, CodeCoverageResults, CoverityResults, InterOpTestRecords, JiraDefects, OrbitDependencies (two FKs), ProtexResults, QwietAiScans, ScannedArtifacts, TestRecords, VerDirResults, WhitelistingStatus)`)
- `RadarBackend/Models/Entities/BuildMilestone.cs` - Milestone lookup table (BuildMilestoneLevel for ordering + PromotionState as separate altitude) (`9-39`)
- `RadarBackend/Models/Entities/BuildMilestonesRecord.cs` - History of milestone transitions (`12-48`)
- `RadarBackend/Models/Entities/BuildMilestonesAction.cs` - Per-action result log (one row per fired action per transition) (`10-37`)
- `RadarBackend/Models/Entities/BuildStep.cs` - Step entity — minimal, just (name, result, timestamp) (`9-30`)
- `RadarBackend/Models/Entities/MilestoneActionConfig.cs` - Lookup table mapping action class names to MinPromotionState. Drives the action chain. (`9-44`)
- `RadarBackend/Models/Entities/JobTriggerConfig.cs` - Per-(component, milestone, job) downstream-trigger config used by TriggerJob action (`9-47`)
- `RadarBackend/Models/Entities/VBuildRecordWithComponentAndMilestoneInfo.cs` - Flat SQL view — primary read model for list queries (`9-83`)
- `RadarBackend/Actions/impl/ActionFactory.cs` - Reflection-based factory: name -> RadarBackend.Actions.impl.<Name> -> service-resolved IAction (`9-22`)
- `RadarBackend/Actions/impl/TriggerJob.cs` - Concrete action — kicks off downstream Jenkins jobs from JobTriggerConfig rows on milestone promotion (`23-44 entry, 46-167 TriggerSingleJob with parameter reflection`)
- `RadarBackend/Actions/impl/SetRetainPermanentlyFlag.cs` - Action that calls back into BuildService.SetRetainPermanentlyFlag (`12-25`)
- `RadarBackend/Validators/impl/MilestoneProgressionValidator.cs` - Default forward-only milestone progression check (`8-17`)
- `RadarBackend/Validators/impl/AVScanStatusMilestoneValidator.cs` - Gate: AV must be 'successful' before further promotion (if Artifactory artifact is set) (`13-21`)
- `RadarBackend/Migrations/20260514104619_BuildMilestoneAborted.cs` - Most-recent milestone-related schema change — adds 'BUILD ABORTED' milestone (Level=10, PromotionState=0) (`12-19`)
- `RadarBackend/Models/Output/Build/BuildRecordDto.cs` - The flat output DTO for GET BuildRecord — shows every public field the API exposes about a build (45+ fields incl ArtifactoryServerCredentialId, isRetainable computed flag, RadarBuildURL Trellix-link-builder) (`6-114`)
- `RadarBackend/Models/Local/Build/BuildRecordModel.cs` - Wire-input model for primary create — note Parameters: Dictionary<string,object> for arbitrary Jenkins params (`8-137`)
- `RadarBackend/Models/Local/Build/CreateBuildRecordModel.cs` - Wire-input model for the import-style /Build/Create endpoint (`6-42`)
- `pipeline-common/vars/radar.groovy` - Canonical caller — every Jenkins build invokes private call() to POST BuildRecord and orbit.buildRecordId(response.BuildRecordID) captures the ID for the rest of the pipeline (`11-95 create flow, 110-122 updateBuildResultInRadar, 139-152 updateBuildMileStoneInRadar, 171-185 setArtifactoryUrlInRadar, 222-234 markBuildStep, 246-256 getBuildRecord, 280-300 buildSearch (radar.BuildSearchByType wrapper)`)

### Open questions / things to verify

- BuildStep.StepResult is a free-string — what are the actual conventional values pipelines use? Found 'Pass', 'SUCCESS' in pipeline-common but no enum or constants in radar-backend code. Would need to grep pipeline-common more broadly to enumerate the de-facto values.
- BuildResult on BuildRecord is also a free-string (StringLength(500)). Common values inferred: 'IN_PROGRESS' (initial — BuildService.AddNewBuildRecord:147), 'SUCCESS', 'FAILED', 'ABORTED'. Not enforced anywhere in the backend.
- Full BuildMilestone seed list is data-only — would require querying the live DB or scraping all data-seeding migrations to enumerate them. Confirmed names: 'Queued' (initial — radar.groovy:33), 'BUILD PASSED' (default for BuildSearch — BuildController.cs:662), 'BUILD FAILED' (referenced in radar.groovy:132), 'BUILD ABORTED' (added in migration 20260514104619), but the full table likely has 20+ rows incl 'CODE COMPLETE', 'CODE EXPORT COMPLETE', RTW/RTQA-related milestones (inferred from CLAUDE.md mention of 'priority:actionName' chain with RTW context).
- The 'Type' column on BuildRecord uses 'Default' vs 'Build' but BuildController normalizes 'default'/empty -> 'Default' and 'build' -> 'Build' (lines 130-159). Functionally how does Default differ from Build? Same behavior in code (both use generateBuildNumber=true, no package). Seems to be a legacy distinction.
- BuildArtifactArtifactory keyed on BuildRecordId (PK) — POST /Build/ArtifactoryUrl uses .Add (BuildRepository.SetArtifactoryUrl:23) not upsert. If called twice on same build will throw — need to confirm whether this endpoint is idempotent or only-once.
- SaveBuildRecord is wrapped in `lock (syncLock)` — a static instance lock per-process. This does NOT scale across multiple Radar instances; uniqueness across processes relies solely on the IX_BuildRecords_BuildNumber_ComponentId index (without unique constraint shown). Worth confirming whether the index is unique or if duplicate build numbers are possible under multi-instance Radar.
- Is there a BuildStepResult separate entity? Confirmed: NO. The brief mentions BuildStepResult — actual implementation stores result as a string column on BuildStep and the upsert pattern overwrites prior results (no per-step result history).
- Does the BuildController have an endpoint to query the active validator chain or the action chain per milestone? Couldn't find one — UI must hit /Build/BuildMilestoneProgressions which returns Actions per milestone (BuildService.GetBuildMilestoneProgression:498-524). Validators are not exposed via API (only configured in appsettings.Radar.MileStoneChangeValidation).
- How does extract_build_record_id from utils work in pipeline-common? `grep` for the term found no hits — the pipeline retrieves the build record ID directly from the radar.groovy response (line 57: `orbit.buildRecordId(response.BuildRecordID)`) and stores it via `orbit` helper. There is no console-log scraping step in the modern radar.groovy. The 'extract_build_record_id from console' pattern may be legacy or live elsewhere (orbit-pypeline).
- RetainPermanently has TWO mechanisms: POST /Build/RetainBuildPermanently endpoint AND the SetRetainPermanentlyFlag action fired by milestone promotion. Both go through BuildService.SetRetainPermanentlyFlag which recurses through orbit dependencies. The endpoint and the action use identical code paths — no behavior difference beyond who calls it.
- Are there any cancel/abort endpoints? Found BuildService.CancelAllBuildsForProduct (line 1274) called by ProductService when decommissioning, but no per-build cancel endpoint. The 'BUILD ABORTED' milestone exists (PromotionState=0, Searchable=0) — caller would set it via the regular milestone POST.
- No webhook/SSE for build state changes — UI must poll. Composite MCP tools that wait should use polling unless we add a long-poll endpoint.

---

## Jenkins -> Radar callbacks (how Jenkins / pipeline-common talks to Radar)

### Summary

Every Orbit Jenkins job authenticates to Radar with a single shared Jenkins credential `orbit_radar_cred` which holds a long-lived (10-year) service-account JWT issued by the `IssueToken` CLI. The HTTP plumbing is `vars/request.groovy` (which uses `withCredentials(usernamePassword(...))` and shells out via `pypeline executeOnNode http`) calling URLs assembled from the canonical map in `vars/global.groovy:85-127`. The build lifecycle is born when `radar.groovy:11` POSTs to `/api/Build/BuildRecord` -- this is the only Radar call that auto-creates a Component on demand; everything downstream is keyed by the returned `BuildRecordID` stored in the `orbit.Store` singleton. Almost every Jenkins-callable controller method uses `[ProductAction(AuthorizationArgumentsType.BuildRecordIdInModel, "BuildRecordID")]` for per-product auth -- meaning the service account user must be a member of a ProductGroup with the right permission for the resolved product. A small set of endpoints are deliberately `[AllowEveryone]` (webhook trigger, login, product create, two GetBuildsForComponent flavors). There is NO binary artifact upload endpoint on Radar -- artifacts go to Artifactory, and Radar only stores the URL + checksums via `POST /api/Build/ArtifactoryUrl` + `POST /api/Artifacts/Artifacts`. There is NO dedicated Defect endpoint either; defects are submitted as part of `POST /api/Coverity/CoverityResults` (DefectsList array).

### Entities

**BuildRecord** (`RadarBackend/Models/Entities/BuildRecord.cs (referenced from BuildController.cs:1185)`)
- _Purpose:_ The system-of-record row for one Jenkins build run
- _Fields:_ `BuildRecordId (PK)`, `ProductId`, `ComponentId`, `BuildNumber`, `PackageNumber`, `Branch`, `BuildMilestone (FK)`, `BuildUrl`, `BuildResult`, `Type`, `BuildSystemJobName`, `TimeStamp`, `AvScanStatus`, `WhitelistingStatus`
- _FKs:_ `ProductId -> Product`, `ComponentId -> Component`, `BuildMilestone -> BuildMilestone`
- _Enums/statuses:_
  - Type: Default | Build | Package | BuildAndPackage
  - BuildResult: free string, conventionally SUCCESS | FAILURE | IN_PROGRESS
  - AvScanStatus: enum from RadarConfiguration.AVScanStatusDomain, monotonic-by-promotion-state
- _Lifecycle:_ Created by POST /Build/BuildRecord (auto-generated build #) or POST /Build/Create (caller-supplied build #). Updated by /BuildStep, /BuildResult, /BuildMilestone, /ArtifactoryUrl, /AvScanStatus, /UpdateWhitelistStatus, /AntivirusDatVer, /Note. Soft-cleaned by /CleanUp (no delete).

**Bom** (`RadarBackend/Models/Entities/Bom.cs`)
- _Purpose:_ One BOM per BuildRecord -- container for SCM / eCM / Orbit / Artifactory dependencies
- _Fields:_ `BomId (PK)`, `BuildRecordId (FK, unique)`, `BuildSystem`, `BuildSystemVersion`, `OriginalIdentifier`, `BomType`, `BomLocked`
- _FKs:_ `BuildRecordId -> BuildRecord`
- _Enums/statuses:_
  - BomLocked: NULL = unlocked, 1 = locked
- _Lifecycle:_ Created by POST /Bom/Bom (called by bom.initBOM right after BuildRecord create). Populated by /Bom/CodeExport, /Bom/EcmDependency, /Bom/OrbitDependency, /Bom/ArtifactoryDependency, /Bom/SymbolTransaction, /Bom/EcmMockMasterRecord. Frozen by /Bom/LockBom (after lock, all writes return 400 BomIsLockedException).

**BuildMilestone** (`RadarBackend/Models/Entities/BuildMilestone.cs`)
- _Purpose:_ Lookup table of allowed promotion-state names (e.g. 'Queued', 'BUILD PASSED', 'BUILD IS A THROW-AWAY')
- _Fields:_ `BuildMilestoneId (PK)`, `Name`, `PromotionState (numeric)`, `Active`
- _Enums/statuses:_
  - PromotionState is the ordering used to drive the action chain (RadarConfiguration.MileStoneChangeAction='420:SetRetainPermanentlyFlag,90:TriggerJob,21:Notify')
- _Lifecycle:_ Reference data -- managed by admins, not pipelines. Pipelines reference by Name string.

**BuildMilestonesRecord** (`RadarBackend/Models/Entities/BuildMilestonesRecord.cs`)
- _Purpose:_ Append-only history of milestone transitions for a build
- _Fields:_ `Id (PK)`, `BuildRecordId (FK)`, `PreviousBuildMilestoneId`, `NewBuildMilestoneId`, `Username`, `Comment`, `Timestamp`, `CreatedOn`
- _FKs:_ `BuildRecordId -> BuildRecord`, `PreviousBuildMilestoneId / NewBuildMilestoneId -> BuildMilestone`
- _Lifecycle:_ Insert-only via POST /Build/BuildMilestone. Read via GET /Build/BuildMilestoneHistory.

**BuildSystemJob** (`RadarBackend/Models/Entities/BuildSystemJob.cs`)
- _Purpose:_ A registered Jenkins job under a product/component -- the unit /BuildSystemJob/Trigger acts on
- _Fields:_ `Id (PK)`, `Name`, `Url`, `Type (e.g. 'mb pipeline')`, `ProductId`, `ComponentConfigId`
- _FKs:_ `ProductId -> Product`, `ComponentConfigId -> ComponentConfig`
- _Enums/statuses:_
  - Type: 'mb pipeline' requires Branch on trigger
- _Lifecycle:_ Created/deleted via BuildSystemJobController CRUD. Trigger requires server status=ready.

**ArtifactoryInstance** (`RadarBackend/Models/Entities/ArtifactoryInstance.cs`)
- _Purpose:_ Registered Artifactory server -- name, URL, credentialId, BuildUrlFormat template
- _Fields:_ `Id (PK)`, `Name`, `Url (Server)`, `BuildUrlFormat`, `Domain`, `CredentialId`
- _Lifecycle:_ Managed via ArtifactoryInstanceController. Pipelines read via GET /ArtifactoryInstance/getByName during artifact upload.

**BuildArtifactArtifactory** (`RadarBackend/Models/Entities/BuildArtifactArtifactory.cs`)
- _Purpose:_ 1:1 with BuildRecord -- stores the Artifactory URL/path/repo for the build's binaries (Radar stores ONLY pointers, never the binary)
- _Fields:_ `Id`, `BuildRecordId (FK)`, `ArtifactoryInstanceId`, `ArtifactoryUrl`, `ArtifactoryBuildUrl`, `ArtifactsRoot`
- _FKs:_ `BuildRecordId -> BuildRecord`, `ArtifactoryInstanceId -> ArtifactoryInstance`
- _Lifecycle:_ Created on POST /Build/ArtifactoryUrl (radar.setArtifactoryUrlInRadar, once-per-build).

**Artifacts (ScannedArtifacts)** (`RadarBackend/Models/Entities/Artifacts.cs (referenced)`)
- _Purpose:_ Per-file Path+CheckSum table that the AVScan job consumes to know what to scan
- _Fields:_ `Id`, `BuildRecordId`, `Path`, `CheckSum (SHA-256)`
- _FKs:_ `BuildRecordId -> BuildRecord`
- _Lifecycle:_ Inserted via POST /Artifacts/Artifacts after Artifactory upload. Locked once AvScan starts -- post-start writes return 400.

**BuildNode** (`RadarBackend/Models/Entities/BuildNode.cs`)
- _Purpose:_ Record of a Jenkins agent node used by a build (for AVScan per-node status, build signing)
- _Fields:_ `NodeId (PK)`, `BuildRecordId (FK)`, `nodeName`, `jobGuid`, `nodeLabel`, `guestNodeLabel`, `guestImage`
- _FKs:_ `BuildRecordId -> BuildRecord`
- _Lifecycle:_ Created on POST /Build/Node from radar.createNodeRecord (called from node.groovy when an agent is acquired).

**TestRecord / TestSuite / TestCaseResult** (`RadarBackend/Models/Entities/TestRecord.cs`)
- _Purpose:_ Hierarchical test result rows for a build
- _Fields:_ `TestRecordId, BuildRecordId, TestType, Platform, Architecture, URL, Result | TestSuiteId, TestRecordId, TestSuiteName, TotalNumberOfTests | Id, TestSuiteId, Name, Result`
- _FKs:_ `TestRecord.BuildRecordId -> BuildRecord`, `TestSuite.TestRecordId -> TestRecord`, `TestCaseResult.TestSuiteId -> TestSuite`
- _Enums/statuses:_
  - Result: Passed | Failed | Pending (enforced by testService)
- _Lifecycle:_ POST /Test/TestRecord creates record + suites + cases in one shot. POST /Test/TestRecordResult updates rollup. POST /Test/TestCaseResult appends individual cases.

**JobTriggerConfig + JobTriggerParameter + JobTriggerParameterValue** (`RadarBackend/Data/BaseContext.cs:930-974`)
- _Purpose:_ Stored Jenkins-job-trigger templates that the milestone TriggerJob action uses to fire downstream builds
- _Fields:_ `JobTriggerConfig.Id, ComponentId/ComponentConfigId, BuildSystemJobId, BuildMilestoneId`, `JobTriggerParameter.Id, JobTriggerConfigId, Name`, `JobTriggerParameterValue.Seq, JobParameterConfigId or literal`
- _FKs:_ `BuildSystemJobId -> BuildSystemJob`, `ComponentId -> Component`, `BuildMilestoneId -> BuildMilestone`
- _Lifecycle:_ CRUD via JobTriggerConfigController. Consumed by Actions/impl/TriggerJob.cs which calls jenkinsService.TriggerBuild() when a build advances past the configured milestone.

### Endpoints

| Method | Path | Purpose | Auth | Callers | Prerequisites |
|---|---|---|---|---|---|
| POST | `/api/Build/BuildRecord` | PRIMARY birth of a build record. Returns {BuildRecordID, BuildNumber, PackageNumber}. Auto-creates Component row if (componentName, componentVersion) is new. Generates build/package numbers under a process-wide lock. Triggers bom.initBOM() in the Groovy caller immediately after success. | JWT (orbit_radar_cred) + [ProductAction(ProductNameInModel, 'Product')] -> user must be in a ProductGroup with permission for the Product short-name | ONLY pipeline-common/vars/radar.groovy (private def call(), called by orbitbuild.groovy stage initialization). Not normally called by user pipelines. | Product must already exist (no auto-create here -- ProductController.Create is the only product-creation path); User identity in JWT must map to a Radar User row that belongs to a ProductGroup with the right permission for the named Product; DuplicateFilter('guid') prevents two concurrent calls with the same GUID from creating duplicate records |
| POST | `/api/Build/Create` | ALTERNATE birth flow used for back-filling from external build systems with their own taxonomy. Validates that Component+Version exists or creates it; will NOT auto-generate build numbers (caller supplies BuildNumber). Supports taxonomy mappers configured in Taxonomy.Mappers. Returns BuildNumberDto<int>. | JWT + [ProductAction(ProductNameInModel, 'ProductName')] | External CI systems back-filling Radar (e.g. test pipelines that ran without orbit). Not on the main Jenkins path. | Product exists; Either an Artifactory instance matching BuildArtifactArtifactory.ArtifactoryServer or a fileshare must be registered (mutually exclusive) |
| POST | `/api/Build/BuildMilestone` | Advance a build to a new milestone. Runs validator chain (RadarConfiguration.MileStoneChangeValidation) before saving, then executes the action chain (MileStoneChangeAction) -- e.g. SetRetainPermanentlyFlag, TriggerJob, Notify. Also pushes the milestone to eCM for any mocked records. | JWT + [ProductAction(BuildRecordIdInModel, 'BuildRecordID')] | radar.groovy:139 updateBuildMileStoneInRadar() -- called from delivery.groovy, predelivery.groovy, antivirus.groovy | Build record exists; Validator chain in RadarConfiguration.MileStoneChangeValidation may require BOM/AVScan/Coverity prerequisites for higher promotion states |
| POST | `/api/Build/BuildResult` | Final build outcome -- SUCCESS / FAILURE / etc. | JWT + [ProductAction(BuildRecordIdInModel, 'BuildRecordID')] | radar.groovy:110 updateBuildResultInRadar() -- end of orbitbuild.groovy pipeline | Build record exists |
| POST | `/api/Build/BuildStep` | Add or update one named build stage / step (e.g. Compile=Pass, Test=InProgress) | JWT + [ProductAction(BuildRecordIdInModel, 'BuildRecordID')] | radar.groovy:222 markBuildStep() -- called from EVERY stage wrapper in stage.groovy | Build record exists |
| POST | `/api/Build/BuildLog` | Append a structured log line {Level, Type, Stage, Service, Message} to the build's log view | JWT + [ProductAction(BuildRecordIdInModel, 'BuildRecordId')] | radar.groovy:676 addBuildLog() -- called from artifacts.upload/download error handlers and other failure paths | Build record exists |
| POST | `/api/Build/ArtifactoryUrl` | Set the Artifactory location for the build's artifacts -- pure metadata, no upload | JWT + [ProductAction(BuildRecordIdInModel, 'BuildRecordID')] | radar.groovy:171 setArtifactoryUrlInRadar(), called once-per-build by artifacts.groovy:540 setArtifactoryUrlInRadar() | Build record exists; Artifactory instance named in payload must be registered in Radar (ArtifactoryInstanceController) |
| POST | `/api/Artifacts/Artifacts` | Register the list of (file path, SHA-256 checksum) uploaded to Artifactory so AvScan knows what to scan. NOT a binary upload. | JWT + [ProductAction(BuildRecordIdInModel, 'BuildRecordId')] | radar.groovy:740 postArtifacts(), called by artifacts.groovy:128 right after Artifactory upload | Build record exists; AvScan must not yet have started for this build (400 if it has) |
| POST | `/api/Build/AvScanStatus` | Update build-level AV scan status (Passed/Failed/InProgress -- domain-driven enum). Enforces monotonic promotion-state transitions. | JWT + [ProductAction(BuildRecordIdInModel, 'BuildRecordId')] | AVScan job (AWS Batch worker, not pipeline-common directly). pipeline-common's antivirus.groovy uses radar.updateAvScanFlag (nodeID-level) and radar.updateBuildMileStoneInRadar instead. | Build record exists; Status must be a known enumerate in RadarConfiguration.AVScanStatusDomain; New status promotionState must be >= current |
| POST | `/api/Bom/Bom` | Initialize the BOM row for the build (one BOM per BuildRecord, ever). The actual data lives in CodeExport/EcmDependency/OrbitDependency/ArtifactoryDependency rows that reference this BOM. | JWT + [ProductAction(BuildRecordIdInModel, 'BuildRecordId')] | bom.groovy:4 initBOM() -- called automatically by radar.groovy:94 right after BuildRecord create | Build record exists; BOM must not already exist for this build |
| POST | `/api/Bom/CodeExport` | Add a SCM/git checkout record to the BOM (creates/links a SourceCode row keyed by github-instance + path + commit) | JWT + [ProductAction(BuildRecordIdInModel, 'BuildRecordId')] | bom.groovy:43 scmBOM() -- called per git checkout from git.groovy | BOM exists and is NOT locked (BomIsLockedException); The Github instance referenced by ScmUrl must be registered in Radar (GithubInstanceController); If LfsRepository set, LfsArtifactoryInstance must be too AND must resolve to a registered instance |
| POST | `/api/Bom/EcmDependency` | Record a dependency on an eCM build/package | JWT + [ProductAction(BuildRecordIdInModel, 'BuildRecordId')] | bom.groovy:89 eCMBOM() | BOM exists and is NOT locked |
| POST | `/api/Bom/OrbitDependency` | Record a dependency on another Orbit build (by its BuildRecordId) | JWT + [ProductAction(BuildRecordIdInModel, 'BuildRecordId')] | bom.groovy:121 orbitBOM() | BOM exists and is NOT locked |
| POST | `/api/Bom/ArtifactoryDependency` | Record a dependency on Artifactory files (paths under a root) | JWT + [ProductAction(BuildRecordIdInModel, 'BuildRecordId')] | radar.groovy:708 createArtifactoryDependency() (note: lives in radar.groovy not bom.groovy) | BOM exists (lock check not enforced here -- see BomController.cs:368-391); Artifactory instance must be registered |
| POST | `/api/Bom/EcmMockMasterRecord` | Store the eCM master ID for an eCM mock record so milestone updates can sync to eCM later | JWT + [ProductAction(BuildRecordIdInModel, 'BuildRecordID')] | bom.groovy:175 ecmMockedRecordID() | BOM exists and is NOT locked |
| POST | `/api/Bom/SymbolTransaction` | Record a symstore.exe transaction ID for the build (for later symbol delete) | JWT + [ProductAction(BuildRecordIdInModel, 'BuildRecordId')] | radar.groovy:348 sendSymbolsTransactionID() (called from symbols.groovy) | BOM exists and is NOT locked |
| POST | `/api/Bom/LockBom` | Freeze the BOM -- no more CodeExport / EcmDependency / OrbitDependency / SymbolTransaction / EcmMockMasterRecord writes after this | JWT + [ProductAction(BuildRecordIdInModel, 'BuildRecordId')] | bom.groovy:195 lockBOM() | BOM exists and is NOT already locked |
| POST | `/api/Bom/AntiVirusDatVer` | Record the AV DAT version used to scan this build (route prefix mismatch: see BuildController.AntivirusDatVer at /api/Build/AntivirusDatVer -- pipeline-common posts to bom path per global.groovy:95) | JWT + [ProductAction(BuildRecordIdInModel, 'BuildRecordId')] | bom.groovy:148 avDatVersion(). Note: the actual controller is BuildController not BomController -- there is a route ambiguity worth verifying. | Build record exists |
| POST | `/api/Build/Node` | Register a build node (Jenkins agent) used by this build. Returns NodeId used by subsequent AVScan / signing calls. | JWT + [ProductAction(BuildRecordIdInModel, 'BuildRecordID')] | radar.groovy:420 createNodeRecord() -- called from node.groovy when a node is acquired | Build record exists |
| POST | `/api/Test/TestRecord` | Create a new test record + its suites + test-case results. Returns TestRecordID for later TestRecordResult / TestCaseResult updates. | JWT + [ProductAction(BuildRecordIdInModel, 'BuildRecordID')] | Not present in pipeline-common's radar.groovy -- testing.groovy does NOT push a structured test record via this endpoint in the code I scanned. Test result publication appears to go via Artifactory + radar-uploader (see .orbit/standard.groovy in radar-backend itself for the pattern). This is a GAP worth confirming. | Build record exists; Platform must be a valid enum (testService.CheckForValidPlatformValue); Architecture must be valid; Result if provided must be Passed/Failed/Pending |
| POST | `/api/Test/TestRecordResult` | Update a test record's overall result post-hoc | JWT + [ProductAction(TestRecordIdInModel, 'TestRecordID')] | (see TestRecord gap) | Test record exists |
| POST | `/api/Test/TestCaseResult` | Append/update a single test case result inside an existing test suite | JWT + [ProductAction(TestRecordIdInModel, 'TestRecordID')] | (see TestRecord gap) | Test record + suite exist |
| POST | `/api/CodeCoverage/CodeCoverageResults` | Upload code coverage summary -- Bullseye / etc. | JWT + [ProductAction(BuildRecordIdInModel, 'BuildRecordID')] | radar.groovy:595 setBullseyeResults() -- called from bullseye.groovy | Build record exists; Coverage tool must exist (404 otherwise) |
| POST | `/api/Coverity/CoverityResults` | Upload Coverity scan summary AND defects (defects are nested DefectsList[]; there is NO separate Defect endpoint) | JWT + [ProductAction(BuildRecordIdInModel, 'BuildRecordID')] | coverity.groovy (deprecated step) -- modern Coverity invocation may be elsewhere | Build record exists; No prior Coverity results for the same BuildTarget |
| POST | `/api/Protex/ProtexResults` | Upload Black Duck Protex license-scan results | JWT + [ProductAction(BuildRecordIdInModel, 'BuildRecordId')] | radar.groovy:831 setProtexResults() | Build record exists |
| POST | `/api/VerDir/VerDirResults` | Upload VerDir verification scan results (per-file failure rows nested) | JWT + [ProductAction(BuildRecordIdInModel, 'BuildRecordID')] | verdir.groovy (not yet inspected -- likely calls this) | Build record exists; No prior VerDir result; If FailureCount != 0 then FailureList must be populated |
| POST | `/api/QwietAi/Scan` | Record a QwietAI (formerly ShiftLeft) scan link/metadata | JWT + [ProductAction(BuildRecordIdInModel, 'BuildRecordId')] | radar.groovy:396 uploadShiftLeftScanDetails() -- called from qwietAI.groovy | Build record exists |
| POST | `/api/BuildSigning/Create` | Record a build-signing event (one file at a time). Note class-level [AuthorizationFilter] not [Authorize] -- it consults membership groups; signing controller is special. | [AuthorizationFilter] (group-based via membership) + [ProductAction(BuildRecordIdInModel, 'BuildRecordID')] | radar.groovy:644 addBuildSigningInRadar() | Build record exists; BuildNode (Node ID returned from /api/Build/Node) exists |
| POST | `/api/Build/UpdateWhitelistStatus` | Update the build's whitelisting promotion (enforces allowed-transition graph) | JWT + [ProductAction(BuildRecordIdInModel, 'BuildRecordID')] | whitelisting.groovy | Build record exists; Transition allowed per current.NextMaxPromotionState >= requested.PromotionState |
| POST | `/api/Build/AntivirusDatVer` | Update the AV DAT version for the build (NOTE this is on BuildController, but global.groovy routes via bom/AntiVirusDatVer) | JWT + [ProductAction(BuildRecordIdInModel, 'BuildRecordId')] | (route ambiguity -- see Bom/AntiVirusDatVer entry) | Build record exists |
| POST | `/api/Build/Note` | Set free-text note on the build | JWT + [ProductAction(BuildRecordIdInModel, 'BuildRecordId')] | radar.groovy:981 setNote() | Build record exists |
| POST | `/api/Build/CleanUp` | Mark a set of build records as cleaned up (workspace/artifacts removed) | JWT (no ProductAction -- callable by anyone authenticated) | Cleanup jobs -- the orbit-pypeline workspace teardown step | None enforced beyond auth |
| POST | `/api/Build/SetS3Copied` | Flag build as copied to S3 cold storage | JWT | S3 archive job | Build record exists |
| POST | `/api/Build/RetainBuildPermanently` | Mark build for permanent retention -- runs milestone actions and returns their outcomes | JWT + [ProductAction(BuildRecordIdInModel, 'BuildRecordId')] | delivery.groovy / promotion stage | Build record exists |
| POST | `/api/Build/RescheduleAvScan` | Re-trigger an AVScan AWS Batch job for the build | JWT + [ProductAction(BuildRecordIdInModel, 'BuildRecordId')] | Manual / UI-initiated; not pipeline-common | Build record exists |
| POST | `/api/BuildSystemJob/Trigger` | Trigger a registered Orbit Jenkins job via Radar (Radar forwards through the Jenkins reverse-proxy). Auto-generates orbitGUID, injected as a build parameter -- this is THE seed value the new build's radar.groovy will use to call /Build/BuildRecord with Guid set, enabling cross-reference. | [Authorize] + [AllowEveryone] (auth-bypassed for service callers -- BuildSystemJobController.cs:425-426) | radar.groovy:523 triggerOrbitBuild() / orbit.groovy:44 triggerBuild() / TriggerJob action in milestone chain | Job must exist in Radar BuildSystemJobs; Product's Jenkins server status must be 'ready' (InvalidServerStatusException otherwise); For mb-pipeline type jobs, Branch is REQUIRED (BranchMissingException) |
| POST | `/api/BuildSystemJob/WebhookJobTrigger` | Webhook variant -- accepts arbitrary body, expects jobId + branch among parsed parameters. No JWT required. | [AllowEveryone] -- COMPLETELY UNAUTHENTICATED. Login resolves to 'upstream-process' (BuildSystemJobController.cs:539). This is the GitHub webhook / Artifactory webhook entry point. | External webhooks (GitHub push, Artifactory promote). NOT called from pipeline-common. | jobId must be in parameters; Same server-ready check as /Trigger |
| GET | `/api/Build/BuildRecord` | Read a build record by id OR by (componentName, componentVersion, buildNumber[, packageNumber, type]) | JWT | radar.groovy:246 getBuildRecord() | - |
| GET | `/api/Build/GetBuildByGuid` | Look up a build by its orbitGUID -- the seed value returned from /BuildSystemJob/Trigger. Used by triggerOrbitBuild(wait:true) to poll for completion. | JWT | radar.groovy:763 getBuildRecordByGUID() | - |
| GET | `/api/Build/BuildSearchByType` | Search for a build by product/component/version/milestone -- powers the 'last good build' lookup used in dependency resolution | JWT | radar.groovy:280 buildSearch() | - |
| GET | `/api/BuildSystemJob/getBuildSystemJobIdByName` | Resolve (product, component, jobName) -> internal BuildSystemJob ID for use with /Trigger | JWT | radar.groovy:494 getBuildSystemJobId() -- used inside orbit.triggerBuild() | Product, Component, Job all exist |
| GET | `/api/ArtifactoryInstance/getByName` | Look up Artifactory instance metadata (URL, credentialId, BuildUrlFormat, Domain) | JWT | radar.groovy:785 getArtifactoryInstanceByName(), called by artifacts.groovy:522 | - |
| GET | `/api/GithubInstance/getAll` | Return all registered GitHub instances (config bootstrap) | JWT | radar.groovy:802 getGithubInstances() and config.groovy:22 | - |
| GET | `/api/Product/getProductByShortName` | Look up product by short name (used by config bootstrap) | JWT (master:true -- executes on Jenkins controller, not agent) | radar.groovy:876 getProductByShortName() | - |
| GET | `/api/Build/ConsoleLog` | Proxy /cleanLogText/progressiveText from Jenkins through Radar (no need for the caller to talk to Jenkins directly) | JWT | UI (radar-client), validation tooling | Build exists; Product's Jenkins server has not been re-provisioned since the build; Server status == 'ready' |
| POST | `/api/BuildConfiguration/GetValues` | Bulk read of build-configuration key/values used to bootstrap the pipeline's `config()` step | JWT | config.groovy:15 -- the very first thing every pipeline does | - |

#### Request / response shapes

`POST /api/Build/BuildRecord`
- _Request:_ BuildRecordModel: required {Product, Component, ComponentVersion, BuildMilestone, URL, BuildSystemNumber}; optional {Branch, UserInfo, KickOffComment, Type=Default\|Build\|BuildAndPackage\|Package, PackageNumber, PackageToBuildNumber, PackageToLatestBuildMilestone, PackageType, BuildSystemJobName, GUID, Parameters (Dictionary<string,object>)}. See Models/Local/Build/BuildRecordModel.cs:8-137
- _Response:_ BuildNumberDto<string> {BuildRecordID, BuildNumber, PackageNumber}

`POST /api/Build/Create`
- _Request:_ CreateBuildRecordModel: required {ProductName, ComponentName, ComponentVersion, BuildNumber, BuildMilestone, BuildUrl, BuildResult, BuildSystemName, BuildSystemVersion, OriginalIdentifier}; optional {PackageNumber, Branch, BuildMilestoneHistory[], Type, BuildSystemJobName, BOMLocked, BuildArtifactArtifactory{ArtifactoryBuildURL, ArtifactoryServer, ArtifactoryURL, ArtifactsRoot}, BuildArtifactFileshare{Server, RelativePath}}. See Models/Local/Build/CreateBuildRecordModel.cs:6-42
- _Response:_ BuildNumberDto<int> {BuildRecordID, BuildNumber, PackageNumber}

`POST /api/Build/BuildMilestone`
- _Request:_ BuildMilestoneData {BuildRecordID, BuildMilestone (string name e.g. 'BUILD PASSED'), Comment, TagGithub, CustomTag}
- _Response:_ IEnumerable<BuildMilestoneRecordDto> -- full milestone history including the newly inserted row + any action responses

`POST /api/Build/BuildResult`
- _Request:_ BuildResultModel {BuildRecordID, BuildResult, BuildComment}
- _Response:_ 204 No Content

`POST /api/Build/BuildStep`
- _Request:_ BuildStepModel {BuildRecordID, StepName, StepResult}
- _Response:_ 204

`POST /api/Build/BuildLog`
- _Request:_ BuildLogModel {BuildRecordId, messages: [{Level, Type, Stage, Service, Message}]}
- _Response:_ 204

`POST /api/Build/ArtifactoryUrl`
- _Request:_ ArtifactoryUrlModel {BuildRecordID, ArtifactoryUrl, ArtifactoryBuildUrl, artifactsRoot, ArtifactoryInstanceName}
- _Response:_ 204

`POST /api/Artifacts/Artifacts`
- _Request:_ ArtifactsModel {BuildRecordId, Files: [{Path, CheckSum}]}
- _Response:_ 204

`POST /api/Build/AvScanStatus`
- _Request:_ AvScanStatusModel {BuildRecordId, Status, Error}
- _Response:_ 204

`POST /api/Bom/Bom`
- _Request:_ BomModel {BuildRecordId, BomType, BuildSystem, BuildSystemVersion}
- _Response:_ 204 (or 400 if BOM already exists)

`POST /api/Bom/CodeExport`
- _Request:_ CodeExportModel {BuildRecordId, BomType, ScmType, ScmVersion, ScmCommit, ScmBranch, Credential, ScmUrl, LfsRepository?, LfsArtifactoryInstance?}
- _Response:_ SourceCodeDto

`POST /api/Bom/EcmDependency`
- _Request:_ EcmDependencyModel {BuildRecordId, BomType, EcmMasterId, EcmProjectName, EcmBuildNumber, EcmPackageNumber, EcmVersion}
- _Response:_ 204

`POST /api/Bom/OrbitDependency`
- _Request:_ OrbitDependencyModel {BuildRecordId, BomType, DependencyBuildRecordId}
- _Response:_ 204

`POST /api/Bom/ArtifactoryDependency`
- _Request:_ ArtifactoryDependencyModel {BuildRecordId, ArtifactoryInstanceName, Root, Files: string[]}
- _Response:_ 204

`POST /api/Bom/EcmMockMasterRecord`
- _Request:_ EcmMockMasterRecord {BuildRecordID, EcmMockMasterRecordId}
- _Response:_ 204

`POST /api/Bom/SymbolTransaction`
- _Request:_ SymbolTransactionModel {BuildRecordId, TransactionId}
- _Response:_ 204

`POST /api/Bom/LockBom`
- _Request:_ LockBomModel {BuildRecordId}
- _Response:_ 204

`POST /api/Bom/AntiVirusDatVer`
- _Request:_ AvScanDatVersionModel {BuildRecordId, Version}
- _Response:_ 204

`POST /api/Build/Node`
- _Request:_ NodeModel {BuildRecordID, nodeName, jobGuid, nodeLabel, guestNodeLabel, guestImage}
- _Response:_ NodeIdDto {NodeId}

`POST /api/Test/TestRecord`
- _Request:_ TestRecordModel {BuildRecordID, TestType, Platform, Architecture, URL, Result, Suites: [{TestSuiteName, TotalNumberOfTests, TestCases: [{TestCaseName, TestCaseResult}]}]}
- _Response:_ TestRecordIdDto {TestRecordId}

`POST /api/Test/TestRecordResult`
- _Request:_ TestRecordResultModel {TestRecordID, TestResult}
- _Response:_ 204

`POST /api/Test/TestCaseResult`
- _Request:_ TestCaseResultModel {TestRecordId, TestSuiteName, TestCaseName, TestCaseResult}
- _Response:_ 204

`POST /api/CodeCoverage/CodeCoverageResults`
- _Request:_ CodeCoverageModel {BuildRecordID, CoverageTool, CoverageToolVersion, CoverageType, FunctionCoverage, UncoveredFunctions, DecisionCoverage, UncoveredDecision}
- _Response:_ 204

`POST /api/Coverity/CoverityResults`
- _Request:_ CoverityModel {BuildRecordID, BuildTarget, FilesAnalyzed, TotalLOCAnalyzed, FunctionsAnalyzed, PathsAnalyzed, Duration, URL, NewDefectsFound, OutstandingDefects, DefectsList: [{Cid, Severity, Classification, Impact, File, Category, Type}]}
- _Response:_ 204 (400 if results for {BuildRecordID, BuildTarget} already exist)

`POST /api/Protex/ProtexResults`
- _Request:_ ProtexModel {BuildRecordId, FilesAnalyzed, FilesSkipped, PendingID, NoDiscoveries, ProjectID, URL, RepoScanned, DiscoveredComponents, TotalComponents, TotalLicenses, PendingReview, LicenseViolations}
- _Response:_ 204

`POST /api/VerDir/VerDirResults`
- _Request:_ VerDirModel {BuildRecordID, BuildNumber, FilesAnalyzed, FailureCount, Status, FailureList: [{File, Errors: string[]}]}
- _Response:_ 204 (400 if VerDir already exists for build)

`POST /api/QwietAi/Scan`
- _Request:_ QwietAiScanModel {BuildRecordId, AppName, Branch, Timestamp, Id, Location, SourceCodeId}
- _Response:_ QwietAiScanDto

`POST /api/BuildSigning/Create`
- _Request:_ BuildSigningModel {BuildRecordID, BuildNode (NodeId), CertificateIdentity, Tool, Status, Message, TimestampServer, FileName}
- _Response:_ 204

`POST /api/Build/UpdateWhitelistStatus`
- _Request:_ WhitelistingStatusModel {BuildRecordID, WhitelistingStatus}
- _Response:_ 204

`POST /api/Build/AntivirusDatVer`
- _Request:_ AvScanDatVersionModel {BuildRecordId, Version}
- _Response:_ 204

`POST /api/Build/Note`
- _Request:_ BuildNoteModel {BuildRecordId, Note}
- _Response:_ 204

`POST /api/Build/CleanUp`
- _Request:_ int[] buildRecordIds
- _Response:_ 204

`POST /api/Build/SetS3Copied`
- _Request:_ int buildRecordId (query/body)
- _Response:_ 204

`POST /api/Build/RetainBuildPermanently`
- _Request:_ ActionByBuildRecordId {BuildRecordId}
- _Response:_ IEnumerable<BuildMilestoneActionDto>

`POST /api/Build/RescheduleAvScan`
- _Request:_ ActionByBuildRecordId {BuildRecordId}
- _Response:_ 204

`POST /api/BuildSystemJob/Trigger`
- _Request:_ TriggerBuildModel {Id (BuildSystemJob ID), Branch, Parameters: Dictionary<string, object>}
- _Response:_ TriggerBuildDto {JobUrl, orbitGUID}

`POST /api/BuildSystemJob/WebhookJobTrigger`
- _Request:_ Raw JSON body, parsed into TriggerBuildModel. MUST include 'jobId'; SHOULD include 'branch'
- _Response:_ TriggerBuildDto {JobUrl, orbitGUID}

`GET /api/Build/BuildRecord`
- _Request:_ Query params: buildRecordId? OR componentName + componentVersion + buildNumber [+ packageNumber, type=Build]
- _Response:_ BuildRecordDto

`GET /api/Build/GetBuildByGuid`
- _Request:_ Query: guid
- _Response:_ BuildRecordDto

`GET /api/Build/BuildSearchByType`
- _Request:_ Query: productName, componentName, componentVersion, milestone='BUILD PASSED', buildNumber?, type='Build', packageType?, packageNumber?, useExactMilestone=true
- _Response:_ BuildRecordDto

`GET /api/BuildSystemJob/getBuildSystemJobIdByName`
- _Request:_ Query: productName, componentName, jobName
- _Response:_ JobIdDto {BuildSystemJobId}

`GET /api/ArtifactoryInstance/getByName`
- _Request:_ Query: name
- _Response:_ ArtifactoryInstance object

`GET /api/GithubInstance/getAll`
- _Request:_ (none)
- _Response:_ List of GithubInstance

`GET /api/Product/getProductByShortName`
- _Request:_ Query: shortName
- _Response:_ Product DTO

`GET /api/Build/ConsoleLog`
- _Request:_ Query: buildRecordId, start=0
- _Response:_ text/plain proxied from Jenkins

`POST /api/BuildConfiguration/GetValues`
- _Request:_ (configuration query)
- _Response:_ Configuration values

### Flows (multi-step operations)

**Full Jenkins build lifecycle (Radar's view)**
- _Trigger:_ Jenkins job starts; orbitbuild.groovy enters initialization stage
- _Steps:_
  1. 0. (one-time at server boot) GET /BuildConfiguration/GetValues + GET /GithubInstance/getAll -- bootstrap pipeline config
  2. 1. radar.groovy::call() POST /Build/BuildRecord with {Product, Component, ComponentVersion, BuildMilestone='Queued', BuildSystemJobName, BuildSystemNumber=env.BUILD_NUMBER, Url=env.BUILD_URL, Guid=env.orbitGUID, Type, Parameters} -> returns BuildRecordID + BuildNumber
  3. 2. bom.groovy::initBOM() POST /Bom/Bom {BuildRecordId, BomType='BuildSystem Environment', BuildSystem='Orbit', BuildSystemVersion='2.11.0'}
  4. 3. node.groovy acquires Jenkins agent -> radar.createNodeRecord POST /Build/Node -> returns NodeId stored in orbit.Store.buildNodes
  5. 4. (per git checkout) bom.scmBOM POST /Bom/CodeExport (creates SourceCode + CodeExport row)
  6. 5. (per stage) radar.markBuildStep POST /Build/BuildStep {StepName=Compile, StepResult=Pass}
  7. 6. (build success) artifacts.upload -> artifacts.setArtifactoryUrlInRadar POST /Build/ArtifactoryUrl, then radar.postArtifacts POST /Artifacts/Artifacts with [{Path, CheckSum}]
  8. 7. (AV scan) antivirus.scanWorkspace -> on detection radar.updateAvScanFlag POST /Build/AVScanStatus + radar.updateBuildMileStoneInRadar 'BUILD IS A THROW-AWAY'
  9. 8. (coverage) bullseye.* -> radar.setBullseyeResults POST /CodeCoverage/CodeCoverageResults
  10. 9. (signing) radar.addBuildSigningInRadar POST /BuildSigning/Create (per file)
  11. 10. (symbols) radar.sendSymbolsTransactionID POST /Bom/SymbolTransaction
  12. 11. (eCM dependency, if applicable) bom.eCMBOM POST /Bom/EcmDependency + bom.ecmMockedRecordID POST /Bom/EcmMockMasterRecord
  13. 12. (downstream dep, if applicable) bom.orbitBOM POST /Bom/OrbitDependency
  14. 13. bom.lockBOM POST /Bom/LockBom -- BOM frozen from here on
  15. 14. radar.updateBuildMileStoneInRadar POST /Build/BuildMilestone 'BUILD PASSED' -- this fires the milestone action chain (TriggerJob etc.) and may notify eCM
  16. 15. radar.updateBuildResultInRadar POST /Build/BuildResult {BuildResult='SUCCESS'}
  17. 16. radar.markBuildComplete -- triggers ADMIN/uploadConsoleTextToArtifactory job
  18. 17. (later, by a cleanup job) POST /Build/CleanUp / POST /Build/SetS3Copied
- _Outputs:_ One BuildRecord with full BOM, milestone history, test results, coverage, signing rows, artifact pointers, log lines.
- _Failure modes:_
  - BadRequest if Type unrecognized at step 1
  - BomNotFoundException if any /Bom/* call fires before step 2
  - BomIsLockedException if /Bom/* writes happen after step 13
  - Build already exists if a build with same (product, component, version, buildNumber) exists at step 1 (DuplicateFilter on guid)
  - InvalidServerStatusException at step 14 if milestone action chain tries to trigger a job and the target product server is not ready

**Cross-build trigger (one Orbit build triggers another)**
- _Trigger:_ Either (a) explicit orbit.triggerBuild() call from a pipeline, or (b) milestone advance fires the TriggerJob action via JobTriggerConfig
- _Steps:_
  1. 1. GET /BuildSystemJob/getBuildSystemJobIdByName?productName=&componentName=&jobName= -> {BuildSystemJobId}
  2. 2. POST /BuildSystemJob/Trigger {Id=jobId, Branch, Parameters} -> {JobUrl, orbitGUID}
  3. 3. (radar internally) jenkinsService.TriggerBuild forwards to Jenkins reverse-proxy with orbitGUID injected as a build parameter
  4. 4. The new build starts, its pipeline-common executes radar.groovy with env.orbitGUID set, POSTs /Build/BuildRecord with Guid=that orbitGUID
  5. 5. (if waitFor) caller polls GET /Build/GetBuildByGuid?guid= until BuildResult is SUCCESS/non-IN_PROGRESS
- _Outputs:_ Two linked BuildRecords sharing an orbitGUID -- queryable from either end.
- _Failure modes:_
  - BranchMissingException if Type=='mb pipeline' and no Branch passed
  - InvalidServerStatusException if target product's Jenkins server not ready
  - RuntimeException if TriggerBuildDto.JobUrl is null

**Webhook-driven build trigger**
- _Trigger:_ GitHub push / Artifactory event hits webhook URL
- _Steps:_
  1. 1. External system POSTs raw JSON to /api/BuildSystemJob/WebhookJobTrigger -- NO Authorization header
  2. 2. BackendHelper.GetParameters() reads body+query into a parameters dict, body becomes parameters['payload']
  3. 3. Extracts jobId + branch from parameters; throws 400 if jobId missing
  4. 4. Generates orbitGUID, calls TriggerBuild (same path as authenticated /Trigger)
  5. 5. Returns {JobUrl, orbitGUID}
- _Outputs:_ Same as cross-build trigger.
- _Failure modes:_
  - BadRequest if jobId missing
  - Server status not ready -> 400
  - login is hard-coded to 'upstream-process' in Jenkins

### Key files in radar-backend

- `c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Controllers/BuildController.cs` - 30+ build-lifecycle endpoints incl. BuildRecord create/read, BuildStep, BuildMilestone, BuildResult, BuildLog, Node, ArtifactoryUrl, AvScanStatus, UpdateWhitelistStatus, AntivirusDatVer, Note, CleanUp, SetS3Copied, RetainBuildPermanently, RescheduleAvScan, GetBuildsForComponent, GetBuildsForComponentVersion (last two AllowEveryone), BuildSearchByType, GetBuildByGuid, ConsoleLog (proxy through Jenkins reverse-proxy) (`119-219 BuildRecord POST (locked block, builds number), 230-234 BuildStep, 258-374 BuildMilestone (validator+action chain), 409-418 BuildResult, 486-490 BuildLog, 660-681 BuildSearchByType, 760-793 AvScanStatus (domain-driven enum), 799-809 Node, 833-849 GetBuildsForComponent [AllowEveryone], 898-930 ConsoleLog (Jenkins proxy), 994-1246 Create (alternate create flow with caller-supplied build #)`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Controllers/BomController.cs` - BOM CRUD: Bom create/read, CodeExport (SCM), EcmDependency, OrbitDependency, ArtifactoryDependency, EcmMockMasterRecord, SymbolTransaction, LockBom, ExternalBom, BuildDependencyGraph, BuildDependencyTable (`61-78 Bom POST (one-per-build), 133-192 CodeExport (creates SourceCode + CodeExport, requires unlocked BOM and registered GithubInstance), 275-289 LockBom, 368-391 ArtifactoryDependency`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Controllers/BuildSystemJobController.cs` - Job CRUD + Trigger endpoints (`425-442 /Trigger (AllowEveryone, JWT but auth-bypassed), 491-520 /WebhookJobTrigger (AllowEveryone, no JWT at all -- THE webhook entry point), 529-580 TriggerBuild internal (server-ready check, login fallback to 'upstream-process')`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Controllers/TestController.cs` - Test record + suite + case CRUD (`37-96 TestRecord POST (validates Platform/Architecture/Result enums, saves nested suites+cases atomically), 108-119 TestRecordResult, 130-145 TestCaseResult`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Controllers/CodeCoverageController.cs` - Coverage results POST/GET (`42-52 CodeCoverageResults POST (Bullseye etc.)`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Controllers/CoverityController.cs` - Coverity results + nested DefectsList (no separate Defect endpoint exists) (`47-88 CoverityResults POST -- duplicate-check by (BuildRecordID, BuildTarget)`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Controllers/ProtexController.cs` - Protex license-scan results (`40-44 ProtexResults POST`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Controllers/VerDirController.cs` - VerDir verification scan results with per-file failure list (`35-58 VerDirResults POST (one-per-build, FailureCount and FailureList must agree)`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Controllers/QwietAIController.cs` - QwietAI (ShiftLeft) scan record (`29 Scan POST`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Controllers/BuildSigningController.cs` - Build signing event per file -- uses class-level [AuthorizationFilter] (not [Authorize]) (`18-22 Auth quirk, 33-55 Create POST`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Controllers/ArtifactsController.cs` - Per-file Path+CheckSum registry consumed by AVScan -- pure metadata (`39-45 Artifacts POST`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Attributes/AllowEveryone.cs` - Marker attribute that skips per-product auth (`1-8`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Attributes/ProductAction.cs` - Per-method filter that extracts ProductId from request and checks user's ProductGroup membership against the required permission (`16-58 OnActionExecuting -- IsAlreadyAuthorized check, GetProductIdByProductActionType, GetPermission, GetProductGroupsByPermission, returns ForbidResult if no match`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Filters/AuthorizationFilter.cs` - Class-level alternative used by BuildSigningController -- ROOT group bypass, group-permission check (`20-62 -- POST-only, ROOT bypass at 28, falls through to ProductAction if IsProductActionAttributeApplied`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Filters/DuplicateFilter.cs` - Converts SQL unique-constraint violations (2601/2627) to ConflictException -- used on BuildController.BuildRecord POST with key 'guid' so duplicate orbitGUID inserts cleanly conflict (`20-42`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Libraries/impl/BackendHelper.cs` - GetParameters() implementation -- the magic that lets WebhookJobTrigger accept arbitrary JSON bodies (`342-362 reads query+body, body verbatim becomes parameters['payload']`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Program.cs` - Startup + auth pipeline (`72-100 JWT setup (JWT_SECRET env var, issuer='radar', validates lifetime), 175-178 middleware order: UseAuthentication -> UseAuthorization -> HttpRequestSummaryMiddleware -> ExceptionHandlingMiddleware`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/IssueToken/Program.cs` - CLI that mints the 10-year non-expiring service-account JWT used as orbit_radar_cred (`Per CLAUDE.md: dotnet run IssueToken -- --user <id> --name <username> --uid <unique>; calls TokenService.GetToken with isServiceAccount=true`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/pipeline-common/vars/global.groovy` - CANONICAL map of every Radar URL pipeline-common knows about (radarUrl property at line 85-127). RADAR_API env var = base URL. (`85-127 -- 32 named routes: BuildRecord, AddBuildResult, AddBuildStepData, AddBuildSigning, AddBuildLog, AddProtexResult, AddSymbolTransaction, AddShiftLeftScanDetails, AntiVirusDatVer (note 'bom/' prefix), ArtifactoryDependency, Artifacts, AVScanStatus, BuildSearch, BuildSearchByType, CodeCoverageResults, CodeExport, EcmDependency, ECMMockedRecordID, GetArtifactoryInstanceByName, GetBOMRecord, GetBuildByGuid, GetBuildRecord, GetGithubInstances, GetJobId, GetProductByShortName, GetSignType, GetSigningCertificate, GetSigningService, GetSigningConfiguration, InitBOM, LockBOM, nodeRecord, OrbitDependency, ProxySettings, SetArtifactoryUrl, triggerOrbitBuild, UpdateBuildMilestone, SetNote`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/pipeline-common/vars/radar.groovy` - The Jenkins side of the contract -- 30+ helpers wrapping Radar HTTP calls (`11-95 call() builds and POSTs /Build/BuildRecord -- THE create call, sets orbit.buildRecordId, also triggers bom.initBOM(); 110-122 updateBuildResultInRadar; 139-152 updateBuildMileStoneInRadar; 171-185 setArtifactoryUrlInRadar; 222-234 markBuildStep; 280-300 buildSearch; 396-412 uploadShiftLeftScanDetails; 420-439 createNodeRecord; 447-458 updateAvScanFlag (node-level); 494-507 getBuildSystemJobId; 523-583 triggerOrbitBuild (with optional wait+poll loop); 595-619 setBullseyeResults; 644-655 addBuildSigningInRadar; 676-694 addBuildLog; 708-721 createArtifactoryDependency; 740-751 postArtifacts; 763-774 getBuildRecordByGUID; 785-795 getArtifactoryInstanceByName; 831-867 setProtexResults; 876-887 getProductByShortName; 981-992 setNote`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/pipeline-common/vars/bom.groovy` - The BOM-write side of the contract -- thin wrappers around /Bom/* endpoints (`4-18 initBOM; 43-67 scmBOM (CodeExport); 89-108 eCMBOM; 121-133 orbitBOM; 148-159 avDatVersion (NOTE: posts to bom/AntiVirusDatVer but controller is BuildController); 175-186 ecmMockedRecordID; 195+ lockBOM`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/pipeline-common/vars/request.groovy` - HTTP plumbing -- all Radar calls go through here (`39-116 call() -- uses Jenkins withCredentials(usernamePassword(credentialsId=options.token, passwordVariable='REQUEST_TOKEN')) and shells out to pypeline.executeOnNode/executeOnJenkinsServer with the 'http' command (the orbit-pypeline CLI bridge). Retry 3x with 3-minute timeout. master:true runs on Jenkins controller node.`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/pipeline-common/src/com/mcafee/orbit/Credentials/CredentialStore.groovy` - Names the single Radar credential constant (`33 CREDENTIAL_FOR_RADAR_TOKEN_AUTHENTICATION = 'orbit_radar_cred'`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/pipeline-common/vars/pypeline.groovy` - Injects RADAR_TOKEN env var (= orbit_radar_cred password) into the http bridge process (`27-29, 78-80, 133-135, 203 -- withCredentials credentialsId=CredentialStore.CREDENTIAL_FOR_RADAR_TOKEN_AUTHENTICATION, passwordVariable='RADAR_TOKEN'`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/pipeline-common/vars/antivirus.groovy` - AV scan + Radar updates (`90-112 scanWorkspace -- on failure radar.updateBuildMileStoneInRadar 'BUILD IS A THROW-AWAY'; 168-197 positiveResult -- radar.updateAvScanFlag(nodeID, 'Positive') + 'BUILD IS A THROW-AWAY' milestone, Jenkins.instance.doExit`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/pipeline-common/vars/artifacts.groovy` - Artifactory upload + Radar metadata writes (`44-142 upload -- calls setArtifactoryUrlInRadar() once then radar.postArtifacts(checksums) after Artifactory.upload; 540-546 setArtifactoryUrlInRadar() -- guarded by ArtifactoryState.isUrlSetInRadar boolean`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/pipeline-common/vars/orbit.groovy` - buildRecordId/buildNumber storage singleton + orbit.triggerBuild helper (`26-59 triggerBuild -- getBuildSystemJobId then triggerOrbitBuild; 65-105 Store class -- buildRecordId set ONCE, throws if mutated`)

### Open questions / things to verify

- How does pipeline-common publish TestRecord rows in practice? radar.groovy has NO postTestResults helper that hits /Test/TestRecord. testing.groovy contains no /Test/* POST. The endpoint exists and is fully wired, but the canonical caller seems to be radar-uploader (external) or a downstream system, not vars/. Worth grepping pdsValidation and radar-uploader.
- Route ambiguity: bom.groovy:148 posts AvDatVersion to 'bom/AntiVirusDatVer' (per global.groovy:95), but the C# controller method AntivirusDatVer is on BuildController at /api/Build/AntivirusDatVer. Either there is a BomController.AntiVirusDatVer endpoint not visible in my grep, or pipeline-common is calling a non-existent path that 404s silently. Worth checking BomController.cs for an extra method I missed and confirming with a live request.
- There is NO dedicated 'Defect' endpoint -- defects are folded into Coverity's DefectsList. Confirm there's no separate /api/Defect/* surface (the CLAUDE.md prompt mentions Defect POST; based on a full controllers grep, no such controller exists).
- AVScan job submission to AWS Batch (AvScanService.TriggerScan invoked by /Build/RescheduleAvScan) -- does the Batch worker itself POST back to /Build/AvScanStatus with a token? Need to inspect AvScanService implementation and the Batch job definition.
- The single shared 'orbit_radar_cred' is 10-year non-expiring per CLAUDE.md. Is rotation automated? IssueToken supports it but the rotation cadence and rollover process is not documented in either repo.
- BuildSigningController uses [AuthorizationFilter] at class level INSTEAD of [Authorize] + [AllowEveryone] like everything else. The implication: ROOT group members can post signings unconditionally; everyone else must pass per-method [ProductAction] AND group-permission check. Why is signing special? Worth confirming with the Radar team.
- What does Type='Default' actually mean for build numbering vs 'Build'? The C# code treats them as the same path in BuildController.BuildRecord (lines 130-143), but the CreateBuildRecordModel handling at line 1058-1062 differs subtly (Default sets PackageNumber=null without generating). Worth a focused test.
- Does /Bom/ArtifactoryDependency enforce the BOM-locked check? BomController.cs:368-391 does NOT call IsBomLocked, unlike the other /Bom/* writes. Either an oversight or intentional. Worth confirming behavior.
- WebhookJobTrigger generates orbitGUID server-side -- but the seed value is not returned visibly to the webhook caller's source system (GitHub doesn't read the response). How is the relationship preserved? Probably purely via the resulting BuildRecord which gets the GUID. Confirm by reading orbit-provisioner / GitHub webhook integration code.
- radar.groovy:403 references env.BUILD_RECORD_ID (different from orbit.buildRecordId()) -- which is canonical? Likely a vestigial path.

---

## Promotion / Milestones / Build Lifecycle Stages

### Summary

Radar has no entity literally called "Promotion" or "Stage" — the Orbit promotion model is built entirely around **Milestones**. A `BuildMilestone` is a named state (e.g. BUILD KICKED OFF, BUILD PASSED, RTQA, RTW, BUILD ABORTED) with a numeric `BuildMilestoneLevel` (linear-ordering, no-going-back unless `CanRepeatMilestoneLevel` matches) and an orthogonal `PromotionState` (used as a threshold to gate which validators run and which side-effect actions fire). A `BuildRecord` carries a single `BuildMilestone` FK at any time (the "current" state) and a one-to-many `BuildMilestonesRecord` audit trail of every transition. Promotion happens through one synchronous endpoint — `POST /api/Build/BuildMilestone` — which: (1) runs a config-driven **validator chain** (`Radar.MileStoneChangeValidation` in appsettings: `priority,className,buildSystemTag:...`) keyed by next promotion state, (2) writes the BuildMilestonesRecord and updates BuildRecord.BuildMilestone in one SaveChanges, (3) updates the mocked ECM record, (4) runs a config-driven **action chain** (`Radar.MileStoneChangeAction`) including `SetRetainPermanentlyFlag`, `TriggerJob` (downstream Jenkins via JobTriggerConfig table → reverse proxy), `TagGithub`, `Notify` (Liquid email to subscribers), `TriggerAvScan` (AWS Batch). There is **no demote/rollback endpoint** anywhere — once moved forward, the only way to "redo" a level is via `CanRepeatMilestoneLevel`. There is also **no human approval gate / RBAC sign-off** beyond the standard `[ProductAction]` per-product authorization on the endpoint plus the `ValidateUserGroup` validator (registered but not in the default validation chain in appsettings.json — gates RTQA-and-above by `Radar.UserPermissionGroups`).

### Entities

**BuildMilestone** (`RadarBackend/Models/Entities/BuildMilestone.cs:9-40`)
- _Purpose:_ A named state in the promotion ladder (e.g. BUILD KICKED OFF, BUILD PASSED, RTQA, RTW, BUILD ABORTED). Defines ordering via BuildMilestoneLevel and gating threshold via PromotionState.
- _Fields:_ `BuildMilestoneId (PK, identity)`, `BuildMilestoneName (nvarchar 500)`, `BuildMilestoneLevel (int — linear progression order, higher = further along)`, `PromotionState (int — orthogonal threshold used to decide which validators/actions fire; e.g. 0/20/21/90/100/420)`, `Searchable (int 0/1)`, `Active (int 0/1 — filtered out when 0)`, `CanRepeatMilestoneLevel (int? — allows going BACK to this level from a higher level; e.g. allows BUILD ABORTED at level 10 to be re-set)`
- _FKs:_ `BuildRecord.BuildMilestone -> BuildMilestoneId (current state)`, `BuildMilestonesRecord.PreviousBuildMilestoneId / NewBuildMilestoneId`, `JobTriggerConfig.BuildMilestoneId (which milestone triggers this downstream job)`
- _Enums/statuses:_
  - Known names found in code/config/migrations: 'BUILD PASSED' (used as default in BuildController.BuildSearchByType line 662 + BuildController.BuildRecord line 177), 'BUILD ABORTED' (seeded in 20260514104619_BuildMilestoneAborted.cs, Level=10, PromotionState=0, Active=1). All other historical milestones (BUILD KICKED OFF, BUILD IN-PROGRESS, BUILD FAILED, RTQA, RTW, RTRC, etc.) are inferred from the SQL view filter 'BuildMilestoneName NOT LIKE %FAILED AND NOT LIKE %IN-PROGRESS AND PromotionState >= 20' in V_BuildMilestonesWithComponentIdInfo.sql:27,30 — meaning naming convention uses 'FAILED' / 'IN-PROGRESS' suffixes and 'searchable' milestones cluster above PromotionState 20.
- _Lifecycle:_ Seeded externally (legacy DB import, NOT via EF migration — only BUILD ABORTED is added by an EF migration). Active=0 hides from selection. New milestones added by direct INSERT in a migration following the BuildMilestoneAborted.cs pattern.

**BuildMilestonesRecord** (`RadarBackend/Models/Entities/BuildMilestonesRecord.cs:9-48`)
- _Purpose:_ Append-only audit trail of every milestone transition for a build (previous -> new, user, comment, timestamp). One BuildRecord has many of these; the latest defines current state but the FK on BuildRecord.BuildMilestone is also updated.
- _Fields:_ `BuildMilestonesRecordId (PK)`, `BuildRecordId (FK)`, `PreviousBuildMilestoneId`, `NewBuildMilestoneId`, `Username (50)`, `Comment (text)`, `Timestamp (string 50 — formatted via backendHelper.GetTimestamp)`, `CreatedOn (datetime UTC)`
- _FKs:_ `BuildRecordId -> BuildRecords.BuildRecordID`, `PreviousBuildMilestoneId / NewBuildMilestoneId -> BuildMilestones.BuildMilestoneId`
- _Lifecycle:_ Created on every successful POST /api/Build/BuildMilestone call. Never updated, never deleted. Indexes: IX_BuildMilestoneRecord_BuildRecordId, IX_BuildMilestonesRecord_CreatedOn.

**BuildMilestonesAction** (`RadarBackend/Models/Entities/BuildMilestonesAction.cs:9-37`)
- _Purpose:_ Result of executing one action (TriggerJob, TagGithub, Notify, etc.) during a milestone transition. Many per BuildMilestonesRecord. Carries Info/Warning/Error type and message — surfaced back to the caller as part of the milestone history.
- _Fields:_ `Id (PK)`, `BuildMilestonesRecordId (FK)`, `BuildRecordId (FK, optional — set when an action triggered against a related build, e.g. dependency retention)`, `Name (100 — e.g. 'TriggerJob', 'Notify')`, `Type (10 — 'Info', 'Warning', 'Error')`, `Message (text)`, `Timestamp (datetime)`
- _FKs:_ `BuildMilestonesRecordId -> BuildMilestonesRecord.BuildMilestonesRecordId`, `BuildRecordId -> BuildRecords.BuildRecordID (nullable)`
- _Lifecycle:_ Inserted by BuildService.AddActionsToBuildMilestone after each action.Execute() returns. Never updated/deleted.

**MilestoneActionConfig** (`RadarBackend/Models/Entities/MilestoneActionConfig.cs:9-44`)
- _Purpose:_ Database-backed catalog of available actions: human-readable Name/Description + reflective ClassInfo string used to instantiate the action class, plus MinPromotionState threshold that gates whether this action runs.
- _Fields:_ `Id (PK)`, `Name (30, unique — UC_MilestoneAction_Name)`, `Description (100)`, `ClassInfo (100 — short class name resolved via 'RadarBackend.Actions.impl.' + ClassInfo by ActionFactory)`, `MinPromotionState (int — action runs when target milestone's PromotionState >= this)`, `CreatedBy / UpdatedBy (User FKs)`, `CreatedOn / UpdatedOn`
- _FKs:_ `CreatedBy / UpdatedBy -> Users.Id`
- _Lifecycle:_ Seeded externally (legacy import). NO EF migration seeds rows here. Read by BuildService.GetMilestoneActionConfigs(promotionState) at promotion time. Note: there is NO controller to CRUD MilestoneActionConfig — it's edited directly in the DB.

**JobTriggerConfig** (`RadarBackend/Models/Entities/JobTriggerConfig.cs:9-47`)
- _Purpose:_ Links a (Component, BuildMilestone) pair to a downstream Jenkins job. When the TriggerJob action runs and the target milestone matches BuildMilestoneId for that component, this row's BuildSystemJob is triggered with the configured JobTriggerParameters (literal or reflected from Build/Component/ComponentConfig/Product).
- _Fields:_ `Id (PK)`, `Name (100)`, `BuildMilestoneId (FK — the milestone that triggers this)`, `ComponentId (FK, nullable)`, `ComponentConfigId (FK)`, `BuildSystemJobId (FK — the Jenkins job to fire)`, `Branch (512, nullable — fed into Jenkins path; required for multi-branch pipelines)`
- _FKs:_ `BuildMilestoneId -> BuildMilestones.BuildMilestoneId`, `ComponentId -> Components.ComponentID`, `ComponentConfigId -> ComponentConfig.Id`, `BuildSystemJobId -> BuildSystemJobs.Id`
- _Lifecycle:_ CRUD via JobTriggerConfigController — Create (POST /api/JobTriggerConfig/JobTriggerConfig), Edit (POST /api/JobTriggerConfig/EditJobTriggerConfig), Delete. Read at TriggerJob.Execute time, filtered by ComponentId.

**BuildRecord (relevant fields only)** (`RadarBackend/Models/Entities/BuildRecord.cs:9-80`)
- _Purpose:_ The build itself. Holds the CURRENT milestone as a FK, plus several denormalized status fields that act as mini state machines orthogonal to BuildMilestone.
- _Fields:_ `BuildRecordId (PK)`, `BuildMilestone (int FK -> BuildMilestones.BuildMilestoneId — current state)`, `AvScanStatus (string — gated by AVScanStatusMilestoneValidator)`, `WhitelistingStatus (int? FK to WhitelistingStatus — independent state machine with NextMaxPromotionState gating)`, `RetainPermanently (int? — 0/1, set by SetRetainPermanentlyFlag action; also cascades to orbit-dependencies)`, `CleanUpComplete (int? — gates CleanedUpRecordValidator: cleaned-up builds cannot be promoted)`, `BuildResult (string — populated via POST /api/Build/BuildResult)`, `Type ('Build' | 'Package' | 'BuildAndPackage' | 'Default')`
- _FKs:_ `BuildMilestone -> BuildMilestones (BuildMilestoneNavigation)`, `WhitelistingStatus -> WhitelistingStatus`, `ProductId, ComponentId`
- _Lifecycle:_ Created by POST /api/Build/BuildRecord or POST /api/Build/Create (with full milestone history). Mutated by POST /api/Build/BuildMilestone (advances state) and several status-update endpoints. Never deleted; CleanUp flag is the soft-delete equivalent.

### Endpoints

| Method | Path | Purpose | Auth | Callers | Prerequisites |
|---|---|---|---|---|---|
| GET | `/api/Build/BuildMilestone` | List all active build milestones, optionally filtered by minimum PromotionState. Used by UI to populate the milestone-progression dropdown and by callers that need the full milestone catalog. | [Authorize] - any logged-in user | radar-client UI; release validation tooling that needs to translate milestone names <-> IDs | - |
| POST | `/api/Build/BuildMilestone` | **THE promotion endpoint**. Advances a build to a new milestone, running the full validator + action chain. Returns the build's complete milestone history including the new transition + all action responses. | [Authorize] + [ProductAction(BuildRecordIdInModel, 'BuildRecordID')] — must be in a product group with the inferred permission for the build's product | orbit-pypeline via `orbit radar milestone` -> `orbit http`; radar-client UI 'Promote' button; manual curl for release sign-off | GET /api/Build/BuildRecord (to confirm build exists / fetch current milestone); GET /api/Build/BuildMilestoneProgressions (to know what milestones are valid next steps) |
| GET | `/api/Build/BuildMilestoneHistory` | Get the full timeline of milestone transitions + per-action responses for a single build. Read-only. | [Authorize] | radar-client UI build detail page; validate-release skill for confirming promotion happened | - |
| GET | `/api/Build/BuildMilestoneProgressions` | Returns the milestones a specific build is ALLOWED to progress to next, with each entry's associated MilestoneActionConfigs (so UI can warn the user what will happen). Filters by BuildMilestoneLevel >= current OR CanRepeatMilestoneLevel match, plus Active=1. | [Authorize] | radar-client UI to populate the next-milestone dropdown for a specific build | - |
| GET | `/api/Build/GetLatestPromotedBuilds` | Find builds that crossed a given PromotionState threshold in the last N minutes. Used by polling consumers (CDA, signing). | [Authorize] | CDA-style consumers that periodically ask 'what crossed RTW in the last hour?' | - |
| GET | `/api/Build/GetLatestBuildMilestones` | All milestone transitions in the last N minutes. Like above but transition-centric instead of build-centric. | [Authorize] | monitoring/dashboards | - |
| GET | `/api/Build/GetBuildMilestones` | Get the milestones SEEN for a given component+version (via V_BuildMilestonesWithComponentIdInfo view filtered to PromotionState >= 20 and excluding FAILED/IN-PROGRESS). | [Authorize] | radar-client UI 'Milestones reached' filter | - |
| POST | `/api/Build/RetainBuildPermanently` | Manually set RetainPermanently=1 on a build and recursively on all its Orbit dependencies. Returns each action's outcome. Throws RetainedWithErrorsException if any failed. | [Authorize] + [ProductAction(BuildRecordIdInModel, 'BuildRecordId')] | Manual retention; also the same code path runs as the SetRetainPermanentlyFlag action during automatic promotion | - |
| GET | `/api/JobTriggerConfig/Triggers?productId=N` | List all (milestone -> downstream Jenkins job) trigger configs for a product, plus available parameter configs. This is the data backing the TriggerJob action. | [Authorize] | radar-client UI 'Job Triggers' admin page | - |
| POST | `/api/JobTriggerConfig/JobTriggerConfig` | Create a new milestone->Jenkins-job trigger binding for a component. | [Authorize] + [ProductAction(BuildSystemJobIdInModel, 'TargetJobId')] | radar-client UI 'Add Trigger' modal | GET /api/JobTriggerConfig/GetJobBranches (for mb pipeline) — requires server status='ready'; GET /api/JobTriggerConfig/GetJobParameters — to discover what parameters the job accepts |
| POST | `/api/JobTriggerConfig/EditJobTriggerConfig` | Update an existing trigger config. | [Authorize] + [ProductAction(JobTriggerConfigIdInModel, 'Id')] | radar-client UI | - |
| POST | `/api/JobTriggerConfig/DeleteJobTriggerConfig` | Delete a trigger config. | [Authorize] + [ProductAction(JobTriggerConfigIdInModel, 'Id')] | radar-client UI | - |

#### Request / response shapes

`GET /api/Build/BuildMilestone`
- _Request:_ Query: minPromotionState?: int
- _Response:_ IEnumerable<BuildMilestoneDto> { BuildMileStoneId, BuildMilestoneName, BuildMileStoneLevel, PromotionState, Actions[]? }

`POST /api/Build/BuildMilestone`
- _Request:_ BuildMilestoneData { BuildRecordID: int (required), BuildMilestone: string name (required), Comment: string (required), TagGithub: bool, CustomTag?: string }
- _Response:_ IEnumerable<BuildMilestoneRecordDto> { BuildMilestonesRecordId, BuildRecordId, PreviousBuildMilestone, NewBuildMilestone, Username, Comment, Timestamp, Actions[] {Id, Name, Type ('Info'\|'Warning'\|'Error'), Message, Build?, Timestamp} }

`GET /api/Build/BuildMilestoneHistory`
- _Request:_ Query: buildRecordId: int (required)
- _Response:_ IEnumerable<BuildMilestoneRecordDto>

`GET /api/Build/BuildMilestoneProgressions`
- _Request:_ Query: buildRecordId: int (required)
- _Response:_ IEnumerable<BuildMilestoneDto> with Actions[] populated

`GET /api/Build/GetLatestPromotedBuilds`
- _Request:_ Query: minutes: int (required), promotionState: int = 0, type: string = 'Build'
- _Response:_ IEnumerable<BuildRecordWithComponentAndMilestoneDto>

`GET /api/Build/GetLatestBuildMilestones`
- _Request:_ Query: minutes: int (required), type: string = 'Build'
- _Response:_ IEnumerable<BuildRecordWithComponentAndMilestoneDto>

`GET /api/Build/GetBuildMilestones`
- _Request:_ Query: componentName, componentVersion
- _Response:_ IEnumerable<BuildMilestoneDto>

`POST /api/Build/RetainBuildPermanently`
- _Request:_ ActionByBuildRecordId { BuildRecordId: int }
- _Response:_ IEnumerable<BuildMilestoneActionDto>

`GET /api/JobTriggerConfig/Triggers?productId=N`
- _Request:_ Query: productId: int
- _Response:_ TriggersDto { Triggers: TriggerDto[], Configs: string[] }

`POST /api/JobTriggerConfig/JobTriggerConfig`
- _Request:_ CreateTriggerModel { Name, BuildMilestoneId, ComponentId/ConfigId, TargetJobId, TargetBranch?, parameters[] }
- _Response:_ TriggerDto

`POST /api/JobTriggerConfig/EditJobTriggerConfig`
- _Request:_ EditTriggerModel
- _Response:_ TriggerDto

`POST /api/JobTriggerConfig/DeleteJobTriggerConfig`
- _Request:_ DeleteByIdModel { Id }
- _Response:_ 204

### Flows (multi-step operations)

**Build Promotion (the milestone-advance flow)**
- _Trigger:_ POST /api/Build/BuildMilestone (called by orbit-pypeline at the end of a successful build stage, or manually by an operator)
- _Steps:_
  1. BuildController.BuildMilestone(BuildMilestoneData) — RadarBackend/Controllers/BuildController.cs:258-375
  2. Resolve current BuildRecord; resolve new BuildMilestone by name -> id (throws NotFound if name unknown) — line 260-267
  3. Compute nextPromotionState = buildService.GetBuildMilestonePromotionState(newBuildMileStoneId) — line 270
  4. **Run validator chain** — parse Radar.MileStoneChangeValidation config 'priority,className,buildSystemTag~tag2:priority,...' (default in appsettings.json:58: '0,CleanedUpRecordValidator,orbit:0,MilestoneProgressionValidator,orbit:100,AvScanStatusMilestoneValidator,orbit'). For each entry: if BoM.BuildSystem matches the tag list AND nextPromotionState >= validation's priority, instantiate via ValidatorFactory.CreateValidator(className) which resolves DI via 'RadarBackend.Validators.impl.<className>' (RadarBackend/Validators/impl/ValidatorFactory.cs:9-22). Run Validate(ValidatorModel) — if it returns non-empty string, throw BadRequestException — promotion aborts BEFORE any state change. — lines 279-302
  5. Built-in validators wired up (in DI Dependencies.cs:163-165): CleanedUpRecordValidator (blocks if CleanUpComplete=1, RadarBackend/Validators/impl/CleanedUpRecordValidator.cs:7-13), MilestoneProgressionValidator (blocks unless newLevel >= currentLevel OR currentMilestone.CanRepeatMilestoneLevel == newLevel — RadarBackend/Services/impl/BuildService.cs:224-236 + RadarBackend/Validators/impl/MilestoneProgressionValidator.cs:6-18), AvScanStatusMilestoneValidator (blocks if BuildArtifactArtifactory != null AND AV scan not successful, RadarBackend/Validators/impl/AVScanStatusMilestoneValidator.cs:13-21), ValidateUserGroup (NOT in default chain — only registered; blocks if BuildRecord.CreatedBy is not in a Radar.UserPermissionGroups group, RadarBackend/Validators/impl/ValidateUserGroup.cs:14-32)
  6. **Persist transition** — new BuildMilestonesRecord {BuildRecordId, PreviousBuildMilestoneId, NewBuildMilestoneId, Username, Comment, Timestamp, CreatedOn}; CALL buildService.CreateBuildMilestone -> buildRepository.CreateBuildMilestone (RadarBackend/Repositories/impl/BuildRepository.cs:132-142): INSERT BuildMilestonesRecord + UPDATE BuildRecord.BuildMilestone = newId in same SaveChanges. — lines 305-316
  7. **ECM mirror** — Look up Ecm 'master record IDs' for the build (CMDB-mocked records). For each, call buildService.UpdateEcmBuildMilestone -> ecmApiHelper.UpdateEcmBuildMilestone(ecmId, newMilestoneName, comment) — POST to Ecm.ApiUrl. Best-effort. — lines 318-335
  8. **Build ActionModel** — fetches BuildRecord/Product/Component/Config; populates {ArtifactoryURL, AvScanStatus, BuildMilestoneId/Name, BuildNumber (with package suffix), ComponentId/Name/Version, CustomTag, ProductId/Name, TagGithub, Username, WhitelistingStatus} — lines 343-361
  9. **Run action chain** — actionConfigs = buildService.GetMilestoneActionConfigs(promotionState) — loads MilestoneActionConfig rows where MinPromotionState <= target's PromotionState. For each: actionFactory.CreateAction(actionConfig.ClassInfo) resolves DI via 'RadarBackend.Actions.impl.<ClassInfo>' (RadarBackend/Actions/impl/ActionFactory.cs:9-22). action.Execute(actionModel) returns IEnumerable<BuildMilestonesAction>. buildService.AddActionsToBuildMilestone(recordId, responses) persists them. — lines 362-373. Note: action errors do NOT roll back the milestone — they are recorded as Type='Error' rows and surfaced in the response.
  10. **Built-in actions (DI Dependencies.cs:152-156, appsettings Radar.MileStoneChangeAction='420,SetRetainPermanentlyFlag,orbit:20,TriggerJob,orbit:90,TagGithub,orbit:21,Notify,orbit:20,TriggerAvScan,orbit')**: SetRetainPermanentlyFlag (cascades to orbit-dependencies, RadarBackend/Actions/impl/SetRetainPermanentlyFlag.cs:7-26 + BuildService.cs:1002-1022), TriggerJob (looks up JobTriggerConfigs for this component, filters where BuildMilestoneId==current target, builds parameters via reflection on BuildRecord/Component/ComponentConfig/Product, calls jenkinsService.TriggerBuild via reverse proxy — guarded by server status=='ready', RadarBackend/Actions/impl/TriggerJob.cs:23-167), TagGithub (gated by Integrations.TagGithubStatus=='on' AND model.TagGithub==true; auto-names tag '{Product}_{Component}_v{Version}_b{BuildNumber}' if no CustomTag; tags every CodeExport git ref, RadarBackend/Actions/impl/TagGithub.cs:17-65), Notify (sends Liquid-templated email 'Milestone Change' (EmailTemplates/MilestoneChange.liquid) to product subscribers, RadarBackend/Actions/impl/Notify.cs:11-15 + NotificationService.cs:22-51), TriggerAvScan (skips if AvScanStatus in {Successful,Submitted,In Progress} or ArtifactoryURL is empty; calls avScanService.TriggerScan which submits to AWS Batch, RadarBackend/Actions/impl/TriggerAvScan.cs:12-36)
  11. Return buildService.GetBuildMilestoneHistory(buildRecordId) — full timeline including this new record + all action responses
- _Outputs:_ (1) New BuildMilestonesRecord row, (2) BuildRecord.BuildMilestone updated, (3) BuildMilestonesAction rows for each action's responses, (4) ECM mock record updated, (5) Side-effects: Jenkins downstream job triggered, GitHub tag created, AWS Batch AV scan submitted, SMTP email sent, RetainPermanently flag cascaded to dependencies
- _Failure modes:_
  - Validator returns non-empty string -> BadRequestException, ZERO state change
  - Unknown milestone name -> NotFoundException('milestone', name)
  - Build not found -> BuildNotFoundException
  - [ProductAction] filter blocks if user not in product-group -> 403 Forbid
  - Action throws -> caught by individual action's try/catch -> recorded as Type='Error' BuildMilestonesAction row, but milestone IS NOT rolled back (the Action.Execute contract is that all errors return as response rows, not exceptions)
  - TriggerJob blocks if server status != 'ready' — common cause: server provisioned/destroyed mid-build
  - ECM update is best-effort — failures only logged, not surfaced
  - **No transaction wraps validator/persist/ECM/action steps** — if the app crashes mid-action chain, the milestone is advanced and only partial actions recorded

**Build Promotion attempted on a previous level (re-promotion check)**
- _Trigger:_ POST /api/Build/BuildMilestone with a newMilestone whose Level is LOWER than current
- _Steps:_
  1. MilestoneProgressionValidator runs (default chain, priority 0 — always fires)
  2. Checks: newLevel >= currentLevel || currentMilestone.CanRepeatMilestoneLevel == newLevel
  3. If neither -> returns 'You cannot progress from milestone X to milestone Y.' -> BadRequestException
- _Outputs:_ Blocked. No state change.
- _Failure modes:_
  - This is the ONLY 'rollback' mechanism: a milestone with CanRepeatMilestoneLevel=N allows builds at higher levels to step back to level N. BUILD ABORTED is configured this way (CanRepeatMilestoneLevel=1, BuildMilestoneAborted.cs:17 — meaning any build at level>=1 can be aborted).

**Permanent Retention (manual entry point + automatic action)**
- _Trigger:_ POST /api/Build/RetainBuildPermanently (manual) OR SetRetainPermanentlyFlag action fired during promotion to a milestone whose PromotionState >= 420
- _Steps:_
  1. Manual entry: BuildController.RetainBuildPermanently(ActionByBuildRecordId) — RadarBackend/Controllers/BuildController.cs:455-475
  2. Calls buildService.SetRetainPermanentlyFlag(buildRecordId, isDependency=false) — BuildService.cs:1002-1022
  3. Recurses into orbit dependencies (bomRepository.GetOrbitDependenciesByBuildId): for each dependency with RetainPermanently != 1, recursively call SetRetainPermanentlyFlag(dependency.BuildRecordId, true)
  4. If any recursive call returns Type='Error', short-circuits with errors
  5. Finally sets RetainPermanently=1 on the main BuildRecord
  6. Returns list of FlatBuildMilestoneAction — surfaced as BuildMilestoneActionDto[]. If Type='Error' anywhere -> RetainedWithErrorsException.
- _Outputs:_ RetainPermanently=1 on the build and all its (recursive) orbit dependencies. BuildMilestonesAction rows recording the operation.
- _Failure modes:_
  - Build not found -> BuildNotFoundException
  - Dependency tree errors propagate as 'Errors' type
  - If called during promotion, errors do NOT block the promotion — they're just recorded

**Downstream Jenkins job trigger via JobTriggerConfig**
- _Trigger:_ TriggerJob action executes during a promotion (when a JobTriggerConfig row exists with matching ComponentId AND BuildMilestoneId==target)
- _Steps:_
  1. TriggerJob.Execute(ActionModel) — RadarBackend/Actions/impl/TriggerJob.cs:23-44
  2. jobTriggerConfigService.getJobTriggerConfigsByComponentId(componentId) — fetch all configs for this component
  3. For each config: if config.BuildMilestoneId == model.BuildMilestoneId, proceed (otherwise skip silently — line 48)
  4. Look up BuildSystemJob via buildSystemJobService.GetFlatJob(config.BuildSystemJobId)
  5. Check productService.GetServerStatus(productId) — must be 'ready' (otherwise return Error)
  6. Build Jenkins job path: {Product.ProductShortName_with_underscores}/{Config.ShortName}/{Job.Name}/{Branch?}
  7. For each JobTriggerParameter, resolve value: Literal (use directly), BuildReflection (GetValueFromObject(BuildRecord, columnName)), ComponentReflection, ComponentConfigReflection, ProductReflection. Unknown type or empty resolved value -> SendFailureEmail + Error response.
  8. Call jenkinsService.TriggerBuild(productShortName, OrbitServiceAccountName, jobPath, parameters) — uses Integrations.JenkinsReverseProxy raw HTTP
  9. On exception: SendFailureEmail (Notify with 'Trigger Job Failure' template) + Error response
- _Outputs:_ Downstream Jenkins job queued. BuildMilestonesAction row with status. On failure, additional email sent.
- _Failure modes:_
  - Server not provisioned (status='none') -> error
  - Server not ready (status!='ready') -> error
  - Unknown JobParameter type -> error + email
  - Parameter resolves to empty -> error + email
  - Jenkins HTTP failure -> error + email
  - Fire-and-forget — no polling for downstream build result

### Key files in radar-backend

- `RadarBackend/Controllers/BuildController.cs` - Promotion endpoint owner — owns ALL milestone-related routes (no separate PromotionController exists) (`lines 241-403: BuildMilestone GET+POST, BuildMilestoneHistory, BuildMilestoneProgressions, RetainBuildPermanently (line 455-475), GetLatestPromotedBuilds (line 580-587), GetLatestBuildMilestones, GetBuildMilestones. The POST /BuildMilestone at lines 252-375 is the heart of the promotion model.`)
- `RadarBackend/Services/impl/BuildService.cs` - Promotion business logic (`lines 176-184 GetBuildMilestoneId, 206-214 GetBuildMilestonePromotionState, 224-236 CheckBuildMilestoneProgressionIsValid (the level rule), 379-382 CreateBuildMilestone, 469-471 GetActiveBuildMilestones, 479-491 GetBuildMilestoneHistory, 498-525 GetBuildMilestoneProgression (returns allowed next milestones with their action configs), 1002-1022 SetRetainPermanentlyFlag (recursive over orbit-deps), 1131-1134 AddActionsToBuildMilestone, 1245-1247 GetMilestoneActionConfigs`)
- `RadarBackend/Repositories/impl/BuildRepository.cs` - EF data access (`lines 132-142 CreateBuildMilestone (INSERT BuildMilestonesRecord + UPDATE BuildRecord.BuildMilestone in single SaveChanges, no explicit transaction), 164-170 GetActiveBuildMilestones, 177-218 GetBuildMilestoneHistory (complex join over BuildMilestonesRecord + Action + BuildRecord + Product + Component + Config), 225-228 GetBuildMilestoneById, 235-244 GetAllowedBuildMilestoneProgressions (joined with MilestoneActionConfigs gated by PromotionState)`)
- `RadarBackend/Actions/impl/` - Pluggable promotion-time actions. ActionFactory uses reflection on class short-name from MilestoneActionConfig.ClassInfo to resolve via DI (`ActionFactory.cs:9-22 (Type.GetType + serviceProvider.GetService), Notify.cs:11-15 (delegates to NotificationService), SetRetainPermanentlyFlag.cs:7-26, TagGithub.cs:17-65 (gated by Integrations.TagGithubStatus), TriggerAvScan.cs:12-36 (skips if scan already in flight), TriggerJob.cs:23-167 (the most complex — resolves Jenkins job + parameters)`)
- `RadarBackend/Validators/impl/` - Pluggable promotion-time validators. Same Factory pattern as Actions. (`ValidatorFactory.cs:9-22, CleanedUpRecordValidator.cs:7-13 (blocks promotion of cleaned-up builds), MilestoneProgressionValidator.cs:6-18 (the level rule), AVScanStatusMilestoneValidator.cs:13-21 (PromotionState 100+ requires AV success), ValidateUserGroup.cs:14-32 (RTQA gate — registered but NOT in default chain)`)
- `RadarBackend/Models/Entities/BuildMilestone.cs` - Entity for the milestone catalog (`line 17 BuildMilestoneLevel, 19 PromotionState, 25 CanRepeatMilestoneLevel (the backward-repeat exception)`)
- `RadarBackend/Models/Entities/BuildMilestonesRecord.cs` - Append-only audit trail entity (`lines 17-26: BuildRecordId + previous/new + Username + Comment + Timestamp`)
- `RadarBackend/Models/Entities/BuildMilestonesAction.cs` - Per-action outcome on a transition (`lines 19-28: Name + Type (Info/Warning/Error) + Message + Timestamp`)
- `RadarBackend/Models/Entities/MilestoneActionConfig.cs` - DB catalog of available actions with PromotionState gating (`lines 22-25: ClassInfo (the reflective hook) + MinPromotionState`)
- `RadarBackend/Models/Entities/JobTriggerConfig.cs` - Links a (Component, BuildMilestone) -> a Jenkins BuildSystemJob — the data behind TriggerJob action (`line 18 BuildMilestoneId, line 22 BuildSystemJobId`)
- `RadarBackend/Configuration/impl/RadarConfiguration.cs` - Config-driven chain definitions read at promotion time (`line 10 MileStoneChangeAction, line 11 MileStoneChangeValidation, line 17 UserPermissionGroups (RTQA-and-above gate)`)
- `RadarBackend/appsettings.json` - Default chain configuration (`line 57 MileStoneChangeAction='420,SetRetainPermanentlyFlag,orbit:20,TriggerJob,orbit:90,TagGithub,orbit:21,Notify,orbit:20,TriggerAvScan,orbit' — format 'priority,className,buildSystemTag(~ separated)'; line 58 MileStoneChangeValidation='0,CleanedUpRecordValidator,orbit:0,MilestoneProgressionValidator,orbit:100,AvScanStatusMilestoneValidator,orbit'`)
- `RadarBackend/Dependencies.cs` - Action/validator DI wiring (`line 57 IActionFactory, 85 IValidatorFactory, 152-156 individual action class registrations (Notify, SetRetainPermanentlyFlag, TagGithub, TriggerAvScan, TriggerJob — all Scoped), 163-165 validator class registrations`)
- `RadarBackend/Migrations/20260514104619_BuildMilestoneAborted.cs` - Most-recent milestone-related migration — example of how new milestones are added (raw INSERT) (`lines 13-18: INSERT BuildMilestoneName='BUILD ABORTED', Level=10, PromotionState=0, Active=1, CanRepeatMilestoneLevel=NULL`)
- `RadarBackend/Migrations/20250808145157_InitialCreate.cs` - Created the BuildMilestones / BuildMilestonesRecord / BuildMilestonesAction / MilestoneActionConfig tables — no seed data (`lines 96-111 BuildMilestones table; 552-580 MilestoneActionConfig table; 1316 BuildResults.BuildMilestone FK; 1400-1404 JobTriggerConfig.BuildMilestoneId FK; 1545-1552 BuildMilestonesRecord two FKs (previous + new) to BuildMilestones`)
- `RadarBackend/Sql/V_BuildMilestonesWithComponentIdInfo.sql` - SQL view powering GetBuildMilestones (per-component history). Filters: PromotionState >= 20 AND BuildMilestoneName NOT LIKE '%FAILED' AND NOT LIKE '%IN-PROGRESS' (`lines 27, 30: the convention that 'searchable, reached-state' milestones have PromotionState >= 20 and exclude *FAILED / *IN-PROGRESS`)
- `RadarBackend/Sql/V_BuildRecordWithComponentAndMilestoneInfo.sql` - Read-mostly join used by GetBuildRecords / GetLatestPromotedBuilds — surfaces current milestone name + promotion state alongside the build (`lines 22-25: BuildMilestoneName, BuildMilestoneId, PromotionState columns; lines 50-55 Product/Component active filter`)
- `RadarBackend/EmailTemplates/MilestoneChange.liquid` - Liquid template used by Notify action — rendered by FluidParserWrapper into the email body sent by EmailService to product subscribers (`lines 10-15: variable interpolation of BuildMilestone, NewBuildMilestone, Username, Product/Component/Version/BuildNumber from ActionModel`)

### Open questions / things to verify

- Where are the HISTORICAL milestone rows (BUILD KICKED OFF, BUILD IN-PROGRESS, BUILD PASSED, BUILD FAILED, RTQA, RTW, RTRC, etc.) seeded? Only BUILD ABORTED is added by an EF migration (20260514104619). The InitialCreate migration creates empty tables. Likely answer: legacy production DB snapshot is the source-of-truth and EF migrations are applied on top — but this is not documented anywhere in the repo. Need to confirm with the Radar team.
- Are MilestoneActionConfig rows seeded similarly (no migration insert exists)? The default appsettings.Radar.MileStoneChangeAction string ('420,SetRetainPermanentlyFlag,orbit:20,TriggerJob,...') is the ACTUAL chain definition, but the runtime ALSO reads MilestoneActionConfig table via GetMilestoneActionConfigs(promotionState) and iterates those (BuildController.cs:363-373). Which one wins / how do they interact? Reading the code suggests MilestoneActionConfig IS the source-of-truth at runtime and the appsettings string is unused at the BuildController flow (it doesn't reference MileStoneChangeAction). But CLAUDE.md claims the config string is what drives it. Need to verify which is canonical.
- How is the ValidateUserGroup validator activated? It's registered in DI (Dependencies.cs:165) but NOT included in the default Radar.MileStoneChangeValidation config string. Is there a prod-only config override, or is it dead code?
- What's the PromotionState convention? Confirmed thresholds: 0, 20, 21, 90, 100, 420. What do they map to? Inferred: 0=anything, 20=triggered-only, 21=notify-worthy, 90=tag-worthy, 100=AV-required, 420=permanent-retention-worthy. Need official docs or grep across all prod migrations.
- Is there a transaction wrapping the BuildController.BuildMilestone POST? Code shows separate SaveChanges calls (BuildRepository.CreateBuildMilestone:140 + AddActionsToBuildMilestone separately) with no TransactionScope. Means a crash mid-flow leaves partial state.
- How does the TriggerJob action correlate the downstream Jenkins build back to the parent BuildRecord? Currently fire-and-forget. Is there a separate webhook the downstream job hits to update Radar with its outcome? Probably yes (orbit-pypeline creating a new BuildRecord with its own ParentBuildRecordId or similar) but not visible from this domain.
- Is there a way to bulk-promote multiple builds at once? Not visible — POST /api/Build/BuildMilestone is per-build. Releases may iterate.

---

## Test / Quality / Security results (Radar Backend)

### Summary

Radar persists eight distinct "quality result" surfaces hanging off a `BuildRecord`: functional tests (`TestRecord` + `TestSuite` + `TestCaseResult`), interoperability tests (`InterOpTestRecord` + `InterOpTestSuite`), static analysis (`CoverityResult` + `CoverityFailure`), license/IP scan (`ProtexResult`), open-source security scan (`QwietAiScan`), directory verification (`VerDirResult` + `VerDirFailure`), code coverage (`CodeCoverageResult` joined to `CodeCoverageTool`), and antivirus scanning (no dedicated entity — state lives as four columns on `BuildRecord` plus a `ScannedArtifact` table). All eight are populated by Jenkins/orbit-pypeline jobs POSTing to dedicated `[Authorize] + [ProductAction]` endpoints, are written eagerly with `SaveChanges()` immediately, and are surfaced two ways: per-build via the relevant controller's GET (e.g. `GET /api/Test/TestResults?buildRecordId=`), or rolled-up via the SQL view `V_HighLevelBuildReportsForComponent` (exposed through `BuildController.HighLevelBuildReport`). AV scanning is the only domain that is *outbound* (Radar submits an AWS Batch job, then receives status callbacks via `POST /api/Build/AvScanStatus`); everything else is *inbound* (scan runs in Jenkins, results POSTed in). There is **no DefectController** — `JiraDefect` exists as a mapped EF entity but has zero service/repository/controller references (effectively dead/orphan); the only "defect" data exposed is (a) `BuildRecord.OpenProjectDefects` (an int column denormalized from Jira at build-record-create time) and (b) Coverity's `OutstandingDefects` + per-defect `CoverityFailure` rows. There is **no SecurityScanController / VulnerabilityController** — Qwiet AI is the security scan surface and is only a thin pointer table (it stores `AppName`+`Id` and constructs a `https://app.shiftleft.io/...` URL on read; no findings, severities, or CVE data live in Radar). There is **no Soak Test** anywhere in radar-backend — grep for "soak" returns zero hits, so soak testing is purely a Jenkins-side concept.

### Entities

**TestRecord** (`repos/radar-backend/RadarBackend/Models/Entities/TestRecord.cs:10-39`)
- _Purpose:_ One row per functional test run (e.g. one BVT run) for a build; parent of TestSuite
- _Fields:_ `TestRecordId (PK)`, `BuildRecordId (FK)`, `TestType (e.g. 'BVT')`, `Platform`, `Architecture`, `Url`, `Result (Passed/Failed/Pending or empty)`
- _FKs:_ `BuildRecordId -> BuildRecord`
- _Enums/statuses:_
  - Result: Passed | Failed | Pending | '' — validated by IBackendHelper.CheckForValidTestResult
- _Lifecycle:_ Created when Jenkins POSTs /api/Test/TestRecord at the start of a test stage (returns TestRecordId for follow-up calls). Result is later updated via /api/Test/TestRecordResult. Never deleted.

**TestSuite** (`repos/radar-backend/RadarBackend/Models/Entities/TestSuite.cs:10-28`)
- _Purpose:_ A named suite within a TestRecord; tracks total expected test count
- _Fields:_ `TestSuiteId (PK)`, `TestRecordId (FK)`, `TestSuiteName`, `TotalNumberOfTests`
- _FKs:_ `TestRecordId -> TestRecord`
- _Lifecycle:_ Inserted as a child collection in the same /TestRecord POST that creates the parent

**TestCaseResult** (`repos/radar-backend/RadarBackend/Models/Entities/TestCaseResult.cs:10-26`)
- _Purpose:_ Per-test-case pass/fail row within a TestSuite
- _Fields:_ `TestResultId (PK — note: column called TestResultId not TestCaseId)`, `TestSuiteId (FK)`, `Name (test case name)`, `Result`
- _FKs:_ `TestSuiteId -> TestSuite`
- _Lifecycle:_ Created inline with TestRecord OR drip-fed afterward via /api/Test/TestCaseResult (per-case streaming)

**InterOpTestRecord** (`repos/radar-backend/RadarBackend/Models/Entities/InterOpTestRecord.cs:11-40`)
- _Purpose:_ Parallel surface to TestRecord, for cross-product interoperability testing; never reused by TestController
- _Fields:_ `Id (PK — NOT TestRecordId)`, `BuildRecordId (FK)`, `Platform`, `Architecture`, `Url`, `Result`, `Type`
- _FKs:_ `BuildRecordId -> BuildRecord`
- _Lifecycle:_ Created via /api/InterOp/InterOpTestRecord; updated via InterOpTestRecordResult; per-suite via InterOpTestSuiteResult; per-case via InterOpTestCaseResult

**InterOpTestSuite** (`repos/radar-backend/RadarBackend/Models/Entities/InterOpTestSuite.cs:10-32`)
- _Purpose:_ Suite within an InterOpTestRecord; uniquely also tracks pass/fail counters (Passed/Failed columns)
- _Fields:_ `Id (PK)`, `InterOpTestRecordId (FK)`, `Name`, `TotalNumberOfTests`, `Passed`, `Failed`, `Result`
- _FKs:_ `InterOpTestRecordId -> InterOpTestRecord`
- _Lifecycle:_ Inserted with TestRecord; result updated via InterOpTestSuiteResult endpoint

**CoverityResult** (`repos/radar-backend/RadarBackend/Models/Entities/CoverityResult.cs:10-46`)
- _Purpose:_ Per-build, per-build-target Coverity static analysis summary
- _Fields:_ `CoverityResultId (PK)`, `BuildRecordId (FK)`, `FilesAnalyzed`, `TotalLOCAnalyzed`, `FunctionsAnalyzed`, `PathsAnalyzed`, `Duration`, `Url`, `NewDefectsFound`, `OutstandingDefects`, `BuildTarget (defaults 'Default')`
- _FKs:_ `BuildRecordId -> BuildRecord`
- _Lifecycle:_ Created once per (BuildRecordId, BuildTarget) via /api/Coverity/CoverityResults POST. Re-POST throws BadRequestException — there is no update path. No delete.

**CoverityFailure** (`repos/radar-backend/RadarBackend/Models/Entities/CoverityFailure.cs:10-39`)
- _Purpose:_ Per-defect row from Coverity, child of CoverityResult
- _Fields:_ `CoverityFailureId (PK)`, `CoverityResultId (FK)`, `Cid (Coverity ID)`, `Severity`, `Classification`, `Impact`, `File`, `Category`, `Type`
- _FKs:_ `CoverityResultId -> CoverityResult`
- _Lifecycle:_ Inserted inline with the parent /CoverityResults POST

**CodeCoverageResult** (`repos/radar-backend/RadarBackend/Models/Entities/CodeCoverageResult.cs:10-46`)
- _Purpose:_ Per-build coverage metrics (function + decision coverage); joined to a tool dimension
- _Fields:_ `CodeCoverageResultId (PK)`, `BuildRecordId (FK)`, `FunctionCoverage decimal(6,2)`, `UncoveredFunctions`, `DecisionCoverage decimal(6,2)`, `UncoveredDecision`, `CoverageType`, `CoverageToolId (FK)`, `CoverageToolVersion`, `Url`
- _FKs:_ `BuildRecordId -> BuildRecord`, `CoverageToolId -> CodeCoverageTool`
- _Lifecycle:_ Insert-only via /api/CodeCoverage/CodeCoverageResults; multiple results per build are allowed (no uniqueness gate). Tool name in payload is resolved to ToolId via CodeCoverageRepository.GetCodeCoverageTool; throws NotFoundException if the tool isn't registered.

**CodeCoverageTool** (`repos/radar-backend/RadarBackend/Models/Entities/CodeCoverageTool.cs:10-23`)
- _Purpose:_ Lookup dimension: which coverage tools Radar knows about (Cobertura, OpenCover, etc.)
- _Fields:_ `CodeCoverageToolId (PK)`, `CodeCoverageToolName (unique)`, `IsActive (int 0/1)`
- _Lifecycle:_ Reference data; no controller exposes write — managed manually / via migration

**ProtexResult** (`repos/radar-backend/RadarBackend/Models/Entities/ProtexResult.cs:9-51`)
- _Purpose:_ Black Duck Protex license/IP scan summary for a build (one row per build, typically)
- _Fields:_ `Id (PK, column 'ID')`, `BuildRecordId (FK, column 'BuildRecordID')`, `FilesAnalyzed`, `FilesSkipped`, `ProjectId (Protex project)`, `PendingId`, `Url`, `NoDiscoveries`, `RepoScanned`, `DiscoveredComponents`, `TotalComponents`, `TotalLicenses`, `PendingReview`, `LicenseViolations`
- _FKs:_ `BuildRecordId -> BuildRecord`
- _Lifecycle:_ Insert-only via /api/Protex/ProtexResults POST; service does NOT check for existing rows so multiple POSTs duplicate

**QwietAiScan** (`repos/radar-backend/RadarBackend/Models/Entities/QwietAiScan.cs:9-41`)
- _Purpose:_ Pointer to a Qwiet AI (ShiftLeft) scan; the actual scan data stays in Qwiet's SaaS, Radar just stores the AppName+scanId so the UI can link out
- _Fields:_ `AppName (PK part 1, string up to 250)`, `Id (PK part 2 — Qwiet scan id, NOT auto-generated)`, `Branch`, `Timestamp`, `Location`, `BuildRecordId (FK)`, `SourceCodeId (nullable FK)`
- _FKs:_ `BuildRecordId -> BuildRecord`, `SourceCodeId -> SourceCode (nullable)`
- _Lifecycle:_ Created via /api/QwietAi/Scan POST; the URL is computed on read as https://app.shiftleft.io/apps/{AppName}/summary?scan={Id}. No findings/severities/CVEs stored locally — Radar is just a link table.

**VerDirResult** (`repos/radar-backend/RadarBackend/Models/Entities/VerDirResult.cs:10-32`)
- _Purpose:_ Directory/manifest verification scan summary
- _Fields:_ `VerDirId (PK)`, `BuildRecordId (FK)`, `BuildNumber`, `FileAnalyzed`, `FailureCount`, `Status (e.g. 'Pass'/'Fail')`
- _FKs:_ `BuildRecordId -> BuildRecord`
- _Lifecycle:_ Insert-once per build via /api/VerDir/VerDirResults; service rejects duplicate-per-build with BadRequestException

**VerDirFailure** (`repos/radar-backend/RadarBackend/Models/Entities/VerDirFailure.cs:9-25`)
- _Purpose:_ Per-file failure detail under a VerDirResult
- _Fields:_ `VerDirFailureId (PK)`, `VerDirId (FK)`, `FilePath`, `Error`
- _FKs:_ `VerDirId -> VerDirResult`
- _Lifecycle:_ Flattened on POST: VerDirController takes a FailureList of {File, Errors[]} and flattens it to one row per (file, error) pair

**ScannedArtifact** (`repos/radar-backend/RadarBackend/Models/Entities/ScannedArtifact.cs:8-30`)
- _Purpose:_ The list of artifacts the AV scan job is supposed to scan — pre-loaded into Radar before the AV scan starts so the scanner knows what to grab from Artifactory
- _Fields:_ `Id (PK)`, `BuildRecordId (FK)`, `Path`, `Checksum (varchar(64), Unicode false)`, `CreatedOn`, `UpdatedOn`
- _FKs:_ `BuildRecordId -> BuildRecord`
- _Lifecycle:_ POSTed via /api/Artifacts/Artifacts BEFORE the AV scan starts. Once `BuildRecord.AvScanStatus != null`, further /Artifacts POSTs throw BadRequestException 'Can't add artifact records after the av scan has started.'

**BuildRecord.AvScan* columns (no dedicated entity)** (`repos/radar-backend/RadarBackend/Models/Entities/BuildRecord.cs (referenced by AvScanService, BuildRepository.UpdateAvScanStatus)`)
- _Purpose:_ AV scan state lives directly on BuildRecord — there is NO AvScan entity. Four columns: AvScanStatus, AvScanError, AvScanDatVersion, AvScanJobId
- _Fields:_ `AvScanStatus (string, drives state machine)`, `AvScanError (string, last error message)`, `AvScanDatVersion (string, DAT/signature version used)`, `AvScanJobId (string, AWS Batch job id)`
- _Enums/statuses:_
  - AvScanStatus values come from system Enumerates table at domain 14 (RadarConfiguration.AVScanStatusDomain = '14') — known transitions: empty -> Submitted -> In Progress -> Successful | Failed. Status transitions are strictly monotonic by PromotionState (BuildController.AvScanStatus line 786-790).
- _Lifecycle:_ AvScanService.TriggerScan (Services/impl/AvScanService.cs:20-50) submits to AWS Batch and sets AvScanJobId + status='Submitted'. External scanner reports back via POST /api/Build/AvScanStatus, which validates the next status against the Enumerates table for domain 14 and rejects downward transitions.

**JiraDefect (ORPHAN ENTITY)** (`repos/radar-backend/RadarBackend/Models/Entities/JiraDefect.cs:9-37; BaseContext.cs:113 (DbSet), 919-927 (modelBuilder); BuildRecord.cs:162 (collection nav)`)
- _Purpose:_ Mapped as a DbSet but UNUSED — no controller, no service, no repository references it. Likely legacy or future-feature stub.
- _Fields:_ `JiraDefectId (PK)`, `JiraKey`, `BuildRecordId (FK)`, `Title`, `Components`, `Priority`, `Status`, `Link`
- _FKs:_ `BuildRecordId -> BuildRecord`
- _Lifecycle:_ None — never written by any service. Treat as dead code when designing the MCP.

**VHighLevelBuildReportsForComponent (SQL VIEW)** (`repos/radar-backend/RadarBackend/Models/Entities/VHighLevelBuildReportsForComponent.cs:9-62`)
- _Purpose:_ Keyless EF-mapped read-only SQL view that pre-aggregates per-build counts of every quality surface — the canonical roll-up source
- _Fields:_ `BuildRecordId`, `OpenDefects (from BuildRecord.OpenProjectDefects)`, `CoverityDefects (count)`, `VerdirFailures (count)`, `CoverageScans (count)`, `ProtexScans (count)`, `TestResult (rolled-up Pass/Fail/Pending)`, `InteropResult`, `QwietAiScans (count)`
- _Lifecycle:_ Materialized by SQL view added in migration 20251103184714_AddLegacyViewsAndSprocs; powers GET /api/Build/GetBuildsForComponent + the UI's per-component dashboard

### Endpoints

| Method | Path | Purpose | Auth | Callers | Prerequisites |
|---|---|---|---|---|---|
| POST | `/api/Test/TestRecord` | Start a new test record; returns TestRecordId used in follow-up TestCaseResult / TestRecordResult calls | [Authorize] + [ProductAction(BuildRecordIdInModel, 'BuildRecordID')] | Jenkins test stage via orbit-pypeline / radar Groovy step at the start of each test run | POST /api/Build/BuildRecord (BuildRecordID must exist) |
| POST | `/api/Test/TestRecordResult` | Update the overall pass/fail/pending of an existing TestRecord | [Authorize] + [ProductAction(TestRecordIdInModel, 'TestRecordID')] | - | POST /api/Test/TestRecord |
| POST | `/api/Test/TestCaseResult` | Append a single test-case pass/fail row to an existing TestSuite | [Authorize] + [ProductAction(TestRecordIdInModel, 'TestRecordID')] | - | POST /api/Test/TestRecord with the target suite name in Suites[] |
| GET | `/api/Test/TestResults?buildRecordId=N` | Get all test records (nested suites + cases) for a build | [Authorize] only (no ProductAction — readable by any authenticated user) | radar-client UI build-details page | - |
| POST | `/api/InterOp/InterOpTestRecord` | Same shape as /Test/TestRecord but for interoperability tests (separate entity) | [Authorize] + [ProductAction(BuildRecordIdInModel, 'BuildRecordID')] | - | - |
| POST | `/api/InterOp/InterOpTestRecordResult` | Overall result for InterOp record | [Authorize] + [ProductAction(InterOpTestRecordIdInModel, 'TestRecordID')] | - | - |
| POST | `/api/InterOp/InterOpTestSuiteResult` | Suite-level pass/fail counters + overall suite result (passed/failed/result) | [Authorize] + [ProductAction(InterOpTestRecordIdInModel, 'TestRecordID')] | - | - |
| POST | `/api/InterOp/InterOpTestCaseResult` | Per-case pass/fail under an InterOp suite (interestingly, this updates the SUITE's last-result field; it does NOT insert a per-case row — InterOp has no TestCaseResult equivalent) | [Authorize] + [ProductAction(InterOpTestRecordIdInModel, 'TestRecordID')] | - | - |
| GET | `/api/InterOp/InterOpTestResults?buildRecordId=N` | Get InterOp results for a build | [Authorize] | - | - |
| POST | `/api/Coverity/CoverityResults` | Submit Coverity scan summary + per-defect list | [Authorize] + [ProductAction(BuildRecordIdInModel, 'BuildRecordID')] | - | - |
| GET | `/api/Coverity/CoverityResults?buildRecordId=N` | Get all Coverity results (typically one per BuildTarget) with defect lists | [Authorize] | - | - |
| POST | `/api/CodeCoverage/CodeCoverageResults` | Submit a code coverage measurement (function + decision %) | [Authorize] + [ProductAction(BuildRecordIdInModel, 'BuildRecordID')] | - | - |
| GET | `/api/CodeCoverage/CodeCoverageResults?buildRecordId=N` | List coverage results for a build (can be multiple per build) | [Authorize] | - | - |
| POST | `/api/Protex/ProtexResults` | Submit Protex license-scan summary | [Authorize] + [ProductAction(BuildRecordIdInModel, 'BuildRecordId')] | - | - |
| GET | `/api/Protex/ProtexResults?buildRecordId=N` | Get Protex results for a build | [Authorize] | - | - |
| POST | `/api/QwietAi/Scan` | Register a Qwiet AI / ShiftLeft scan reference for a build (URL is constructed on read, not stored) | [Authorize] + [ProductAction(BuildRecordIdInModel, 'BuildRecordId')] | - | - |
| GET | `/api/QwietAi/Scans?buildRecordId=N` | List Qwiet scans for a build | [Authorize] | - | - |
| POST | `/api/VerDir/VerDirResults` | Submit directory-verification scan summary + per-file failures | [Authorize] + [ProductAction(BuildRecordIdInModel, 'BuildRecordID')] | - | - |
| GET | `/api/VerDir/VerDirResults?buildRecordId=N` | Get VerDir results for a build | [Authorize] | - | - |
| POST | `/api/Artifacts/Artifacts` | Pre-register the list of artifact paths + checksums that the AV scan job will scan. MUST be called BEFORE av-scan transitions out of null state. | [Authorize] + [ProductAction(BuildRecordIdInModel, 'BuildRecordId')] | - | POST /api/Build/ArtifactoryUrl (build must have an Artifactory URL) |
| GET | `/api/Artifacts/Artifacts?buildRecordId=N` | List the artifact paths registered for AV scan | [Authorize] | - | - |
| POST | `/api/Build/AvScanStatus` | External scanner callback — updates the AvScanStatus column on BuildRecord. Validates against the Enumerates table at domain 14 and enforces strictly monotonic PromotionState transitions. | [Authorize] (NO ProductAction — wide open to any authenticated caller, by design since the scanner uses a service-account JWT) | The AWS Batch AV-scan job posts back here when its state changes | - |
| POST | `/api/Build/AntivirusDatVer` | Record the AV DAT (signature) version used for the scan | [Authorize] + [ProductAction(BuildRecordIdInModel, 'BuildRecordId')] | - | - |
| POST | `/api/Build/RescheduleAvScan` | Force a re-trigger of the AV scan AWS Batch job (calls AvScanService.TriggerScan directly) | [Authorize] + [ProductAction(BuildRecordIdInModel, 'BuildRecordId')] | - | Build must have BuildArtifactArtifactory.ArtifactoryUrl set; Build must be at promotion state >= 20; Build must NOT currently be in Submitted/In Progress/Successful |
| GET | `/api/Build/HighLevelBuildReport?productName=&componentName=&componentVersion=&buildNumber=&branch=` | THE roll-up endpoint. Returns Coverity outstanding defects, VerDir failures, Qwiet scan count, test result, coverage scan count, InterOp test result, Protex scan count, upstream/downstream dep counts, plus prev/next build links for a single build. | [Authorize] | radar-client UI build-details header | - |
| POST | `/api/Build/GetBuildsForComponent` | Filtered/sorted/paginated list of builds for a component; backed by VHighLevelBuildReportsForComponent SQL view — includes per-row OpenDefects/CoverityDefects/VerdirFailures/CoverageScans/ProtexScans/TestResult/InteropResult/QwietAiScans counts | [AllowEveryone] (anonymous OK!) | - | - |

#### Request / response shapes

`POST /api/Test/TestRecord`
- _Request:_ TestRecordModel { BuildRecordID:int, TestType:string (e.g. 'BVT'), Platform:string, Architecture:string, URL:string?, Suites:[{TestSuiteName, TotalNumberOfTests, TestCases?:[{TestCaseName, TestCaseResult?}]}], Result?:string }
- _Response:_ TestRecordIdDto { TestRecordId:int }

`POST /api/Test/TestRecordResult`
- _Request:_ TestRecordResultModel { TestRecordID:int, TestResult:string (Passed\|Failed\|Pending) }
- _Response:_ 204 No Content

`POST /api/Test/TestCaseResult`
- _Request:_ TestCaseResultModel { TestRecordId:int, TestSuiteName:string, TestCaseName:string, TestCaseResult:string }
- _Response:_ 204 No Content

`GET /api/Test/TestResults?buildRecordId=N`
- _Response:_ IEnumerable<TestRecordDto> with nested TestSuites and TestCaseResults; Result is UPPER-CASED on the way out (TestRecordDto.cs:24)

`POST /api/InterOp/InterOpTestRecord`
- _Request:_ InterOpTestRecordModel { BuildRecordID, TestType, Platform, Architecture, URL (required), Suites[] }
- _Response:_ InterOpTestRecordIdDto { InterOpTestRecordId:int }

`POST /api/InterOp/InterOpTestRecordResult`
- _Request:_ InterOpTestRecordResultModel { TestRecordID:int, TestResult:string }
- _Response:_ 204

`POST /api/InterOp/InterOpTestSuiteResult`
- _Request:_ InterOpTestSuiteResultModel { TestRecordId, TestSuiteName, Passed:int, Failed:int, Result:string }
- _Response:_ 204

`POST /api/InterOp/InterOpTestCaseResult`
- _Request:_ InterOpTestCaseResultModel { TestRecordId, TestSuiteName, TestCaseName, TestCaseResult:'passed'\|'failed' }
- _Response:_ 204

`GET /api/InterOp/InterOpTestResults?buildRecordId=N`
- _Response:_ IEnumerable<InterOpTestRecordDto> with nested Suites

`POST /api/Coverity/CoverityResults`
- _Request:_ CoverityModel { BuildRecordID, FilesAnalyzed, TotalLOCAnalyzed, FunctionsAnalyzed, PathsAnalyzed, Duration, URL, NewDefectsFound, OutstandingDefects, BuildTarget?, DefectsList?:[{Cid, Severity, Classification, Impact, File, Category, Type}] }
- _Response:_ 204; 400 BadRequest if (BuildRecordID, BuildTarget) row already exists (no update path)

`GET /api/Coverity/CoverityResults?buildRecordId=N`
- _Response:_ IEnumerable<CoverityResultDto> with DefectsList:[CoverityFailureDto]

`POST /api/CodeCoverage/CodeCoverageResults`
- _Request:_ CodeCoverageModel { BuildRecordID, FunctionCoverage:decimal, UncoveredFunctions, DecisionCoverage:decimal, UncoveredDecision, CoverageType (must start uppercase), CoverageTool (must match CodeCoverageTool row), CoverageToolVersion, URL? }
- _Response:_ 204; 404 if CoverageTool name unknown

`GET /api/CodeCoverage/CodeCoverageResults?buildRecordId=N`
- _Response:_ IEnumerable<CodeCoverageResultDto>

`POST /api/Protex/ProtexResults`
- _Request:_ ProtexModel { BuildRecordId, FilesAnalyzed, FilesSkipped, PendingID, NoDiscoveries, ProjectID, URL, RepoScanned, DiscoveredComponents, TotalComponents, TotalLicenses, PendingReview, LicenseViolations }
- _Response:_ 204 (no duplicate-check — re-POST inserts again)

`GET /api/Protex/ProtexResults?buildRecordId=N`
- _Response:_ IEnumerable<ProtexResultDto>

`POST /api/QwietAi/Scan`
- _Request:_ QwietAiScanModel { Id:int (Qwiet's scan id), AppName, Branch?, Timestamp, Location, BuildRecordId, SourceCodeId?:int }
- _Response:_ QwietAiScanDto with computed Url=https://app.shiftleft.io/apps/{AppName}/summary?scan={Id} and joined SourceCode info

`GET /api/QwietAi/Scans?buildRecordId=N`
- _Response:_ IEnumerable<QwietAiScanDto>

`POST /api/VerDir/VerDirResults`
- _Request:_ VerDirModel { BuildRecordID, BuildNumber, FilesAnalyzed, FailureCount, Status:'Pass'\|'Fail', FailureList:[{File:string, Errors:[string]}] }
- _Response:_ 204; 400 if results already exist for this build; 400 if FailureCount>0 but FailureList missing

`GET /api/VerDir/VerDirResults?buildRecordId=N`
- _Response:_ IEnumerable<VerdirResultDto>

`POST /api/Artifacts/Artifacts`
- _Request:_ ArtifactsModel { BuildRecordId, Files:[{Path, Checksum}] }
- _Response:_ 204; 400 if duplicate paths in payload; 400 if AvScanStatus is already set

`GET /api/Artifacts/Artifacts?buildRecordId=N`
- _Response:_ ScannedArtifactsDto { ArtifactoryInstanceId/Name/Url/CredentialId, Root, Url, Artifacts:[{Id, Path, Checksum}] }

`POST /api/Build/AvScanStatus`
- _Request:_ AvScanStatusModel { BuildRecordId, Status (must match Enumerates.Text for domain 14), Error? }
- _Response:_ 204; 400 on unknown status or downward transition; 404 on missing build

`POST /api/Build/AntivirusDatVer`
- _Request:_ AvScanDatVersionModel { BuildRecordId, Version }
- _Response:_ 204

`POST /api/Build/RescheduleAvScan`
- _Request:_ ActionByBuildRecordId { BuildRecordId }
- _Response:_ 204; 400 if current status is Submitted\|In Progress\|Successful; 400 if no Artifactory URL; 400 if PromotionState < 20; 404 if build missing

`GET /api/Build/HighLevelBuildReport?productName=&componentName=&componentVersion=&buildNumber=&branch=`
- _Response:_ HighLevelBuildReportDto { ProductId, BuildRecordID, BuildNumber, Branch, MileStone, BuildResult, BuildStartTime, OpenDefects (from BuildRecord.OpenProjectDefects, denormalized from Jira at build creation), CoverityOutstandingDefects, VerDirFailures, QwietAiScans, TestingResult, CodeCoverageScans, InterTestOpResult, Type, ProtexScans, Parameters, Promotions, Dependencies:{Upstream, Downstream}, Previous, Next }

`POST /api/Build/GetBuildsForComponent`
- _Request:_ GetBuildsByComponentModel { Product, Component, ... filter/sort/page fields }
- _Response:_ BuildsForComponentDto with the view rows

### Flows (multi-step operations)

**Functional test reporting (multi-call streaming)**
- _Trigger:_ Jenkins test stage in orbit-pypeline calls radar.test_record_*
- _Steps:_
  1. 1. POST /api/Test/TestRecord with Suites[] and (optionally) inline TestCases — get back TestRecordId
  2. 2. Optionally: per-case POST /api/Test/TestCaseResult { TestRecordId, TestSuiteName, TestCaseName, TestCaseResult } (streaming as tests finish)
  3. 3. Final POST /api/Test/TestRecordResult { TestRecordID, TestResult: 'Passed'|'Failed'|'Pending' }
- _Outputs:_ TestRecord row + TestSuite rows + TestCaseResult rows; surfaced via GET /api/Test/TestResults and aggregated into V_HighLevelBuildReportsForComponent.TestResult
- _Failure modes:_
  - Invalid platform (rejected — must be in Enumerates domain ValidOSPlatformValuesDomain)
  - Invalid architecture (BackendHelper.CheckForValidArchitectureValue)
  - Invalid result value (anything other than Passed/Failed/Pending)
  - Unknown TestSuiteName when streaming case results -> 404 'test suite'

**InterOp test reporting (parallel surface to functional)**
- _Trigger:_ Jenkins cross-product test stage
- _Steps:_
  1. 1. POST /api/InterOp/InterOpTestRecord (URL is REQUIRED here, optional on Test)
  2. 2. Per-suite POST /api/InterOp/InterOpTestSuiteResult with Passed/Failed counts
  3. 3. POST /api/InterOp/InterOpTestRecordResult with final result
- _Outputs:_ InterOpTestRecord + InterOpTestSuite rows; rolled into V_HighLevelBuildReportsForComponent.InteropResult
- _Failure modes:_
  - Result validation reused from TestService (Passed/Failed/Pending)
  - InterOp case-result accepts only 'passed'/'failed' (no pending)

**AV scan lifecycle (the only outbound scan)**
- _Trigger:_ Build reaches promotion state 20 (typically RTW/Released). Configured in appsettings.json: MileStoneChangeAction = '...20,TriggerAvScan,orbit'. Each milestone action runs in priority order; AvScan kicks in at state 20.
- _Steps:_
  1. 1. Build POSTs /api/Build/ArtifactoryUrl (sets BuildArtifactArtifactory)
  2. 2. Build POSTs /api/Artifacts/Artifacts with paths + checksums (must happen while AvScanStatus is null)
  3. 3. Build hits promotion state 20 -> BuildController.BuildMilestone iterates MilestoneActionConfigs, invokes TriggerAvScan.Execute(actionModel)
  4. 4. TriggerAvScan checks ArtifactoryURL not empty + AvScanStatus not Successful/Submitted/In Progress, then calls AvScanService.TriggerScan(buildRecordId)
  5. 5. AvScanService.TriggerScan asserts: build exists, has ArtifactoryUrl, AvScanStatus null or 'Failed', PromotionState >= 20
  6. 6. AvScanService.TriggerScan -> AwsBatchJob.AvScan(...) -> AWS Batch SubmitJobRequest { JobDefinition=cfg.AvScanJobDefinition, JobQueue=cfg.AvScanJobQueue, JobName='orbit-avscan-{env}-{product}-{component}-{buildRecordId}', Parameters={Env, buildRecordId, productId}, ContainerOverrides.Env[ORBIT_PYPELINE_VERSION] }
  7. 7. AvScanService persists JobId via BuildRepository.SetAvScanJobId + sets status='Submitted', promotionState=1
  8. 8. External AV scanner posts back via /api/Build/AvScanStatus as it progresses. Statuses validated against Enumerates table domain 14 and enforced strictly monotonic by PromotionState.
  9. 9. Optionally /api/Build/AntivirusDatVer to log DAT version used
  10. 10. AvScanStatusMilestoneValidator gates further milestone promotion: if BuildArtifactArtifactory exists and AvScanStatus != 'successful', further milestone POSTs are rejected with 'The AV scan must complete successfully to proceed.'
- _Outputs:_ BuildRecord.AvScanStatus/AvScanError/AvScanJobId/AvScanDatVersion columns updated; surfaced in BuildRecordDto.AVScanStatus/AvScanError/AvScanDatVersion
- _Failure modes:_
  - Failed status sets BuildRecord.AvScanError to the error message
  - Re-trigger via /api/Build/RescheduleAvScan but only if status==Failed (or unset)
  - AwsBatchJob.AvScan throws if AWS credentials missing — runs as fire-and-await Task.Run(...).GetAwaiter().GetResult() (synchronous block on Batch call)

**Coverity result submission**
- _Trigger:_ Jenkins post-Coverity-analysis step
- _Steps:_
  1. 1. POST /api/Coverity/CoverityResults with summary + DefectsList[]
  2. 2. Service checks CoverityResultsExist(BuildRecordId, BuildTarget) — 400 if duplicate
  3. 3. Insert CoverityResult + all CoverityFailure rows in one SaveChanges
- _Outputs:_ CoverityResult + CoverityFailure rows; rolled up as CoverityDefects count in V_HighLevelBuildReportsForComponent
- _Failure modes:_
  - Duplicate (BuildRecordId, BuildTarget) — no update endpoint exists
  - BuildTarget defaults to 'Default' if not provided

**Per-build aggregation (UI dashboard)**
- _Trigger:_ User navigates to component/build view in radar-client
- _Steps:_
  1. Option A — single build: GET /api/Build/HighLevelBuildReport?productName=&componentName=&componentVersion=&buildNumber=&branch= -> service queries all of CoverityResult, VerDirResult, QwietAiScan count, TestRepository.GetOverallTestResult, CodeCoverageResult count, InterOp result, ProtexResult count, plus prev/next build links
  2. Option B — component-wide grid: POST /api/Build/GetBuildsForComponent — single SELECT against the V_HighLevelBuildReportsForComponent SQL view (already denormalized)
- _Outputs:_ Either HighLevelBuildReportDto or BuildsForComponentDto
- _Failure modes:_
  - 404 if product/component/build not found

### Key files in radar-backend

- `repos/radar-backend/RadarBackend/Controllers/TestController.cs` - Test record + suite + case writes/reads (`30 (TestRecord), 102 (TestRecordResult), 125 (TestCaseResult), 152 (GET TestResults)`)
- `repos/radar-backend/RadarBackend/Controllers/InterOpController.cs` - Parallel InterOp test surface (`30, 82, 105, 129, 154`)
- `repos/radar-backend/RadarBackend/Controllers/CoverityController.cs` - Coverity write+read; rejects duplicate (build, target) (`31 (GET), 42 (POST), 54-56 (dup check)`)
- `repos/radar-backend/RadarBackend/Controllers/CodeCoverageController.cs` - Coverage write+read (`29 (GET), 42 (POST)`)
- `repos/radar-backend/RadarBackend/Controllers/ProtexController.cs` - Protex write+read (`28 (GET), 35 (POST)`)
- `repos/radar-backend/RadarBackend/Controllers/QwietAIController.cs` - Qwiet scan link write+read (`27 (POST Scan), 35 (GET Scans)`)
- `repos/radar-backend/RadarBackend/Controllers/VerDirController.cs` - VerDir write+read; rejects per-build duplicates (`29 (POST), 37 (dup check), 65 (GET)`)
- `repos/radar-backend/RadarBackend/Controllers/ArtifactsController.cs` - Pre-registers artifacts before AV scan (`29 (GET), 39 (POST)`)
- `repos/radar-backend/RadarBackend/Controllers/BuildController.cs` - AvScan status callbacks + reschedule + HighLevelBuildReport aggregator (`429 (HighLevelBuildReport), 759 (AvScanStatus), 820 (AntivirusDatVer), 1276 (RescheduleAvScan)`)
- `repos/radar-backend/RadarBackend/Services/impl/AvScanService.cs` - Triggers AWS Batch AV scan; enforces preconditions (artifactory url, status, promotion state >= 20) (`20-50 (TriggerScan)`)
- `repos/radar-backend/RadarBackend/Aws/impl/AwsBatchJob.cs` - Submits the AWS Batch job; constructs JobName, Parameters, ContainerOverrides (`17-57 (AvScan)`)
- `repos/radar-backend/RadarBackend/Actions/impl/TriggerAvScan.cs` - Milestone-driven trigger — registered in appsettings.MileStoneChangeAction at promotion state 20 (`12-35`)
- `repos/radar-backend/RadarBackend/Validators/impl/AVScanStatusMilestoneValidator.cs` - Blocks milestone promotion until AvScan == 'successful' (only if BuildArtifactArtifactory is set) (`13-21`)
- `repos/radar-backend/RadarBackend/Services/impl/TestService.cs` - Test write + read + suite lookup + overall result rollup (`112 (GetTestRecords nested grouping), 78 (CheckForValidTestResult)`)
- `repos/radar-backend/RadarBackend/Repositories/impl/TestRepository.cs` - Flat-record join query for nested results; GetOverallTestResult logic (FAILED > PENDING > PASSED) (`71-89 (GetTestRecords), 109-123 (GetOverallTestResult)`)
- `repos/radar-backend/RadarBackend/Models/Entities/VHighLevelBuildReportsForComponent.cs` - Keyless SQL view that pre-aggregates ALL quality counts per build (`9-62`)
- `repos/radar-backend/RadarBackend/Models/Output/Build/HighLevelBuildReportDto.cs` - Per-build roll-up DTO assembled from many repos in code (not from the view) (`29-72`)
- `repos/radar-backend/RadarBackend/Models/Entities/JiraDefect.cs` - ORPHAN — defined as DbSet, navigable from BuildRecord, but zero service/controller references. Treat as dead. (`9-37`)
- `repos/radar-backend/RadarBackend/Dependencies.cs` - DI registrations confirming all 8 services/repos are Scoped and wired (`88-149 (IArtifactsService, IAvScanService, ICodeCoverageService, ICoverityService, IInterOpService, IProtexService, IQwietAiService, ITestService, IVerDirService + their repos)`)
- `repos/radar-backend/RadarBackend/appsettings.json` - AvScan domain id + AWS Batch job names + milestone action chain that wires TriggerAvScan at state 20 (`25-26 (AvScanJobDefinition/Queue), 53 (AVScanStatusDomain=14), 57 (MileStoneChangeAction), 58 (MileStoneChangeValidation with AvScanStatusMilestoneValidator at priority 100)`)

### Open questions / things to verify

- JiraDefect entity is mapped (DbSet + nav property on BuildRecord) but has zero code that reads or writes it. Is it (a) legacy that should be removed, (b) reserved for an upcoming Jira-sync feature, or (c) written to via a SQL trigger / out-of-band sproc not visible in C#? Suggested check: query SQL for INSERT triggers on JiraDefects table.
- BuildRecord.OpenProjectDefects is an int column surfaced as 'OpenDefects' in the HighLevel report and BuildRecordDto. The grep finds it in migrations + DTOs but no Service.cs setter — where does this value get populated from? Likely an ECM/Jira integration during BuildRecord creation, but the path isn't obvious. Worth confirming if it's even live data or always null in practice.
- AVScanStatusDomain=14 in appsettings — the actual set of allowed status values lives in the Enumerates DB table for domain 14. Without DB access we can only infer values from code paths (Successful/Failed/Submitted/In Progress); the full enumeration including any 'Cancelled' or 'NotApplicable' value isn't visible from the repo. Worth running `SELECT Text, PromotionState FROM Enumerates WHERE DomainId=14 ORDER BY PromotionState` once we have DB access.
- QwietAiScan has a composite PK (AppName, Id). What stops a Jenkins job from POSTing the same AppName+Id twice? Looking at QwietAiRepository.Create — if it just calls Add+SaveChanges, EF will throw on duplicate PK. Not handled by the controller. Worth confirming the error UX.
- Code coverage: no uniqueness check at all, multiple POSTs for the same (BuildRecordId, CoverageTool, CoverageType) just stack up. Is that intentional (multiple coverage runs per build)? Or a bug? UI behavior would tell.
- InterOpTestCaseResult endpoint accepts a TestCaseName but only updates the suite's last-result field — it never inserts a per-case row (InterOpTestSuite has no children). Is this a known limitation (InterOp only tracks suite-level results), or is there a missing InterOpTestCaseResult entity that was planned but never built?
- ProtexService has no duplicate-check; QwietAi composite PK is what enforces uniqueness; VerDir has explicit duplicate-check; Coverity has duplicate-check; CodeCoverage has none. The inconsistency suggests these were written by different people at different times. Worth flagging in the MCP design that POSTs are NOT idempotent for Protex/CodeCoverage.
- The MileStoneChangeAction string parsing format is unusual: 'priority,ActionName,roleorEnv:priority,Action,role'. Not 100% clear from this scope whether the 3rd field is a role gate, env filter, or something else — relevant if the MCP needs to model 'will TriggerAvScan fire in this environment for this build'.
- AwsBatchJob.AvScan is invoked via Task.Run(...).GetAwaiter().GetResult() inside a synchronous service method (AvScanService.TriggerScan line 42-46). This blocks the request thread on the AWS SDK call. Probably fine in practice (Batch SubmitJob is fast) but worth flagging — a deep MCP composite that triggers many scans could starve the thread pool.
- No Soak Test surface exists in radar-backend (grep 'soak' returns zero hits). Confirmed Soak Test is a Jenkins-only construct — Radar does not record soak-test outcomes as a distinct entity. They presumably get persisted as ordinary TestRecord rows with TestType='SoakTest' or similar. Worth verifying with one SELECT DISTINCT TestType FROM TestRecords to enumerate the conventions in use.

---

## Permissions & Authorization Resolution

### Summary

Every Radar controller inherits BaseController which globally applies `[AuthorizationFilter]` (action-filter, class-level). AuthorizationFilter runs ONLY on POST requests (GETs are not gated by permissions — only by `[Authorize]` JWT validation), and it derives a permission string of the form `"<controllerRouteName>controller/<actionName>"` (case-insensitive comparison, stored lower-case in DB). It first checks ROOT membership (full bypass), then global `Group`→`GroupPermission` for the permission, and if the action is decorated with `[ProductAction(type, var)]` it defers the per-product check to a second filter that resolves a ProductId from the request body and verifies the user is in a `ProductGroupUser` row whose `ProductGroup` holds that permission. A `Authorized` flag on `HttpContext.Items` is used to short-circuit the second filter. New endpoints get permission strings **auto-discovered** at the wire (route values), and the catalog is auto-enumerated by `MembershipController.Permissions()` via reflection over all POST methods in `RadarBackend.Controllers`. Defaults (ROOT / PRODUCT ADMIN / PRODUCT WRITE / GLOBAL PRODUCT WRITE / ORBIT SERVICE ACCOUNTS) are **NOT seeded by EF migrations** — they live in hand-maintained SQL scripts under `Sql/PermissionsReset/` and must be re-run when permission strings change. There is no caching: each gated request triggers 2–3 fresh DB SELECTs against `GroupUsers`/`GroupPermissions` (and optionally `ProductGroupPermissions` + `ProductGroupUsers` + a product-id lookup table).

### Entities

**Group** (`c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Models/Entities/Group.cs:9-42`)
- _Purpose:_ Global (non-product-scoped) user group. Has a name and an IsRestricted flag (restricted groups cannot be edited or deleted).
- _Fields:_ `Id (PK)`, `Name (StringLength 50)`, `IsRestricted (bool)`, `CreatedBy (FK -> User.Id)`, `CreatedOn (datetime)`, `UpdatedBy`, `UpdatedOn`
- _FKs:_ `CreatedBy -> Users.Id`, `UpdatedBy -> Users.Id`
- _Enums/statuses:_
  - Known seeded names: 'ROOT' (full bypass), 'GLOBAL PRODUCT WRITE', 'ORBIT SERVICE ACCOUNTS' — see Sql/PermissionsReset/*.sql
- _Lifecycle:_ Created via MembershipController.Group POST. Edit/Delete blocked if IsRestricted=true (RestrictedGroupException). Restricted groups in default seed: ROOT, GLOBAL PRODUCT WRITE, ORBIT SERVICE ACCOUNTS (set via SQL since SQL scripts only manage permissions; restriction flag is set separately).

**GroupPermission** (`c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Models/Entities/GroupPermission.cs:9-32`)
- _Purpose:_ Maps a Group to a permission string. Permission strings are lower-case '<controller>controller/<action>' (e.g. 'buildcontroller/buildmilestone').
- _Fields:_ `Id (PK)`, `GroupId (FK)`, `Permission (StringLength 500)`, `GrantedBy (FK -> User.Id)`, `GrantedOn (datetime)`
- _FKs:_ `GroupId -> Groups.Id`, `GrantedBy -> Users.Id`
- _Lifecycle:_ Unique index IX_UniqueGroupPermission on (GroupId, Permission). Added via MembershipController.AddPermissionsToGroup, removed via RemovePermissionsFromGroup. Bulk-reset via Sql/PermissionsReset/*.sql (DELETE then INSERT).

**GroupUser** (`c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Models/Entities/GroupUser.cs:9-35`)
- _Purpose:_ Many-to-many join between Users and Groups (global group membership).
- _Fields:_ `Id (PK)`, `GroupId (FK)`, `UserId (FK)`, `GrantedBy (FK)`, `GrantedOn`
- _FKs:_ `GroupId -> Groups.Id`, `UserId -> Users.Id`, `GrantedBy -> Users.Id`
- _Lifecycle:_ Unique index UQ_GroupUsers on (GroupId, UserId). Managed via MembershipController.AddUsersToGroup / RemoveUsersFromGroup.

**ProductGroup** (`c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Models/Entities/ProductGroup.cs:9-42`)
- _Purpose:_ A role TEMPLATE that is applied per-product (e.g. 'PRODUCT ADMIN', 'PRODUCT WRITE'). Same name across many products. Permissions on a ProductGroup are global to that group definition; per-product binding is in ProductGroupUser.
- _Fields:_ `Id (PK)`, `Name (StringLength 50)`, `IsRestricted (bool)`, `CreatedBy`, `CreatedOn`, `UpdatedBy`, `UpdatedOn`
- _FKs:_ `CreatedBy -> Users.Id`, `UpdatedBy -> Users.Id`
- _Enums/statuses:_
  - Default names: 'PRODUCT ADMIN', 'PRODUCT WRITE'
- _Lifecycle:_ Default restricted groups: 'PRODUCT ADMIN' and 'PRODUCT WRITE' (hard-coded constants in MembershipRepository.cs:10-11). MembershipController.UpdateProductGroupUser moves a user between product groups for a given product.

**ProductGroupPermission** (`c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Models/Entities/ProductGroupPermission.cs:9-32`)
- _Purpose:_ Permissions on a ProductGroup template. Same '<controller>controller/<action>' string format as GroupPermission.
- _Fields:_ `Id (PK)`, `ProductGroupId (FK)`, `Permission (StringLength 500)`, `GrantedBy`, `GrantedOn`
- _FKs:_ `ProductGroupId -> ProductGroups.Id`, `GrantedBy -> Users.Id`
- _Lifecycle:_ Unique index IX_UniqueProductGroupPermission on (ProductGroupId, Permission). Managed via MembershipController.AddPermissionsToProductGroup / RemovePermissionsFromProductGroup. Default sets seeded by Sql/PermissionsReset/ProductAdmin.sql, ProductWrite.sql.

**ProductGroupUser** (`c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Models/Entities/ProductGroupUser.cs:9-41`)
- _Purpose:_ Three-way join (Product, ProductGroup, User). 'User X is in ProductGroup Y for Product Z'. This is THE row checked by ProductAction filter.
- _Fields:_ `Id (PK)`, `ProductId (FK)`, `UserId (FK)`, `ProductGroupId (FK)`, `GrantedBy`, `GrantedOn`
- _FKs:_ `ProductId -> Products`, `ProductGroupId -> ProductGroups.Id`, `UserId -> Users.Id`, `GrantedBy -> Users.Id`
- _Lifecycle:_ Unique index UQ_ProductGroupUsers on (ProductId, ProductGroupId, UserId). Added via MembershipController.AddUsersToProduct (which always adds under default product group? — see open questions). Updated (group change) via UpdateProductGroupUser. Removed via RemoveUsersFromProduct. Last-admin-check enforced by AdminWillExistAfterRemoval / AdminWillExistAfterUpdate in MembershipService.cs:536-549.

### Endpoints

| Method | Path | Purpose | Auth | Callers | Prerequisites |
|---|---|---|---|---|---|
| GET | `/api/Membership/LoggedInUserPermissions` | Return the complete permission picture for the calling user: isRoot flag, list of global permission strings, and per-product-group permissions+productIds. Drives the Radar UI permission gating. | [Authorize] only — no permission check. Any authenticated user can call. | Radar UI on every page load to compute UI affordances. | POST /api/Membership/Authenticate or AuthenticateService (need JWT) |
| GET | `/api/Membership/Permissions` | Reflection-based catalog: enumerates every PUBLIC method in every class in namespace 'RadarBackend.Controllers' subclassing ControllerBase that has [HttpPostAttribute], and returns '<TypeName>/<MethodName>' lower-cased. This is THE source of truth for what permission strings exist. | [Authorize] only. | Radar UI permission-management screen; also called internally by /Membership/All. | JWT |
| GET | `/api/Membership/All` | Composite call returning Permissions() + Groups() + Users() + (optional) UsersInProduct(productId). One-shot for the perms-admin UI. | [Authorize] only. | Radar UI Membership/Permissions admin page. | JWT |
| GET | `/api/Membership/Groups` | Counts of global Groups and ProductGroups (no user lists, just counts). | [Authorize] only. | Membership admin UI. | - |
| GET | `/api/Membership/Group?groupId=N or ?name=X` | Get one global Group with its permissions list and users list. | [Authorize] only. | Membership admin UI. | - |
| POST | `/api/Membership/Group` | Create a new global Group. Throws AlreadyExistsException if name taken. Sets IsRestricted=false. | [Authorize] + AuthorizationFilter requires membershipcontroller/group permission OR ROOT. | Membership admin UI. | - |
| POST | `/api/Membership/EditGroup` | Rename a Group. Refuses if group.IsRestricted=true. | membershipcontroller/editgroup | UI. | - |
| POST | `/api/Membership/DeleteGroup` | Delete a Group. Refuses if restricted. Removes all GroupPermissions and GroupUsers first. | membershipcontroller/deletegroup | UI. | - |
| POST | `/api/Membership/AddUsersToGroup` | Add list of users to a global Group. | membershipcontroller/adduserstogroup | UI; SCIM-style sync scripts. | - |
| POST | `/api/Membership/RemoveUsersFromGroup` | Remove users from a Group. | membershipcontroller/removeusersfromgroup | UI. | - |
| POST | `/api/Membership/AddPermissionsToGroup` | Append permission strings to a Group's GroupPermissions. | membershipcontroller/addpermissionstogroup | UI permission admin. | GET /Permissions to know valid strings |
| POST | `/api/Membership/RemovePermissionsFromGroup` | Remove permission strings from a Group. | membershipcontroller/removepermissionsfromgroup | UI. | - |
| GET | `/api/Membership/ProductGroup?groupId=N` | Get a ProductGroup template by id with its permissions list. | [Authorize] only. | UI. | - |
| POST | `/api/Membership/ProductGroup` | Create a new ProductGroup template (a new role definition that can then be granted permissions and assigned to users per product). | membershipcontroller/productgroup | UI. | - |
| POST | `/api/Membership/EditProductGroup` | Rename a ProductGroup template. Refuses if restricted. | membershipcontroller/editproductgroup | UI. | - |
| POST | `/api/Membership/DeleteProductGroup` | Delete a ProductGroup. Removes all ProductGroupPermissions and ProductGroupUsers (all products' assignments to this group) first. | membershipcontroller/deleteproductgroup | UI. | - |
| POST | `/api/Membership/AddPermissionsToProductGroup` | Add permission strings to a ProductGroup template (affects all products that use this group). | membershipcontroller/addpermissionstoproductgroup | UI. | - |
| POST | `/api/Membership/RemovePermissionsFromProductGroup` | Remove permission strings from a ProductGroup template. | membershipcontroller/removepermissionsfromproductgroup | UI. | - |
| GET | `/api/Membership/UsersInProduct?productId=N` | List users assigned to a specific product, with their ProductGroup membership. | [Authorize] only. | UI product-detail page; useful for the MCP to enumerate who has access. | - |
| POST | `/api/Membership/AddUsersToProduct` | Add users to a product. ALSO updates Jenkins user roles via IJenkinsService.UpdateUserRoles(productShortName, users, 'product_user', add:true). Requires product server status='ready' or throws InvalidServerStatusException. Decorated with [ProductAction(ProductIdInModel, 'productId')]. | membershipcontroller/adduserstoproduct + ProductAction filter resolves productId from body. | UI; provisioning automation when onboarding a product. | GET /api/Product/Get?productId=N to verify ready state |
| POST | `/api/Membership/RemoveUsersFromProduct` | Remove users from a product. Refuses if it would remove the last admin (AdminWillExistAfterRemoval check). Calls Jenkins to revoke the 'product_user' role. | membershipcontroller/removeusersfromproduct + [ProductAction(ProductIdInModel, 'productId')]. | UI. | - |
| POST | `/api/Membership/UpdateProductGroupUser` | Move a user from one ProductGroup to another for a given product (e.g. promote from PRODUCT WRITE to PRODUCT ADMIN). Enforces AdminWillExistAfterUpdate check. | membershipcontroller/updateproductgroupuser + [ProductAction(ProductIdInModel, 'productId')]. | UI permission admin per product. | - |
| GET | `/api/Membership/Users` | List all non-service-account users in Radar, ordered by username. | [Authorize] only. | UI user pickers. | - |

#### Request / response shapes

`GET /api/Membership/LoggedInUserPermissions`
- _Request:_ No body, no query params.
- _Response:_ UserPermissionsDto { bool isRoot; IEnumerable<string> global; IEnumerable<ProductPermissionsDto> productGroups } where ProductPermissionsDto { string name; IEnumerable<string> permissions; IEnumerable<int> productIds }

`GET /api/Membership/Permissions`
- _Request:_ No body.
- _Response:_ IEnumerable<string> e.g. ['buildcontroller/buildrecord', 'membershipcontroller/adduserstogroup', ...]

`GET /api/Membership/All`
- _Request:_ Query: productId (int, optional)
- _Response:_ AllPermissionsDto { IEnumerable<string> Permissions; GroupCountsDto Groups; IEnumerable<UserDto> Users; IEnumerable<ProductUserDto>? Product }

`GET /api/Membership/Groups`
- _Request:_ No body.
- _Response:_ GroupCountsDto { IEnumerable<GroupCountDto> UserGroups; IEnumerable<ProductGroupCountDto> ProductGroups } where GroupCountDto { int id; string name; bool restricted; int permissions; int users }

`GET /api/Membership/Group?groupId=N or ?name=X`
- _Request:_ Query: groupId (int?) OR name (string?)
- _Response:_ GroupDto { int id; string name; bool restricted; IEnumerable<string> permissions; IEnumerable<UserDto> users }

`POST /api/Membership/Group`
- _Request:_ CreateGroupModel { string name }
- _Response:_ IdDto { int Id }

`POST /api/Membership/EditGroup`
- _Request:_ EditGroupModel { int groupId; string name }
- _Response:_ 204

`POST /api/Membership/DeleteGroup`
- _Request:_ DeleteGroupModel { int groupId }
- _Response:_ 204

`POST /api/Membership/AddUsersToGroup`
- _Request:_ UserGroupModel { int groupId; int[] userIds }
- _Response:_ 204

`POST /api/Membership/RemoveUsersFromGroup`
- _Request:_ UserGroupModel
- _Response:_ 204

`POST /api/Membership/AddPermissionsToGroup`
- _Request:_ PermissionGroupModel { int groupId; string[] permissions }
- _Response:_ 204

`POST /api/Membership/RemovePermissionsFromGroup`
- _Request:_ PermissionGroupModel
- _Response:_ 204

`GET /api/Membership/ProductGroup?groupId=N`
- _Request:_ Query: groupId (int)
- _Response:_ ProductGroupDto { int id; string name; bool restricted; IEnumerable<string> permissions }

`POST /api/Membership/ProductGroup`
- _Request:_ CreateGroupModel { string name }
- _Response:_ IdDto

`POST /api/Membership/EditProductGroup`
- _Request:_ EditGroupModel
- _Response:_ 204

`POST /api/Membership/DeleteProductGroup`
- _Request:_ DeleteGroupModel
- _Response:_ 204

`POST /api/Membership/AddPermissionsToProductGroup`
- _Request:_ PermissionGroupModel
- _Response:_ 204

`POST /api/Membership/RemovePermissionsFromProductGroup`
- _Request:_ PermissionGroupModel
- _Response:_ 204

`GET /api/Membership/UsersInProduct?productId=N`
- _Request:_ Query: productId (int)
- _Response:_ IEnumerable<ProductUserDto> { int id; string name; string email; string buildSystemLogin; string type ('LDAP' or 'Radar'); ProductGroupDto group }

`POST /api/Membership/AddUsersToProduct`
- _Request:_ UserProductModel { int[] userIds; int productId }
- _Response:_ 204

`POST /api/Membership/RemoveUsersFromProduct`
- _Request:_ UserProductModel { int[] userIds; int productId }
- _Response:_ 204

`POST /api/Membership/UpdateProductGroupUser`
- _Request:_ UpdateProductUserModel { int userId; int productId; int groupId }
- _Response:_ 204

`GET /api/Membership/Users`
- _Request:_ No body.
- _Response:_ IEnumerable<UserDto>

### Flows (multi-step operations)

**Per-request authorization for a global (non-product) POST endpoint**
- _Trigger:_ Any HTTP POST to a controller inheriting BaseController, except where action has [AllowEveryone].
- _Steps:_
  1. ASP.NET pipeline: UseAuthentication (Program.cs:175) validates JWT and populates HttpContext.User claims.
  2. AuthorizationFilter.OnActionExecuting fires (AuthorizationFilter.cs:14, class-level via [AuthorizationFilter] on BaseController:7).
  3. Guard check (line 20): only POSTs are gated AND only when IsAllowEveryoneAttributeApplied is false. [AllowEveryone] methods (e.g. Authenticate, AuthenticateService, RefreshToken, LogOut, SSOLogin, SSOCallback) skip permission resolution entirely.
  4. permission = controller + 'controller/' + action, ALL lower-case implicit via route values (AuthorizationHelper.cs:30). E.g. POST /api/Build/BuildRecord -> 'buildcontroller/buildrecord'.
  5. currentUserId = ClaimHandler.GetLoggedInUserId() — parses ClaimTypes.NameIdentifier from JWT claims (ClaimHandler.cs:23-26).
  6. DB hit #1: membershipService.GetGroupsByUser(currentUserId) -> EF query: GroupUsers WHERE UserId=N INCLUDE Group INCLUDE GroupPermissions INCLUDE User (MembershipRepository.cs:632-641). Materializes user's global group memberships.
  7. ROOT bypass: if any of those groups has Name == 'ROOT' (case-sensitive string compare, AuthorizationFilter.cs:28), set HttpContext.Items['Authorized']=true and RETURN. No further checks.
  8. DB hit #2: membershipService.GetGroupsByPermission(permission) -> SELECT * FROM GroupPermissions WHERE Permission = @perm (MembershipRepository.cs:648-651). Note: case-sensitive equality — relies on DB collation default (Radar default = SQL_Latin1_General_CP1_CI_AS, i.e. case-INSENSITIVE).
  9. Loop: if any returned GroupPermission row has a GroupId matching any of the user's groups -> Authorized=true, return.
  10. If no global match AND action has [ProductAction] attribute -> just return (no ForbidResult), letting the ProductAction filter take over.
  11. If no global match AND no [ProductAction] -> context.Result = new ForbidResult() => HTTP 403.
- _Outputs:_ HttpContext.Items['Authorized']=true OR HTTP 403 ForbidResult. (Note: the 'allow access' return at the end (line 60-61) is reached only for non-POST methods OR [AllowEveryone] POSTs — it sets Authorized=true for those.)
- _Failure modes:_
  - User not in ROOT and not in any group with the resolved permission: 403 Forbid.
  - JWT claim missing NameIdentifier: ClaimHandler throws on int.Parse -> 500.
  - Repository returns empty for unknown permission string (typo): 403.
  - BUG-SHAPED: The fallback `return` at line 60 sets Items['Authorized']=true unconditionally for any non-POST request — which is fine because GETs are never gated; but this also means a non-POST that has [ProductAction] would be marked authorized without a product-id check. Currently no GET endpoints carry [ProductAction], so this is latent.

**Per-request authorization for a per-product POST endpoint ([ProductAction])**
- _Trigger:_ Any POST whose action method has [ProductAction(AuthorizationArgumentsType, propertyName)] attribute. Examples: BomController.Bom, MembershipController.AddUsersToProduct, MembershipController.UpdateProductGroupUser.
- _Steps:_
  1. First: AuthorizationFilter runs as in the previous flow. If the user is in ROOT or a global Group has the permission, Items['Authorized']=true is set.
  2. Then: ProductAction.OnActionExecuting fires (ProductAction.cs:16, method-level filter).
  3. IsAlreadyAuthorized check (line 22): reads HttpContext.Items['Authorized']. If true, the per-product check is SKIPPED — global permission wins.
  4. Else: GetProductIdByProductActionType(type, propertyName, context). This is a switch over AuthorizationArgumentsType enum (12 variants — see AuthorizationArgumentsType.cs:3-17 and AuthorizationHelper.cs:96-151).
  5. Argument extraction: reads the named property out of the action's bound model arguments via reflection (GetValueFromModelByPropertyName, AuthorizationHelper.cs:74-94). Walks context.ActionArguments.Values (the deserialized body / query / route models), finds the first one with a matching property (case-insensitive), returns its value. Throws PropertyInModelException if none found.
  6. If type != ProductIdInModel/ProductNameInModel, do a repository lookup to map the supplied id to a ProductId. E.g. BuildRecordIdInModel -> IBuildRepository.GetBuildRecordByBuildRecordId(id).ProductId; ComponentIdInModel -> componentRepository.getComponentById(id).ProductId; DockerImageIdInModel -> dockerImageRepository.GetProductIdForImage(id); ServerIdInModel -> productRepository.GetProductIdByServerId(id). Each lookup returns -1 on not-found.
  7. If productId == -1: respond 400 BadRequest with ErrorResponse 'Could not find the related product to check the permissions...'. Note: NOT a 403 or 404 — it's deliberately 400 so callers know the entity reference is invalid.
  8. permission = controller+action (same formula).
  9. DB hit: membershipService.GetProductGroupsByPermission(permission) -> SELECT ProductGroupPermissions WHERE Permission=@perm (MembershipRepository.cs:658-661).
  10. Loop: for each matching ProductGroupPermission, query ProductGroupUser WHERE ProductId=@pid AND ProductGroupId=@pgid AND UserId=@uid (MembershipRepository.cs:670-675). One DB hit per candidate ProductGroup.
  11. If any match found: return (no ForbidResult — implicitly authorized).
  12. Else: context.Result = new ForbidResult() => HTTP 403.
- _Outputs:_ Implicit allow OR HTTP 403 OR HTTP 400 (bad reference).
- _Failure modes:_
  - Bad reference (product/build/component not found): HTTP 400 with explicit error message — DISTINGUISHABLE from auth failure.
  - Reflection cannot find named property in any action arg model: PropertyInModelException thrown -> 500 unhandled (no specific catch in ExceptionHandlingMiddleware visible here).
  - User in product group but the group lacks the permission: 403.
  - User has the permission via a ProductGroup but is not bound to THIS product via ProductGroupUser: 403.
  - Performance: N+1 — one SELECT per matching ProductGroup. For permissions held by 1-3 groups this is fine; for a rare permission spread across many groups it's a linear scan.

**Login -> permission cache warm-up (UI client flow)**
- _Trigger:_ Radar UI on app load.
- _Steps:_
  1. POST /api/Membership/Authenticate (LDAP) OR AuthenticateService (service-account password) OR SAML SSO callback -> issues JWT.
  2. UI: GET /api/Membership/LoggedInUserPermissions -> returns UserPermissionsDto { isRoot, global, productGroups[{name, permissions, productIds}] }.
  3. Implementation (MembershipController.cs:696-733): claimHandler.GetLoggedInUserId(); membershipService.GetGroupsByUser(currentUserId) -> isRoot check; if not root: dedupe all GroupPermissions strings into 'global'; membershipService.GetProductGroupsByUserId(currentUserId) (MembershipRepository.cs:750-762, includes ProductGroupPermissions + ProductGroupUsers); for each product group, list its permissions and the productIds the user is bound to within it.
  4. UI uses this to enable/disable buttons; backend ALSO enforces per request (defense in depth).
- _Outputs:_ Client-side permission map. NOT cached server-side — each call hits the DB fresh.
- _Failure modes:_
  - User has many ProductGroupUsers (e.g. an admin across 50 products): the Include().ThenInclude() materializes the full graph each time — potential perf issue under load.
  - No invalidation hook: permission changes in DB take effect on next request, but the UI's cached copy is stale until the next /LoggedInUserPermissions call.

**Defaults reset / permission catalog sync**
- _Trigger:_ Manual DBA operation. Run after adding new endpoints OR when re-seeding a fresh Radar DB.
- _Steps:_
  1. Add new controller method with [HttpPost]. No code changes needed for it to BE a permission — GET /api/Membership/Permissions will pick it up via reflection on next call.
  2. BUT no Group has it yet, so only ROOT can call it.
  3. DBA opens Sql/PermissionsReset/Root.sql, adds the new '<controller>controller/<action>' line in alphabetical position, runs the script (DELETE FROM GroupPermissions WHERE GroupId=ROOT; INSERT all). Same for ProductAdmin.sql / ProductWrite.sql / GlobalProductWrite.sql / OrbitServiceAccounts.sql as appropriate.
  4. Alternative: call POST /api/Membership/AddPermissionsToGroup (or AddPermissionsToProductGroup) for each group needing the new perm — preserves existing rows (uses INSERT, throws on dup due to unique index).
- _Outputs:_ Updated [GroupPermissions] / [ProductGroupPermissions] rows.
- _Failure modes:_
  - Forgetting to update the SQL scripts means a fresh deploy won't have the new perm wired anywhere except ROOT (which is also seeded only if Root.sql is rerun).
  - EF Migrations do NOT seed any of these — verified by Grep across Migrations/: zero InsertData or 'ROOT' references in EF migration files.
  - Race: if you delete a permission then re-add via UI, GrantedBy/GrantedOn timestamps change. The SQL scripts hardcode GrantedBy=1 — assumes user id 1 exists and is an admin.

### Key files in radar-backend

- `c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Controllers/BaseController.cs` - Single line that turns on auth globally. Every controller inherits this. (`Lines 6-9: [ApiController][AuthorizationFilter][LogEnrichmentFilter] public abstract class BaseController : ControllerBase {}`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Filters/AuthorizationFilter.cs` - The global IActionFilter that runs on every controller action. Implements the ROOT-bypass + GroupPermission check + ProductAction-deferral algorithm. (`Lines 14-62 OnActionExecuting; line 20 POST-only gate + AllowEveryone check; lines 28-32 ROOT bypass; lines 35-49 global group permission loop; lines 51-55 product-action deferral; line 57 ForbidResult.`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Attributes/ProductAction.cs` - Method-level filter for per-product authorization. Constructor (AuthorizationArgumentsType type, string variableNameToCheck). (`Lines 11-12 primary ctor; lines 22 IsAlreadyAuthorized short-circuit; line 24 GetProductIdByProductActionType; lines 25-35 BadRequest on -1; lines 40-55 ProductGroup permission loop with per-iteration DB hit; line 56 ForbidResult.`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Attributes/AllowEveryone.cs` - Marker attribute on actions that should bypass permission resolution entirely (still requires [Authorize] for some, but no permission check). Used on Authenticate/SSO/RefreshToken/LogOut. (`Lines 3-6: [AttributeUsage(AttributeTargets.Method)] empty marker.`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Libraries/impl/AuthorizationHelper.cs` - Centralizes permission-string formation, attribute introspection, model-property reflection, and the entity->ProductId resolver switch. (`Line 30 GetPermission (route values join + 'controller/'); Lines 38-44 IsAlreadyAuthorized; Lines 51-55 / 62-66 IsAllowEveryone / IsProductActionAttribute via MethodInfo.GetCustomAttribute; Lines 74-94 reflection-based property extraction; Lines 96-151 12-case switch on AuthorizationArgumentsType; Lines 153-230 entity-specific ProductId resolvers via injected repositories.`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Libraries/IAuthorizationHelper.cs` - Interface contract. (`Lines 7-14: 5 methods - GetPermission, IsAlreadyAuthorized, IsAllowEveryoneAttributeApplied, IsProductActionAttributeApplied, GetProductIdByProductActionType.`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Models/Local/Security/AuthorizationArgumentsType.cs` - Enum of the 12 ways a ProductId can be referenced in a request body for ProductAction extraction. (`Lines 3-17: ProductIdInModel(0), BuildRecordIdInModel, ComponentIdInModel, ComponentConfigIdInModel, TestRecordIdInModel, InterOpTestRecordIdInModel, BuildSystemJobIdInModel, JobTriggerConfigIdInModel, ProductNameInModel, DockerImageIdInModel, SubscriptionInModel (NOTE: enum value exists but no case in the switch — see open_questions), ServerIdInModel.`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Security/impl/ClaimHandler.cs` - Reads JWT claims out of HttpContext.User. Used by every filter and controller to know who the caller is. (`Lines 23-26 GetLoggedInUserId (parses ClaimTypes.NameIdentifier); Lines 32-35 GetLoggedInUsername (ClaimTypes.Name); Lines 41-44 GetTokenId (ClaimTypes.Sid).`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Controllers/MembershipController.cs` - All 23 permission/group management endpoints. Including the reflection-based Permissions() catalog at lines 459-481 and the LoggedInUserPermissions() composite at lines 695-734. (`Lines 459-481 Permissions() reflection enumerator; Lines 695-733 LoggedInUserPermissions composite; Lines 538-606 AddUsersToProduct / RemoveUsersFromProduct (also call Jenkins UpdateUserRoles, gated by [ProductAction]); Lines 613-650 UpdateProductGroupUser (move user between product roles, gated by [ProductAction]).`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Services/impl/MembershipService.cs` - Thin service layer over MembershipRepository. Also embeds business rules: AdminWillExistAfterRemoval/Update; service-account auto-creation per product (GetServiceAccountForProduct, lines 493-519); LDAP / WWID-based EnsureUser. (`Lines 400-403 GetGroupsByUser; Lines 410-413 GetGroupsByPermission; Lines 420-423 GetProductGroupsByPermission; Lines 432-435 GetProductGroupUserByProductAndGroupAndUser; Lines 493-519 GetServiceAccountForProduct (auto-creates a per-product service account); Lines 10-11 of MembershipRepository: hard-coded constants PRODUCT_ADMIN_GROUP_NAME / PRODUCT_WRITE_GROUP_NAME.`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Repositories/impl/MembershipRepository.cs` - EF Core queries. All AsNoTracking. NO caching layer. (`Lines 632-641 GetGroupsByUser (Includes Group + GroupPermissions + User); Lines 648-651 GetGroupsByPermission (single WHERE); Lines 658-661 GetProductGroupsByPermission; Lines 670-675 GetProductGroupUserByProductAndGroupAndUser; Lines 750-762 GetProductGroupsByUserId (used by LoggedInUserPermissions); Lines 10-11 hard-coded PRODUCT_ADMIN_GROUP_NAME = 'PRODUCT ADMIN' / PRODUCT_WRITE_GROUP_NAME = 'PRODUCT WRITE'.`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Models/Entities/Group.cs` - Global user-group entity. PK Id, Name (max 50), IsRestricted bool, audit columns. (`Lines 9-42 partial class with FK collections to GroupPermissions and GroupUsers.`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Models/Entities/GroupPermission.cs` - Group <-> permission-string mapping. (`Line 9: [Index('GroupId','Permission', Name='IX_UniqueGroupPermission', IsUnique=true)]; Line 18: Permission StringLength 500.`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Models/Entities/ProductGroup.cs` - Per-product role template (PRODUCT ADMIN / PRODUCT WRITE). (`Lines 9-42 partial class.`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Models/Entities/ProductGroupPermission.cs` - ProductGroup <-> permission-string mapping. (`Line 9: [Index('ProductGroupId','Permission', Name='IX_UniqueProductGroupPermission', IsUnique=true)].`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Models/Entities/ProductGroupUser.cs` - Three-way join (User, ProductGroup, Product). The authoritative table for per-product authorization. (`Line 9: [Index('ProductId','ProductGroupId','UserId', Name='UQ_ProductGroupUsers', IsUnique=true)].`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Sql/PermissionsReset/Root.sql` - Hand-maintained DEFAULT permission set for the ROOT group. ROOT gets EVERY permission. Lines 9-125 enumerate 117 perm strings as of current commit. GrantedBy=1 hard-coded. (`Lines 4-5 lookup ROOT group id; Line 6 DELETE existing; Lines 7-126 INSERT 117 (controller/action) tuples.`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Sql/PermissionsReset/ProductAdmin.sql` - Default permission set for the PRODUCT ADMIN ProductGroup. 42 perms covering build mgmt, credential CRUD, docker image CRUD, membership-within-product, provisioning. (`Lines 4-5 lookup; Lines 8-50 perm inserts.`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Sql/PermissionsReset/ProductWrite.sql` - Default permission set for PRODUCT WRITE — what a build job's identity (service account) needs to write build records, BOM entries, test results, milestones, etc. 39 perms. (`Lines 8-48.`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Sql/PermissionsReset/GlobalProductWrite.sql` - Global group 'GLOBAL PRODUCT WRITE' — narrow set of build/test result perms granted globally (not per-product). 15 perms. (`Lines 4-5 group lookup by name 'GLOBAL PRODUCT WRITE'; Lines 8-24.`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Sql/PermissionsReset/OrbitServiceAccounts.sql` - Global group 'ORBIT SERVICE ACCOUNTS' — perms for orbit-pypeline / orbit-provisioner background calls. 37 perms. (`Lines 4-5 lookup; Lines 8-46.`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Migrations/20250808145157_InitialCreate.cs` - Creates Groups/GroupPermissions/GroupUsers/ProductGroups/ProductGroupPermissions/ProductGroupUsers tables and their unique indexes. Does NOT seed any rows (verified: no InsertData, no 'ROOT' string anywhere). (`Lines 524-545 Groups table; 612-633 ProductGroups; 772-792 GroupPermissions; 798-823 GroupUsers; 829-855 ProductGroupPermissions; 931-953 ProductGroupUsers; 2694-2716 unique permission indexes.`)
- `c:/Users/DeepanshuAggarwal/jarvis/repos/radar-backend/RadarBackend/Dependencies.cs` - DI wiring. All Scoped lifetime. (`Line 59 AddScoped<IAuthorizationHelper, AuthorizationHelper>; Line 61 AddScoped<IClaimHandler, ClaimHandler>; Line 108 AddScoped<IMembershipService, MembershipService>; Line 139 AddScoped<IMembershipRepository, MembershipRepository>.`)

### Open questions / things to verify

- AuthorizationArgumentsType has 12 enum values but AuthorizationHelper.GetProductIdByProductActionType switch only handles 11 — SubscriptionInModel (enum value 10) has no case and would fall through to default => productId=-1 => 400. Is this a latent bug or is SubscriptionInModel intentionally unused? Grep across controllers for SubscriptionInModel callers would confirm.
- Default group restriction (IsRestricted=true) for ROOT / PRODUCT ADMIN / PRODUCT WRITE / GLOBAL PRODUCT WRITE / ORBIT SERVICE ACCOUNTS is presumably set when those rows are first inserted, but the PermissionsReset SQL scripts only touch the *Permissions tables. Where does the initial Groups/ProductGroups INSERT with IsRestricted=true happen? Possibly a separate one-time SQL bootstrap script not present in this repo, or done by hand at first deploy. Confirming would matter for fresh-environment provisioning.
- MembershipController.AddUsersToProduct calls membershipRepository.AddUsersToProduct but I did not read that repo method end-to-end — it likely auto-assigns the user to a DEFAULT ProductGroup (probably PRODUCT WRITE). Confirming the default would let radar_grant_user_product_access know whether the second UpdateProductGroupUser call is needed for the WRITE case.
- The AuthorizationFilter.IsAllowEveryoneAttributeApplied null check inside IsAlreadyAuthorized returns false only if Items['Authorized'] is not set; a value of 'false' is treated as 'authorized'. Minor: today nothing sets it to false, but a future code change could create a bug. Worth flagging if we ever audit.
- GetProductGroupsByUserId returns Distinct() over ProductGroup, which collapses 'user is in ProductGroup PRODUCT WRITE for products 10 AND 20' into ONE ProductGroup row whose ProductGroupUsers includes both rows. LoggedInUserPermissions then filters by UserId — fine — but if a user is in 'PRODUCT ADMIN' for one product and 'PRODUCT WRITE' for another, the productIds[] under each group object is correctly per-group. Verified by reading lines 711-724 carefully.
- Permission string case-sensitivity: AuthorizationHelper.GetPermission returns lower-case-like strings (route value casing is preserved from attribute routing — typically PascalCase from method names). The reflection-based Permissions() catalog explicitly .ToLowerInvariant()s its output. So the seed scripts use lower-case. The runtime comparison context.RouteData.Values['action']?.ToString() will return WHATEVER routing case is — UNDOCUMENTED in this code path. If a controller registers a route with PascalCase explicitly, the comparison against lower-case DB rows would fail in a case-sensitive DB collation. Radar's default collation (SQL_Latin1_General_CP1_CI_AS) saves them. If anyone changes collation to _CS_AS or migrates DBs, gated POSTs will start 403'ing inexplicably. Should test/document.
- No request-level cache or distributed cache — every gated POST does 2-3 DB roundtrips on the hot path. Confirmed no IMemoryCache or IDistributedCache registrations in Dependencies.cs (already noted in CLAUDE.md). For an MCP that fan-outs many calls, this matters: latency adds up. Worth a cache-on-userId/permission cache eventually.
- Service-account permissions: GetServiceAccountForProduct (MembershipService.cs:493-519) creates a User row with IsServiceAccount=true and calls AddUsersToProduct with grantedBy=1, but does NOT join the account to any global group. So a per-product service account has only the implicit PRODUCT WRITE perms (assuming AddUsersToProduct defaults to PRODUCT WRITE). For long-lived non-product-scoped service accounts (orbit-pypeline etc.), they must be manually added to the ORBIT SERVICE ACCOUNTS Group via /AddUsersToGroup. Confirm this is the operational pattern.

---

## Server lifecycle (provisioning, configure, reboot, destroy, blue/green standby, script execution)

### Summary

A `Server` in Radar is a per-Product Jenkins-master VM whose lifecycle is brokered through RabbitMQ to `orbit-provisioner`. Radar **only publishes** (provision/configure/restart/destroy queues) and **only receives status callbacks** via `ProvisioningController.Success/Error`; it never directly talks to GCP. The state machine drives everything: at least 7 named statuses (`None`, `Configuring`, `Ready`, `Standby`, `Restarting`, `Error`, `Terminating`) gate every action. Blue/green failover is enforced by a unique index `(ProductId, Active)` and is implicit — provisioning a new `Active=true` server destroys the prior active one; provisioning `Active=false` creates a standby that gets promoted via `ProvisioningService.Activate` *internally* during `ReconfigureServer`. There is **no drift-detection job and no health endpoint** — Radar trusts the provisioner's callbacks as the source of truth.

### Entities

**Server** (`RadarBackend/Models/Entities/Server.cs:1-72`)
- _Purpose:_ One row = one Jenkins-master VM for one product. There can be at most one Active row per product (unique index IX_Servers_Active_Products on (ProductId, Active))
- _Fields:_ `Id (PK)`, `Ip (45-char, nullable)`, `VmName (100-char, NOT NULL since migration ServerVmNameIsNotNull)`, `VmSize (6-char)`, `ServerImageType (=template name, 100)`, `ServerImageVersion (50)`, `Status (FK -> ServerStatus.Id)`, `Active (bool)`, `Token (40-char, nullable, ASCII)`, `ProductId (FK)`, `CreatedBy/UpdatedBy/CreatedOn/UpdatedOn`
- _FKs:_ `ProductId -> Products.ProductId`, `Status -> ServerStatus.Id`, `CreatedBy/UpdatedBy -> Users.Id`
- _Lifecycle:_ INSERT in ProvisioningRepository.CreateServer with Status=None. UPDATE only via UpdateServerStatus (called by provisioner callback). DELETE in ProvisioningRepository.DeleteServer during DestroyServer flow. There is no soft-delete; row is fully removed. Token is set lazily by JenkinsService.GetJenkinsToken on first Jenkins call after provisioning (cached in this column until DELETE).

**ServerStatus** (`RadarBackend/Models/Entities/ServerStatus.cs:1-20`)
- _Purpose:_ Lookup table for server lifecycle states. ID-stable; rows added by migrations only.
- _Fields:_ `Id (PK)`, `Status (45-char)`
- _Enums/statuses:_
  - None — set at INSERT (server row exists in DB, provision message published to RabbitMQ, but provisioner hasn't started reporting back yet)
  - Configuring — set after Reconfigure publish, OR after orbit-provisioner reports it from the configure stage. Required precondition for CreateJobsForProduct.
  - Ready — happy steady state. Required for: Reboot, RunScript, Update product short name, replacing an Active server via new Provision
  - Standby — server is Active=false and was provisioned as a blue/green alternate. Allowed precondition for Reconfigure (which auto-promotes via Activate)
  - Restarting — set right after Reboot publishes the `restart` RabbitMQ message; cleared by provisioner Success callback flipping it back to Ready
  - Error — terminal-ish; only states that allow replacement-provisioning are ready+error. Set by ProvisioningController.Error callback or by direct provisioner Success with Status='Error'
  - Terminating — set as the very first step of DestroyServer (added in migration AddTerminatingServerStatus, RadarBackend/Migrations/20260413110138_AddTerminatingServerStatus.cs:13). The row is then deleted after the DELETE message is published, so this status is briefly observable.
- _Lifecycle:_ Static; new values are added by Migration.Sql `INSERT INTO ServerStatus(Status) VALUES(...)`.

**ServerLogging** (`RadarBackend/Models/Entities/ServerLogging.cs:1-31`)
- _Purpose:_ Append-only audit log per server. Every Info/Warn/Error from ProvisioningService.Log(...), plus the initial 'Initialized server.' entry from CreateServer.
- _Fields:_ `ServerLogId (PK)`, `Id (FK -> Server.Id, named `Id` confusingly)`, `Type (Info/Warn/Error)`, `Operation (45-char: create, destroy, reboot, reconfigure, renaming, terminating)`, `Message`, `CreatedOn`
- _FKs:_ `Id -> Server.Id (cascade on parent delete unclear — see open_questions)`
- _Lifecycle:_ INSERT-only via ProvisioningRepository.UpdateProvisioningLog. Surface to UI through ServerDto.Logs (ordered descending by Timestamp).

**JenkinsScript** (`Referenced from RadarBackend/Repositories/impl/ServerRepository.cs:41-53; entity not opened here`)
- _Purpose:_ Reusable Groovy scripts stored in DB, looked up by name, executed by /Server/RunScript on a product's Jenkins script console.
- _Fields:_ `Id (PK)`, `Name`, `Script (the Groovy body, with `<%param>` placeholders)`
- _Lifecycle:_ Static admin-managed table. Scripts use `<%name>` syntax for parameters; ServerService.GetScriptParameters extracts them by regex.

**JenkinsScriptRecord** (`Referenced from RadarBackend/Services/impl/ServerService.cs:42-50`)
- _Purpose:_ Audit log of every RunScript invocation.
- _Fields:_ `ServerId`, `ScriptId`, `Time`
- _Lifecycle:_ INSERT-only after a successful Jenkins script execution in RunScript.

### Endpoints

| Method | Path | Purpose | Auth | Callers | Prerequisites |
|---|---|---|---|---|---|
| POST | `POST /api/Provisioning/Provision` | Create a new Jenkins server VM for a product. Validates template+version, validates VM size against product MaxVmsize, destroys an existing active server if Active=true, then publishes to the `provision` RabbitMQ queue. Returns the created ServerDto. | [Authorize] + [ProductAction(ProductIdInModel, 'ProductId')] | Radar UI (product onboarding flow); orbit-pypeline indirect via radar CLI | Product must exist; GET /api/Provisioning/Templates to pick a valid template/version; Server status must be 'ready' or 'error' if replacing an existing Active server |
| POST | `POST /api/Provisioning/BulkProvision` | Fire-and-forget bulk provision via IBackgroundWorker.Enqueue. No response body; each item runs sequentially in a hosted background queue. | [Authorize] (NO ProductAction filter — broad permission) | Radar UI admin tools | - |
| POST | `POST /api/Provisioning/Destroy` | Tear down a server. Sets status=Terminating, runs TerminateInstance.groovy on Jenkins (quiet-down + cancel builds + remove nodes + terminate k8s pods), cancels all in-flight BuildRecords, calls NPS freeLease per cancelled build, evicts product from reverse-proxy cache, deletes the Server row, then publishes `destroy` to RabbitMQ. | [Authorize] + [ProductAction(ServerIdInModel, 'ServerId')] | Radar UI | Server must exist and have a non-empty VmName |
| POST | `POST /api/Provisioning/BulkDestroy` | Background-worker enqueue of per-id Destroy. No ProductAction filter. | [Authorize] | Radar UI admin | - |
| POST | `POST /api/Provisioning/Reboot` | Reboot an existing server. Requires status=='ready' AND both VmName and Ip populated. Publishes to `restart` RabbitMQ queue, sets status=Restarting. | [Authorize] + [ProductAction(ServerIdInModel, 'ServerId')] | Radar UI | server.Status=='ready'; server.Ip != null; server.VmName != null |
| POST | `POST /api/Provisioning/BulkReboot` | Background bulk reboot. | [Authorize] | Radar UI | - |
| POST | `POST /api/Provisioning/Reconfigure` | Re-apply configure.py to an existing server. If server.Active==false: promote it first by calling Activate (deletes all other servers for the product, sets server.Active=true). Then requires status in (ready, standby). Sends `configure` RabbitMQ message with Action='CONFIGURE' (if was standby) or 'RECONFIGURE' (if was ready). Sets status to Configuring. | [Authorize] + [ProductAction(ServerIdInModel, 'ServerId')] | Radar UI; also internal during ProductController.Update when product short name changes (uses Action='RENAME') | server.Ip != null; status in {ready, standby} |
| POST | `POST /api/Provisioning/BulkReconfigure` | Background bulk reconfigure. | [Authorize] | - | - |
| GET | `GET /api/Provisioning/Server` | Fetch one ServerDto by ServerId (NOT productId — that's ProductController.Server). | [Authorize] | - | - |
| GET | `GET /api/Provisioning/Templates` | Proxies to orbit-provisioner GET {ProvisionerApiUrl}/image/all (auth: ProvisionerApiToken). Returns each VM template with separate Snapshots[] and Released[] version lists. Used by the Provision dropdown. | [Authorize] | - | - |
| GET | `GET /api/Provisioning/GetActiveVMs` | Return raw list of VmName strings for every Server where Active=true and VmName!=null. No product info attached — designed to be diff'd against actual GCP inventory by an external tool. | [Authorize] | - | - |
| POST | `POST /api/Provisioning/Success` | CALLBACK FROM orbit-provisioner. Updates server Status + Ip + VmName based on a finished provisioner operation. This is the only mutation path used by the orbit-provisioner service to mark a server Ready/Standby/etc. Idempotent updates per field. | [Authorize] — typically called with the provisioner's service-account JWT | orbit-provisioner (dotnet/golang service in GCP) — at the end of provision, configure, reboot, destroy operations | - |
| POST | `POST /api/Provisioning/Error` | CALLBACK FROM orbit-provisioner — writes an Error entry to ServerLogging and then forces status='Error' via UpdateServerStatus. | [Authorize] | orbit-provisioner | - |
| POST | `POST /api/Server/RunScript` | Run a named, pre-stored Groovy script (from `JenkinsScripts` table) on the product's Jenkins server's script console. Resolves placeholders `<%paramName>` from the request's Parameters dict, wraps in try/catch that JSON-encodes any exception, executes via JenkinsService.Execute -> ApiUtils.JenkinsRequestApiHelperWithScript -> POST to `{ReverseProxy}/product/{shortName}/scriptText`. Records JenkinsScriptRecord row. | [Authorize] | - | Script must exist in JenkinsScripts table; Product status must be 'ready'; All <% placeholders must be present in Parameters |
| GET | `GET /api/Server/GetScripts` | List all stored Jenkins scripts plus the parameters each one accepts (extracted via regex `<%.*?>` from the script body). | [Authorize] | - | - |
| POST | `POST /api/Server/BulkRunScript` | Parallel.ForEach with **MaxDegreeOfParallelism=16**, one IServerService scope per thread (DbContext is not thread-safe), aggregates results into a ConcurrentBag. Exceptions are swallowed per product and returned in the response as `{error, productId}`. Same script-resolution rules as RunScript. | [Authorize] (no ProductAction filter) | - | - |
| GET | `GET /api/Product/Server` | Look up the Active server for a product. (Companion to /Provisioning/Server which looks up by serverId.) | [Authorize] | - | - |
| GET | `GET /api/Product/Servers` | Returns every ServerDto across all products. Used by the Radar UI 'Servers' admin grid. | [Authorize] | - | - |
| POST | `POST /api/Product/CreateJobsForProduct` | **The Configuring->Ready hand-off**. After orbit-provisioner finishes provisioning (status=Configuring), this iterates every ComponentConfig of the product, calls JenkinsService.CreateRootFolder + CreateFolder per component, then CreatePath per BuildSystemJob to materialise the Jenkins folder tree and job XMLs (from Launchpad/git_pipeline.xml etc.). Only legal when status=='configuring'. Does NOT change status itself — orbit-provisioner is expected to call /Provisioning/Success with Status=Ready after this completes. | [Authorize] + [ProductAction(ProductIdInModel, 'ProductId')] | - | status=='configuring' (will throw InvalidServerStatusException otherwise) |

#### Request / response shapes

`POST POST /api/Provisioning/Provision`
- _Request:_ ProvisionProductModel { Active: bool, ProductId: int, TemplateName: string, TemplateVersion: string, VMSize: string }
- _Response:_ ServerDto (Id, ServerId, ProductId, ProductShortName, ProductLongName, TemplateName, TemplateVersion, VMSize, IP, VMName, Status, Url, Active, CreatedOn, Logs[])

`POST POST /api/Provisioning/BulkProvision`
- _Request:_ ProvisionProductsModel { ProductIds: int[], TemplateName, TemplateVersion, VMSize, Active }
- _Response:_ 204 No Content

`POST POST /api/Provisioning/Destroy`
- _Request:_ ActionByServerId { ServerId: int }
- _Response:_ 204 No Content

`POST POST /api/Provisioning/BulkDestroy`
- _Request:_ ActionByServerIds { ServerIds: int[] }
- _Response:_ 204

`POST POST /api/Provisioning/Reboot`
- _Request:_ ActionByServerId { ServerId }
- _Response:_ 204

`POST POST /api/Provisioning/BulkReboot`
- _Request:_ ActionByServerIds
- _Response:_ 204

`POST POST /api/Provisioning/Reconfigure`
- _Request:_ ActionByServerId
- _Response:_ 204

`POST POST /api/Provisioning/BulkReconfigure`
- _Request:_ ActionByServerIds
- _Response:_ 204

`GET GET /api/Provisioning/Server`
- _Request:_ ?serverId=<int>
- _Response:_ ServerDto

`GET GET /api/Provisioning/Templates`
- _Request:_ (none)
- _Response:_ VMTemplate[] { Name, Snapshots: string[], Released: string[] }

`GET GET /api/Provisioning/GetActiveVMs`
- _Request:_ (none)
- _Response:_ string[]

`POST POST /api/Provisioning/Success`
- _Request:_ ProvisioningStatusModel { Id: int, Status: string (required), Operation: string (required), VmName?: string, Ip?: string }
- _Response:_ 204

`POST POST /api/Provisioning/Error`
- _Request:_ ProvisioningLogModel { Id: int, Operation: string, Message: string }
- _Response:_ 204

`POST POST /api/Server/RunScript`
- _Request:_ ServerScriptModel { ProductId: int, ScriptName: string, Parameters: Dictionary<string,string> }
- _Response:_ JenkinsResponse { productId, error?, ... } (JSON-deserialized from Jenkins script output)

`GET GET /api/Server/GetScripts`
- _Response:_ JenkinsScriptDto[] { Name, Parameters: string[] }

`POST POST /api/Server/BulkRunScript`
- _Request:_ ServersScriptModel { ScriptName, Parameters, ProductIds: int[] (min 1) }
- _Response:_ JenkinsResponse[] — one per ProductId

`GET GET /api/Product/Server`
- _Request:_ ?productId=<int>
- _Response:_ ServerDto

`GET GET /api/Product/Servers`
- _Response:_ ServerDto[]

`POST POST /api/Product/CreateJobsForProduct`
- _Request:_ ActionByProductIdModel { ProductId }
- _Response:_ 204

### Flows (multi-step operations)

**Provision new active server (greenfield)**
- _Trigger:_ POST /api/Provisioning/Provision with Active=true (UI button)
- _Steps:_
  1. ProvisioningService.ProvisionServer (RadarBackend/Services/impl/ProvisioningService.cs:187)
  2. Validate template via ApiUtils.GetVmTemplates (GET {ProvisionerApiUrl}/image/all)
  3. Validate VMSize <= product.MaxVmsize via SystemService.GetEnumeratesByDomain
  4. If existing Active server exists and its status in {ready, error}: ReverseProxyService.EvictProductFromCache, then await DestroyServer(existingServerId, username) — see Destroy flow
  5. Construct vmName = 'orbit-jenkins-' + sanitized(productShortName) + '-' + UTC timestamp
  6. ProvisioningRepository.CreateServer -> INSERT Servers (Status=None, Active=model.Active) + INSERT ServerLogging('Initialized server.')
  7. MembershipService.GetServiceAccountForProduct -> TokenService.GetToken (non-expiring service-account JWT)
  8. MessageQueue.ProvisionServerAsync -> RabbitMQ queue 'provision' with ProvisionMessage{RequestId,Id,VMName,ProductName,ProductId,VMSize,Token,Action='PROVISION',Name=TemplateName,Version=TemplateVersion,Active}
  9. Return GetServerByProduct(productId) DTO (status will still be 'None' immediately after call)
- _Outputs:_ Server row exists with Status=None and Active=true; RabbitMQ provision message queued; orbit-provisioner is expected to call /Provisioning/Success with progressive status updates (Configuring -> Ready) and finally invoke /Product/CreateJobsForProduct + /Provisioning/Success(Ready).
- _Failure modes:_
  - BadRequestException: invalid template name/version, invalid VMSize, VMSize above product.MaxVmsize
  - InvalidServerStatusException if active server is not in {ready, error}
  - NotFoundException: product not found

**Provision standby (blue/green warm spare)**
- _Trigger:_ POST /api/Provisioning/Provision with Active=false
- _Steps:_
  1. Same validations as above
  2. Branch `if (server != null && model.Active)` evaluates FALSE — existing active server is NOT destroyed
  3. INSERT new Server row with Active=false
  4. Publish to RabbitMQ 'provision' with Active=false
- _Outputs:_ Two Server rows exist for the same ProductId — one Active=true, one Active=false (unique index allows this because the index is on (ProductId, Active) as a composite — only ONE Active=true is allowed). Standby's final reported status from orbit-provisioner is conventionally 'Standby'.
- _Failure modes:_
  - UNIQUE constraint violation if more than one Active=false row already exists (this constraint is strict, so warm-spares are at most one per product)

**Promote standby to active (the blue/green 'Promote')**
- _Trigger:_ POST /api/Provisioning/Reconfigure with a serverId whose Server.Active=false (status=Standby)
- _Steps:_
  1. ProvisioningService.ReconfigureServer (RadarBackend/Services/impl/ProvisioningService.cs:298)
  2. Detect !server.Active -> call ProvisioningService.Activate(serverId, productId, username) (line 311)
  3. Activate: iterate ALL other Server rows for the product (productService.GetServers) and DestroyServer each one — synchronously, one at a time (RadarBackend/Services/impl/ProvisioningService.cs:39-52)
  4. After siblings destroyed, ProvisioningRepository.Activate flips this row's Active=true
  5. Status precondition revalidated (must be ready or standby — now 'standby')
  6. MessageQueue.ReconfigureServerAsync to 'configure' queue with Action='CONFIGURE' (because was standby)
  7. UpdateServerStatus(Configuring)
- _Outputs:_ One Server row for product; was Active=false now Active=true; status transitions Standby -> Configuring -> Ready (last step by provisioner callback).
- _Failure modes:_
  - If one of the sibling DestroyServer calls fails (VmName null, etc.), the loop aborts mid-way and the database is in an inconsistent state — manual cleanup required
  - If status is not in {ready, standby} after Activate, the reconfigure publish never happens

**Destroy server**
- _Trigger:_ POST /api/Provisioning/Destroy
- _Steps:_
  1. ProvisioningService.DestroyServer (RadarBackend/Services/impl/ProvisioningService.cs:129)
  2. Set status='Terminating' (via UpdateServerStatus)
  3. Read Scripts/TerminateInstance.groovy from disk -> JenkinsService.Execute on the product (puts Jenkins into quiet mode, cancels build queue, force-interrupts executors, terminates k8s pods, removes build nodes)
  4. BuildService.CancelAllBuildsForProduct -> mark in-flight BuildRecords as Cancelled
  5. For each cancelled build: ApiUtils.NpsFreeLease -> GET {CDA_URL}/Services/Provisioning/CDAAPI/freeLease?jobGuid=... (basic auth: integrationConfiguration.CdaUsername/Password)
  6. ReverseProxyService.EvictProductFromCache -> {JenkinsReverseProxy}:9999/product/{shortName}/
  7. ProvisioningRepository.DeleteServer -> DELETE FROM Servers (Token + ServerLogging FK references go with it depending on cascade — see open_questions)
  8. MessageQueue.DestroyServerAsync -> RabbitMQ queue 'destroy' with OperationMessage{RequestId,Id,VMName}
- _Outputs:_ Server row gone, Jenkins is quiesced/torn-down, builds cancelled, NPS leases freed, RabbitMQ destroy message published. orbit-provisioner is expected to actually delete the GCP VM and is NOT expected to call back to Radar (the row no longer exists).
- _Failure modes:_
  - BadRequestException if VmName empty
  - If the row is deleted but the RabbitMQ message fails to publish, the VM is orphaned in GCP — no compensating action

**Reconfigure existing active server**
- _Trigger:_ POST /api/Provisioning/Reconfigure with serverId of an Active server
- _Steps:_
  1. Status must be 'ready' (Standby branch handled by promote flow)
  2. MessageQueue.ReconfigureServerAsync to 'configure' queue with Action='RECONFIGURE'
  3. UpdateServerStatus(Configuring)
- _Outputs:_ RabbitMQ configure message published; provisioner re-runs configure.py and callbacks Status=Ready.
- _Failure modes:_
  - Ip null -> BadRequest
  - Status not in {ready, standby} -> InvalidServerStatusException

**Reconfigure due to product short-name change (RENAME)**
- _Trigger:_ POST /api/Product/Update with a new ShortName for an existing product that already has a Ready server
- _Steps:_
  1. ProductController.Update (RadarBackend/Controllers/ProductController.cs:140) validates name changes and User_warned flag
  2. JenkinsService.RenameFolder on the existing Jenkins folder
  3. UpdateProduct in DB
  4. ReverseProxyService.EvictProductFromCache(oldName)
  5. ProvisioningService.LogInfo('renaming', ...)
  6. ProvisioningService.UpdateServerStatus(Operation='renaming', Status='Configuring')
  7. MessageQueue.ReconfigureServerAsync(..., Action='RENAME')
- _Outputs:_ Folder renamed on Jenkins, server status=Configuring, RabbitMQ 'configure' message with Action='RENAME' so provisioner can update internal mappings.
- _Failure modes:_
  - ConflictException if user not warned about restart
  - InvalidServerStatusException if status not in {none, ready}

**Reboot server**
- _Trigger:_ POST /api/Provisioning/Reboot
- _Steps:_
  1. Validate status=='ready', VmName!=null, Ip!=null
  2. MessageQueue.RebootServerAsync -> 'restart' queue with OperationMessage{RequestId,Id,VMName}
  3. UpdateServerStatus(Restarting)
- _Outputs:_ Status=Restarting; provisioner reboots VM and posts back Status=Ready via /Provisioning/Success.
- _Failure modes:_
  - BadRequestException if VmName or Ip null
  - InvalidServerStatusException if status != 'ready' (note: stricter than Reconfigure which allows standby)

**Provisioner -> Radar status callback**
- _Trigger:_ orbit-provisioner POST /api/Provisioning/Success (or /Error)
- _Steps:_
  1. ProvisioningController.Success (RadarBackend/Controllers/ProvisioningController.cs:53)
  2. ProvisioningService.UpdateServerStatus (RadarBackend/Services/impl/ProvisioningService.cs:78)
  3. Diff-then-log: per field (Status, Ip, VmName) only logs+writes if changed
  4. ProvisioningRepository.UpdateServerStatus -> resolve Status text to ServerStatus.Id, UPDATE Servers
- _Outputs:_ Servers row reflects the provisioner's view of reality. ServerLogging gets one Info row per changed field.
- _Failure modes:_
  - NotFoundException if server.Id doesn't exist (orbit-provisioner referencing a deleted row)
  - BadRequestException if Status is not a known value in ServerStatus lookup

**Configuring -> Ready hand-off**
- _Trigger:_ After ProvisioningController.Success sets status='Configuring' on a freshly provisioned VM, orbit-provisioner is expected to call POST /api/Product/CreateJobsForProduct, then POST /api/Provisioning/Success with Status='Ready'
- _Steps:_
  1. ProductController.CreateJobsForProduct (RadarBackend/Controllers/ProductController.cs:318): requires status=='configuring'
  2. ProductService.CreateJobsForProduct (RadarBackend/Services/impl/ProductService.cs:136)
  3. JenkinsService.CreateRootFolder -> POST {ReverseProxy}/product/{shortName}/createItem?name=... with Launchpad/folder.xml
  4. For each ComponentConfig: CreateFolder + for each BuildSystemJob -> CreatePath (renders job XML from Launchpad/git_pipeline.xml or github_mb_pipeline.xml or git_mb_pipeline.xml)
  5. When done, orbit-provisioner posts /Provisioning/Success with Status='Ready'
- _Outputs:_ Jenkins folder tree and all jobs materialised; status transitions Configuring -> Ready.
- _Failure modes:_
  - InvalidServerStatusException if called when status != 'configuring' (i.e. the provisioner forgot to set it, or called twice)
  - If a partial job-creation failure occurs, status stays Configuring forever (no automatic cleanup)

**Run script on Jenkins script console**
- _Trigger:_ POST /api/Server/RunScript
- _Steps:_
  1. ServerService.RunScript (RadarBackend/Services/impl/ServerService.cs:123)
  2. Resolve script by name; verify all <%param> placeholders are present in Parameters; substitute
  3. Wrap body in try/catch that JSON-encodes any thrown exception (TryCatchScriptWrapper)
  4. Verify product status == 'ready'
  5. JenkinsService.Execute -> ApiUtils.JenkinsRequestApiHelperWithScript -> POST {ReverseProxy}/product/{shortName}/scriptText with basic auth (uses cached server.Token via GetJenkinsToken; fetches a new one from Jenkins user/token endpoint if absent and saves to Server.Token)
  6. INSERT JenkinsScriptRecord
  7. Deserialize Jenkins response into JenkinsResponse; if deserialize fails, swallow into JenkinsResponse.error
- _Outputs:_ Script ran on Jenkins script console as the Orbit service account; audit row created.
- _Failure modes:_
  - NotFoundException: script or product not found
  - BadRequestException: missing parameter
  - InvalidServerStatusException: status not 'ready'
  - Unsafe-ish: script body can execute arbitrary Groovy on Jenkins master — script library is the only allow-list

**Bulk run script (16-wide parallel)**
- _Trigger:_ POST /api/Server/BulkRunScript
- _Steps:_
  1. ServerController.BulkRunScript (RadarBackend/Controllers/ServerController.cs:60)
  2. Parallel.ForEach with MaxDegreeOfParallelism=16
  3. Per item: serviceProvider.CreateScope -> resolve fresh IServerService (DbContext is not thread-safe), call RunScript, catch all exceptions into JenkinsResponse.error
  4. Aggregate into ConcurrentBag, return as list
- _Outputs:_ List of JenkinsResponse, one per ProductId. Order not guaranteed (ConcurrentBag).
- _Failure modes:_
  - Per-product failures appear as {error, productId} entries — request itself never throws
  - No global timeout — a hung Jenkins cluster can block up to 16 threads indefinitely

### Key files in radar-backend

- `RadarBackend/Controllers/ProvisioningController.cs` - REST surface for provision/destroy/reboot/reconfigure + provisioner Success/Error callbacks + Templates + GetActiveVMs (`Provision:128, Destroy:97, Success:53, Error:67, Reboot:180, Reconfigure:210, BulkProvision:140 (uses IBackgroundWorker.Enqueue)`)
- `RadarBackend/Controllers/ServerController.cs` - Script execution surface (single + bulk parallel), GetScripts catalog (`RunScript:35, GetScripts:43, BulkRunScript:60 (MaxDegreeOfParallelism=16, per-thread DI scope)`)
- `RadarBackend/Controllers/ProductController.cs` - Hosts CreateJobsForProduct (Configuring->Ready hand-off) and Product/Server lookup, plus the rename path that publishes Action='RENAME' (`Update:140 (rename path that goes through ReconfigureServerAsync with Action='RENAME'), CreateJobsForProduct:318 (requires status=='configuring'), Server:288, Servers:338`)
- `RadarBackend/Services/impl/ProvisioningService.cs` - All lifecycle business logic + RabbitMQ publishes + log writes (`Activate:39 (destroys siblings then flips Active), ProvisionServer:187, DestroyServer:129, ReconfigureServer:298 (auto-Activate when !server.Active), RebootServer:353, UpdateServerStatus:78 (diff-then-update per field)`)
- `RadarBackend/Services/impl/ServerService.cs` - Script execution: regex param extraction, try/catch wrapping, JenkinsService dispatch (`RunScript:123, TryCatchScriptWrapper:96, GetScriptParameters:58 (regex `<%.*?>`)`)
- `RadarBackend/Services/impl/JenkinsService.cs` - Reverse-proxy URL builder, Jenkins folder/job CRUD, script execution wrapper, ON-DEMAND token cache via GetJenkinsToken (`GetServerUrl:28, Execute:207, GetJenkinsToken:295 (lazy: fetch + crumb + token via authConfiguration.OrbitServiceAccountName, save to Server.Token), TriggerBuild:256 (uses Scripts/ScheduleBuild.groovy)`)
- `RadarBackend/Queue/impl/MessageQueue.cs` - RabbitMQ publisher — 4 queues with exact JSON shapes (`WriteMessageAsync:21 (channel.QueueDeclareAsync then BasicPublishAsync, NO publisher confirms), DestroyServerAsync:37 (queue 'destroy'), ProvisionServerAsync:62 (queue 'provision'), RebootServerAsync:99 (queue 'restart'), ReconfigureServerAsync:121 (queue 'configure')`)
- `RadarBackend/Repositories/impl/ProvisioningRepository.cs` - EF data layer for Server CRUD (`CreateServer:87 (forces Status=None, INSERTs initial 'Initialized server.' log), DeleteServer:76, UpdateServerStatus:52 (resolves status text to ServerStatus.Id), Activate:13 (just flips Active=true on a single row), GetServerStatus:35 (.ToLower() — status comparisons in code are lowercased)`)
- `RadarBackend/Repositories/impl/ServerRepository.cs` - Token cache and JenkinsScript lookup (`GetServerToken:13 (per product, only Active server's Token), AddTokenToServer:24`)
- `RadarBackend/Models/Entities/Server.cs` - Server entity — note `[Index('ProductId', 'Active', Name='IX_Servers_Active_Products', IsUnique=true)]` at line 9 is what enforces the blue/green '1 active per product' rule
- `RadarBackend/Models/Entities/ServerStatus.cs` - Lookup table; values seeded outside the migration history except Terminating
- `RadarBackend/Models/Local/Provision/Messages/ProvisionMessage.cs + OperationMessage.cs + ReconfigureMessage.cs` - Exact wire shapes published to RabbitMQ. Inheritance: OperationMessage < ReconfigureMessage < ProvisionMessage
- `RadarBackend/Scripts/TerminateInstance.groovy` - The Groovy that gets run on Jenkins right before a Destroy publish — puts Jenkins into quiet-down, clears queue, interrupts executors, terminates k8s pods, removes build nodes
- `RadarBackend/Exceptions/impl/InvalidServerStatusException.cs` - Standard 400 error for any operation called against the wrong status. Special-cases 'none' to 'no server provisioned' message
- `RadarBackend/Migrations/20260413110138_AddTerminatingServerStatus.cs` - The only migration that seeds a ServerStatus value (Terminating). Others are pre-existing legacy data
- `RadarBackend/Migrations/20260514181629_ServerVmNameIsNotNull.Designer.cs` - Recent migration that made VmName NOT NULL — every new server has a name from CreateServer; provisioner can update via Success callback
- `RadarBackend/Libraries/impl/ApiUtils.cs` - HTTP wrappers, including GetVmTemplates which calls orbit-provisioner directly (not via RabbitMQ): GET {ProvisionerApiUrl}/image/all with bearer ProvisionerApiToken (`GetVmTemplates:578`)
- `RadarBackend/Services/impl/ReverseProxyService.cs` - Evicts a per-product entry from the reverse proxy's URL cache on port 9999 (`EvictProductFromCache:12`)
- `RadarBackend/Dependencies.cs` - IProvisioningService, IServerService, IMessageQueue, IReverseProxyService all registered Scoped (lines 72, 73, 112, 114, 116); IMessageQueueConnectionProvider singleton
- `RadarBackend/Libraries/impl/BackgroundWorker.cs` - IHostedService that drains a queue of Func<IServiceProvider, Task> work items — used by all Bulk* provisioning endpoints. Not a drift detector — just a fire-and-forget worker

### Open questions / things to verify

- Where do the non-Terminating ServerStatus rows (None, Configuring, Ready, Standby, Restarting, Error) get seeded? Not in any migration in this repo. Probably pre-existing in the legacy MSSQL DB that the InitialCreate migration baselined on top of. A fresh DB created from migrations alone would only have 'Terminating'.
- Does ServerLogging cascade-delete with its parent Server? DeleteServer calls context.Servers.Remove without explicitly removing ServerLoggings; depends on FK config in the InitialCreate migration (FK_ServerLogging_Id was not opened in this dive).
- What exactly does Jenkins return at /scriptText? RunScript expects JSON to deserialize into JenkinsResponse. Anything that prints non-JSON is caught and surfaced as JenkinsResponse.error — silently swallowing legitimate stdout. Worth verifying with a real Jenkins call.
- Server.Token caching has no invalidation. If the Jenkins server's API token is revoked externally, every subsequent Radar->Jenkins call will 401 with no auto-recovery. There is no 'rotate token' endpoint.
- How does orbit-provisioner authenticate its callback to /Provisioning/Success and /Error? Both are [Authorize]; presumably uses a long-lived service-account JWT minted via IssueToken. Not enforced via a separate role.
- MessageQueue.WriteMessageAsync opens a NEW connection+channel per message (await using var connection = await provider.GetConnectionAsync()). Is the IMessageQueueConnectionProvider actually pooling? If not, this is one TCP handshake per provision/destroy/etc. Worth confirming MessageQueueConnectionProvider behavior.
- There is no /Server/{id}/Logs endpoint — server logs only come piggy-backed inside ServerDto.Logs. For tailing during a long-running provision, the caller must poll the full ServerDto. An efficient log-only endpoint would help the MCP.
- No status-transition validator. Code uses ad-hoc `if (status != 'ready')` etc. There is no central allowed-transitions table — adding a new status (e.g. for a maintenance mode) means hunting every condition in ProvisioningService + ProductController + ServerService.
- Activate's sibling-destroy loop is sequential and not transactional. If a Reconfigure-with-promote partway through fails after destroying server A but before flipping server B's Active flag, the product is left with zero servers and no automatic rollback. A dedicated 'Promote' endpoint with an atomic SQL transaction would be safer.

---

## BuildSystem / ComponentConfig catalog (configuration plane)

### Summary

The configuration plane defines WHAT gets built, in a strict 4-level hierarchy: Product -> ComponentConfig -> BuildSystemJob -> (optional) JobTriggerConfig + per-Component versions. ComponentConfig is the build-target catalog row (short/long name + whitelist policy + Active flag); BuildSystemJob is the Jenkins-job definition (SCM provider, repo coordinates, PR/branch discovery rules, polling strategy) and is what actually materializes as a job XML pushed to the per-product Jenkins server via JenkinsService.CreatePath. The Bom.BuildSystem string column and the BuildSystem/BuildSystemsMapping tables are an UNRELATED legacy mechanism for mapping external build-system project names (e.g. EBA) onto Radar product+component pairs — they do NOT define jobs and are not used by BuildSystemJob. Every Create/Update/Delete on jobs is a dual write: SQL row + Jenkins REST call (createItem/config.xml/confirmRename/doDelete) using a server-status gate (must be "ready") and a Launchpad XML template (folder.xml / git_pipeline.xml / git_mb_pipeline.xml / github_mb_pipeline.xml) parameterized with %TOKENS% from JobConfigHelper + 6 traits. GithubInstance is the per-GHE-instance config (domain + clone URL template + SSH+token credential IDs + polling interval) injected into the XML at job creation time. JobTriggerConfig wires (sourceMilestone, sourceComponentConfig, optional sourceComponent) -> (targetBuildSystemJob, optional branch, reflected parameters), and is what powers the milestone-chain `TriggerJob` action.

### Entities

**ComponentConfig** (`repos/radar-backend/RadarBackend/Models/Entities/ComponentConfig.cs:14-63`)
- _Purpose:_ Catalog row for a buildable thing inside a Product. Has a short and long name (uniqueness enforced per product). Owns build-system jobs, version rows (Component), trigger configs, and a whitelist policy.
- _Fields:_ `Id (PK)`, `ShortName (255, unique per ProductId)`, `LongName (255)`, `ProductId (FK->Product)`, `Active (bool)`, `WhitelistingPromotionState (int? = milestone id at which to enforce the BOM/Coverity exclusion whitelist)`, `WhitelistingExclusions (collection of path strings, persisted as ComponentConfigWhitelistingExclusions rows)`, `CreatedBy/CreatedOn/UpdatedBy/UpdatedOn (audit)`
- _FKs:_ `ProductId -> Product`, `CreatedBy/UpdatedBy -> User`
- _Enums/statuses:_
  - Active=true|false — false hides the row from JobTriggerConfigRepository joins and from BuildSystemJobRepository.GetJobs (which filters Config.Active==true)
- _Lifecycle:_ Created by POST Component/CreateConfig. Updated by Component/UpdateConfig — Active toggle triggers Jenkins side-effect: setting Active=true calls ProductService.CreateJobsForComponent (recreates folder + each BuildSystemJob's Jenkins XML); setting Active=false deletes the Jenkins folder (component_short_name). Renaming ShortName also renames the corresponding Jenkins folder via JenkinsService.RenameFolder. No delete endpoint. No soft-delete column.

**ComponentConfigWhitelistingExclusions** (`repos/radar-backend/RadarBackend/Models/Entities/ComponentFilesToExcludeWhitelist.cs:7-13`)
- _Purpose:_ Side table holding path-strings whitelisted from BOM/Coverity scans for a given ComponentConfig. One row per excluded path.
- _Fields:_ `Id (PK)`, `ComponentConfigId (FK)`, `Value (string path/pattern)`
- _FKs:_ `ComponentConfigId -> ComponentConfig`
- _Lifecycle:_ Entirely replaced on every Component/UpdateConfig — controller maps whitelistingExclusions (string[]) -> new ComponentConfigWhitelistingExclusions list (ComponentController.cs:83-87, 210-213).

**Component** (`repos/radar-backend/RadarBackend/Models/Entities/Component.cs:9-58`)
- _Purpose:_ A specific VERSION of a ComponentConfig (e.g. ShortName=`radar` ComponentVersion=`4.19.0`). Created implicitly the first time a build is reported for a new version. Holds the auto-increment NextBuildNumber for that version.
- _Fields:_ `ComponentId (PK)`, `ComponentVersion (100)`, `ProductId`, `ComponentConfigId`, `Active (int? 0/1)`, `NextBuildNumber (int? — override for the next BuildRecord.BuildNumber)`
- _FKs:_ `ComponentConfigId -> ComponentConfig`, `ProductId -> Product`
- _Lifecycle:_ Per-version row; updated via Component/ManageComponentVersion (set Active flag + optional NextBuildNumber, must be >= current max+1 — ComponentController.cs:282-313).

**BuildSystemJob** (`repos/radar-backend/RadarBackend/Models/Entities/BuildSystemJob.cs:12-103`)
- _Purpose:_ A single Jenkins job definition for a ComponentConfig. Owns the SCM config, PR/branch discovery rules, fork-trust policy, and remote auth token. Reified as a Jenkins XML job under <product>/<component>/<jobName>.
- _Fields:_ `Id (PK)`, `Name (255, unique per ComponentConfigId)`, `Type ('pipeline' | 'mb pipeline')`, `ScmProvider ('git' | 'github')`, `ScmDiscovery ('branches' | 'tags' | 'both')`, `ScmIncludes / ScmExcludes (wildcard branch filters, 512)`, `ScmScriptPath (Jenkinsfile path, 1024)`, `BranchBuildStrategy ('Default' | 'SkipInitialBuildOnFirstBranchIndexing' | 'SkipInitialBuildWhenGithubChecksAreSuccessful')`, `NoScmTriggerBranch (single branch name on which to install NoTriggerBranchProperty)`, `BuildOriginPRHead / BuildOriginPRMerge / BuildForkPRHead / BuildForkPRMerge (4 bool flags -> strategyId 1/2/3 per OriginPullRequestTrait/ForkPullRequestTrait)`, `BuildForkTrust ('everyone' | 'contributors' | 'permission' | 'nobody')`, `RepoName / RepoOwner`, `RemoteAuthToken (auto-generated random string ONLY for git+pipeline jobs; substituted into git_pipeline.xml as %AuthToken%)`, `GithubInstanceId (FK)`, `ComponentConfigId (FK, nullable)`, `Active (int? 0/1)`
- _FKs:_ `ComponentConfigId -> ComponentConfig`, `GithubInstanceId -> GithubInstance`, `CreatedBy/UpdatedBy -> User`
- _Enums/statuses:_
  - Type: 'pipeline' = single-branch flow-definition (git_pipeline.xml); 'mb pipeline' = multibranch project (git_mb_pipeline.xml or github_mb_pipeline.xml)
  - ScmProvider: 'github' REQUIRES Type='mb pipeline' (Validate at BuildSystemJobService.cs:190-193). Anything else -> 'git'.
  - Active: 0 -> sets Disabled=true in the Jenkins XML (Launchpad templates have <disabled>%Disabled%</disabled>)
- _Lifecycle:_ Create: POST BuildSystemJob/Create -> validate name+type+SCM, verify GitHub repo exists (backendHelper.SearchForRepoForOwner), ensure Server status='ready', generate RemoteAuthToken if git+pipeline, ensure root+component folders exist on Jenkins, push job XML via jenkinsService.CreatePath, then insert DB row. Update: POST BuildSystemJob/Update — if Type changed deletes the Jenkins job first; if Name changed RenameFolder is called; XML re-pushed via config.xml. Delete: POST BuildSystemJob/Delete — deletes the Jenkins job AND cascade-deletes all JobTriggerConfigs that reference it, with a notification email to every affected ComponentConfig's Product (JobTriggerConfigService.deleteJobtriggerConfigByJobId).

**BuildSystem** (`repos/radar-backend/RadarBackend/Models/Entities/BuildSystem.cs:10-41`)
- _Purpose:_ Catalog of external/legacy build-system NAMES (e.g. 'EBA', 'Jenkins') used purely by the BuildSystemsMapping lookup. NOT related to BuildSystemJob (despite the name). No CRUD endpoint exposed; rows are inserted by migration/SQL only.
- _Fields:_ `Id (PK)`, `Name (50, UQ)`, `Description (100)`, `CreatedAt/UpdatedAt/CreatedBy/UpdatedBy`
- _FKs:_ `CreatedBy/UpdatedBy -> User`
- _Lifecycle:_ Table created in InitialCreate migration (20250808145157_InitialCreate.cs:461-487). No controller/service writes to it; only read via the BuildSystemsMapping.BuildSystem navigation property in BuildSystemsMappingRepository:21.

**BuildSystemsMapping** (`repos/radar-backend/RadarBackend/Models/Entities/BuildSystemsMapping.cs:9-48`)
- _Purpose:_ Translates an external 'project name' (Value) under a named BuildSystem into a Radar (ProductName, ComponentName) pair. Used so callers that only know an external project key can resolve it to Radar taxonomy. Read-only at runtime.
- _Fields:_ `Id (PK)`, `Value (50 — the external project name)`, `ProductName (50)`, `ComponentName (50)`, `BuildSystemID (FK)`, `Description (100, nullable)`, `CreatedAt/UpdatedAt (DateOnly)`
- _FKs:_ `BuildSystemID -> BuildSystem`, `CreatedBy/UpdatedBy -> User`
- _Lifecycle:_ Created via DB/migration only — sole accessor is GET BuildSystemMappings/GetBuildSystemMapping?value=<projectName>&buildSystemName=<system>. No write endpoint. Lookup is case-insensitive (BuildSystemsMappingRepository.cs:20-22).

**GithubInstance** (`repos/radar-backend/RadarBackend/Models/Entities/GithubInstance.cs:10-53`)
- _Purpose:_ Per-GHE-server config used when materializing a BuildSystemJob's XML. Multiple instances supported (e.g. github.com and github.trellix.com). Active=false hides it from listings and from the BuildSystemJobRepository joined query.
- _Fields:_ `Id (PK)`, `Name (10)`, `Domain (40)`, `SshCredentialId (20) — Jenkins-side credential id used by git_mb_pipeline.xml's GitSCMSource`, `TokenCredentialId (30) — Jenkins-side credential id used by github_mb_pipeline.xml's GitHubSCMSource`, `Username (30)`, `Token (50) — backend-side token for Radar->GitHub REST checks (e.g. SearchForRepoForOwner)`, `Proxy (100)`, `Api (60, format string with {0}=Domain)`, `CloneUrl (50, format string with {0}=Domain, {1}=owner, {2}=repo)`, `Active (bool)`, `PollingIntervalMinutes (int, restricted to a whitelist: 1,2,3,5,10,15,20,25,30,60,120,240,480,720,1440,2880,10080,20160,40320 — FolderScanTriggerTrait.cs:43-72)`
- _FKs:_ `None outgoing; back-ref to BuildSystemJobs and SourceCodes`
- _Enums/statuses:_
  - Active=false rows are excluded from GET GithubInstance/GetAll, Get(int id), Get(string name), AND from the joined FlatJob projection (GithubInstanceRepository:16,26,35 + BuildSystemJobRepository:45)
- _Lifecycle:_ DB-only CRUD (no endpoint to create/update). Read via GET GithubInstance/GetAll. UseProxy in the DTO is derived from !string.IsNullOrEmpty(Proxy) (GithubInstanceDto.cs:26).

**JobTriggerConfig** (`repos/radar-backend/RadarBackend/Models/Entities/JobTriggerConfig.cs:10-47`)
- _Purpose:_ Cross-component automation wiring: when (SourceComponentConfig[, SourceComponent]) reaches SourceMilestone, fire TargetBuildSystemJob (optionally on TargetBranch) with a parameter set drawn from JobTriggerParameter/JobTriggerParameterValue rows. Powers the TriggerJob milestone action.
- _Fields:_ `Id (PK)`, `Name (100)`, `BuildMilestoneId (FK source milestone)`, `ComponentConfigId (FK source config — REQUIRED)`, `ComponentId (FK source component — OPTIONAL, restricts to one specific version)`, `BuildSystemJobId (FK target job)`, `Branch (512, nullable — required when target job is 'mb pipeline')`
- _FKs:_ `BuildMilestoneId -> BuildMilestone`, `ComponentConfigId -> ComponentConfig`, `ComponentId -> Component (nullable)`, `BuildSystemJobId -> BuildSystemJob`
- _Lifecycle:_ Created via POST JobTriggerConfig/JobTriggerConfig (CreateTriggerModel). Updated via POST JobTriggerConfig/EditJobTriggerConfig — implementation deletes ALL old parameters+values and re-inserts (JobTriggerConfigRepository:107-122). Deleted via DeleteJobTriggerConfig OR cascade-deleted when its TargetJob is deleted (BuildSystemJobController.Delete sends an email per affected ComponentConfig).

**JobTriggerParameter / JobTriggerParameterValue / JobTriggerParameterConfig** (`repos/radar-backend/RadarBackend/Models/Entities/JobTriggerParameter.cs:10-26 + JobTriggerParameterConfig.cs:10-29 + JobTriggerParameterValue.cs:10-31`)
- _Purpose:_ 3-level parameter description for a JobTriggerConfig. Parameter = the Jenkins build param name; Value = a Seq-ordered concatenation of literal-or-reflected fragments; Config = the catalog of allowed reflection types ('Literal' | 'BuildReflection' | 'ComponentReflection' | 'ComponentConfigReflection' | 'ProductReflection').
- _Fields:_ `Parameter: Id, Key, JobTriggerConfigId`, `ParameterValue: Id, JobTriggerParameterId, Seq (ordering), Value, JobParameterConfigId`, `ParameterConfig: Id, Name, Description, Type, ColumnName (property name to reflect on the source entity)`
- _FKs:_ `ParameterValue -> JobTriggerParameter + JobTriggerParameterConfig`
- _Enums/statuses:_
  - JobTriggerParameterConfig.Type: 'Literal' uses Value verbatim; 'BuildReflection' reflects ColumnName on BuildRecord; 'ComponentReflection' on Component; 'ComponentConfigReflection' on ComponentConfig; 'ProductReflection' on Product — all resolved at runtime in TriggerJob.TriggerSingleJob (Actions/impl/TriggerJob.cs:78-134). Only configs WHERE ColumnName!=null are exposed by getAllParameterConfigs() (JobTriggerConfigService.cs:22-25).

### Endpoints

| Method | Path | Purpose | Auth | Callers | Prerequisites |
|---|---|---|---|---|---|
| GET | `/api/BuildSystemJob/GetBuildSystemJobs` | List jobs for a (productShortName, componentShortName) pair | [Authorize] JWT only | UI list-jobs page; map-prs-to-validation | GET Component/GetComponentConfigsByProductId or GET Product/GetAll to resolve names |
| GET | `/api/BuildSystemJob/GetBuildSystemJobsByConfigId` | List jobs for a ComponentConfig id | [Authorize] | UI | GET Component/GetComponentConfigsByProductId |
| GET | `/api/BuildSystemJob/GetBuildSystemJobsByProductId` | List ALL jobs for a product (across all of its component configs) | [Authorize] | UI product overview, release validation | GET Product/GetAll |
| GET | `/api/BuildSystemJob/GetBuildSystemJobByJobId` | Single job by id | [Authorize] | UI edit-job dialog | - |
| GET | `/api/BuildSystemJob/GetBuildSystemJobIdByName` | Resolve (productName, componentName, jobName) -> job id | [Authorize] | Webhooks, external systems that only know the textual triple | - |
| POST | `/api/BuildSystemJob/Create` | Create a Jenkins job + DB row for a ComponentConfig | [Authorize] + [ProductAction(ComponentConfigIdInModel,'ComponentConfigId')] | UI new-job dialog | GET GithubInstance/GetAll for GithubInstanceId; GET Component/GetComponentConfigsByProductId for ComponentConfigId; Server must be status='ready' (ProductService.GetServerStatus) |
| POST | `/api/BuildSystemJob/Update` | Modify an existing job — re-pushes XML; renames folder if Name changed; deletes+recreates if Type changed | [Authorize] + [ProductAction(BuildSystemJobIdInModel,'Id')] | UI edit-job | GET BuildSystemJob/GetBuildSystemJobByJobId for current state |
| POST | `/api/BuildSystemJob/Delete` | Delete Jenkins job AND DB row AND cascade-delete its JobTriggerConfigs (sends notification emails) | [Authorize] + [ProductAction(BuildSystemJobIdInModel,'Id')] | UI | - |
| POST | `/api/BuildSystemJob/Trigger` | User-initiated build trigger via Jenkins (adds generated orbitGUID to parameters) | [Authorize] + [AllowEveryone] | UI 'Run' button | GET JobTriggerConfig/GetJobBranches for mb pipeline (Branch is required) |
| POST | `/api/BuildSystemJob/WebhookJobTrigger` | Unauthenticated webhook entry point — extracts jobId+branch from form body | [AllowEveryone] (no [Authorize]) | GitHub/Jenkins webhooks | - |
| GET | `/api/JobTriggerConfig/Triggers` | Combined: triggers for a product + the list of valid parameter-config names | [Authorize] | UI triggers page (single round-trip on open) | - |
| GET | `/api/JobTriggerConfig/JobTriggerConfig` | Triggers for a product | [Authorize] | UI | - |
| GET | `/api/JobTriggerConfig/JobTriggerParameterConfigs` | List parameter-config NAMES where reflection type is column-bound (filters where ColumnName != null) | [Authorize] | UI parameter dropdown | - |
| GET | `/api/JobTriggerConfig/GetJobBranches` | Live-query Jenkins for branches of a multibranch job | [Authorize] | UI branch picker | Job must be type 'mb pipeline'; server must be 'ready' |
| GET | `/api/JobTriggerConfig/GetJobParameters` | Live-query Jenkins for parameter definitions of a job/branch | [Authorize] | UI 'Run' dialog parameter form | - |
| POST | `/api/JobTriggerConfig/JobTriggerConfig` | Create a trigger | [Authorize] + [ProductAction(BuildSystemJobIdInModel,'TargetJobId')] | UI | - |
| POST | `/api/JobTriggerConfig/EditJobTriggerConfig` | Replace a trigger (all parameters re-inserted) | [Authorize] + [ProductAction(JobTriggerConfigIdInModel,'Id')] | UI | - |
| POST | `/api/JobTriggerConfig/DeleteJobTriggerConfig` | Delete a trigger | [Authorize] + [ProductAction(JobTriggerConfigIdInModel,'Id')] | UI | - |
| GET | `/api/GithubInstance/GetAll` | List all ACTIVE GHE instances (Active=false excluded) | [Authorize] | UI new-job/edit-job GitHub-instance picker | - |
| GET | `/api/BuildSystemMappings/GetBuildSystemMapping` | Translate an external project name into Radar (ProductName, ComponentName) | [Authorize] | Pipelines that only know the upstream build-system project key (e.g. EBA) | - |
| POST | `/api/Component/CreateConfig` | Create a ComponentConfig | [Authorize] + [ProductAction(ProductIdInModel,'productId')] | UI new-component dialog | Product must exist |
| POST | `/api/Component/UpdateConfig` | Update a ComponentConfig — flipping Active triggers Jenkins folder create/delete; renaming ShortName renames the Jenkins folder | [Authorize] + [ProductAction(ComponentConfigIdInModel,'id')] | UI edit-component | - |
| POST | `/api/Component/ManageComponentVersion` | Toggle a Component (specific version) Active flag and/or set NextBuildNumber (must be >= current max+1) | [Authorize] + [ProductAction(ComponentIdInModel,'id')] | UI versions page | - |
| GET | `/api/Component/GetComponentConfigsByProductId` | List ComponentConfigs for a product | [Authorize] | UI, MCP | - |
| GET | `/api/Component/GetComponentsByConfigId` | Get all version rows (Component) under a ComponentConfig | [Authorize] | UI versions page | - |
| GET | `/api/Component/GetAllComponentNames` | Cross-product list of ACTIVE component config names | [Authorize] | UI search | - |

#### Request / response shapes

`GET /api/BuildSystemJob/GetBuildSystemJobs`
- _Request:_ ?product=<string>&component=<string>
- _Response:_ IEnumerable<JobDto> (id, name, type, scm fields, active, productId/short/long, componentConfigId/short/long, PR flags, repo coords, RemoteAuthToken, NoScmTriggerBranch, BranchBuildStrategy, GithubInstance (DTO), Url (computed from Jenkins serverUrl))

`GET /api/BuildSystemJob/GetBuildSystemJobsByConfigId`
- _Request:_ ?configId=<int>
- _Response:_ IEnumerable<JobDto>

`GET /api/BuildSystemJob/GetBuildSystemJobsByProductId`
- _Request:_ ?productId=<int>
- _Response:_ IEnumerable<JobDto>

`GET /api/BuildSystemJob/GetBuildSystemJobByJobId`
- _Request:_ ?id=<int>
- _Response:_ JobDto (throws NotFoundException if missing)

`GET /api/BuildSystemJob/GetBuildSystemJobIdByName`
- _Request:_ ?productName=&componentName=&jobName=
- _Response:_ JobIdDto { BuildSystemJobId }

`POST /api/BuildSystemJob/Create`
- _Request:_ CreateJobModel { ComponentConfigId, Name, Type ('pipeline'\|'mb pipeline'), ScmProvider ('git'\|'github'), ScmScriptPath, ScmDiscovery ('branches'\|'tags'\|'both'), ScmIncludes, ScmExcludes?, RepoName, RepoOwner, BuildForkTrust?, BuildOriginPRHead/Merge, BuildForkPRHead/Merge, Active, BranchBuildStrategy ('Default'\|'SkipInitialBuildOnFirstBranchIndexing'\|'SkipInitialBuildWhenGithubChecksAreSuccessful'), NoScmTriggerBranch?, GithubInstanceId }
- _Response:_ JenkinsUrlDto { JenkinsUrl, Id }

`POST /api/BuildSystemJob/Update`
- _Request:_ UpdateJobModel = CreateJobModel + { Id }
- _Response:_ JenkinsUrlDto { JenkinsUrl }

`POST /api/BuildSystemJob/Delete`
- _Request:_ DeleteByIdModel { Id }
- _Response:_ SuccessResponse { Message (mentions if trigger configs were also deleted) }

`POST /api/BuildSystemJob/Trigger`
- _Request:_ TriggerBuildModel { Id, Branch?, Parameters? (Dictionary<string,object>) }
- _Response:_ TriggerBuildDto { JobUrl, orbitGUID }

`POST /api/BuildSystemJob/WebhookJobTrigger`
- _Request:_ form body with jobId, branch, plus arbitrary build params
- _Response:_ TriggerBuildDto

`GET /api/JobTriggerConfig/Triggers`
- _Request:_ ?productId=<int>
- _Response:_ TriggersDto { Triggers: IEnumerable<TriggerDto>, Configs: IEnumerable<string> }

`GET /api/JobTriggerConfig/JobTriggerConfig`
- _Request:_ ?productId=<int>
- _Response:_ IEnumerable<TriggerDto> (id, name, source product/config/component/milestone, target config/job/branch, Parameters list)

`GET /api/JobTriggerConfig/JobTriggerParameterConfigs`
- _Response:_ IEnumerable<string>

`GET /api/JobTriggerConfig/GetJobBranches`
- _Request:_ ?id=<int>
- _Response:_ IEnumerable<string> (URL-decoded branch names)

`GET /api/JobTriggerConfig/GetJobParameters`
- _Request:_ ?id=<int>&branch=<string?>
- _Response:_ JenkinsJobUrlAndParamsDto { url, parameters: JenkinsParameterDefinition[] }

`POST /api/JobTriggerConfig/JobTriggerConfig`
- _Request:_ CreateTriggerModel { Name, SourceMilestoneId, SourceConfigId, SourceComponentId?, TargetJobId, TargetBranch?, Parameters: IEnumerable<KeyValuePair<string,string>> }
- _Response:_ TriggerDto

`POST /api/JobTriggerConfig/EditJobTriggerConfig`
- _Request:_ EditTriggerModel = CreateTriggerModel + { Id }
- _Response:_ TriggerDto

`POST /api/JobTriggerConfig/DeleteJobTriggerConfig`
- _Request:_ DeleteByIdModel { Id }
- _Response:_ 204

`GET /api/GithubInstance/GetAll`
- _Response:_ IEnumerable<GithubInstanceDto> { Id, Name, Domain, SshCredentialId, TokenCredentialId, CloneUrl, UseProxy }

`GET /api/BuildSystemMappings/GetBuildSystemMapping`
- _Request:_ ?value=<projectName>&buildSystemName=<system>
- _Response:_ BuildSystemMappingDto { ProductName, ComponentName }

`POST /api/Component/CreateConfig`
- _Request:_ CreateComponentModel { productId, shortName (<=18 chars), longName, whitelistingPromotionState?, active, whitelistingExclusions? }
- _Response:_ IdDto { Id }

`POST /api/Component/UpdateConfig`
- _Request:_ UpdateComponentModel = CreateComponentModel + { id }
- _Response:_ 204

`POST /api/Component/ManageComponentVersion`
- _Request:_ UpdateComponentVersionModel { id, active, NextBuildNumber? }
- _Response:_ 204

`GET /api/Component/GetComponentConfigsByProductId`
- _Request:_ ?productId=<int>
- _Response:_ IEnumerable<ComponentConfigDto> { Id, LongName, ShortName, WhitelistingPromotionState, Active, WhitelistingExclusions }

`GET /api/Component/GetComponentsByConfigId`
- _Request:_ ?configId=<int>
- _Response:_ IEnumerable<ComponentDto>

`GET /api/Component/GetAllComponentNames`
- _Response:_ IEnumerable<ComponentNameDto>

### Flows (multi-step operations)

**Provision a new Jenkins job for a component**
- _Trigger:_ User clicks 'New Job' in the UI; Server status MUST equal 'ready'
- _Steps:_
  1. GET /api/GithubInstance/GetAll -> pick GithubInstanceId
  2. GET /api/Component/GetComponentConfigsByProductId -> pick ComponentConfigId
  3. POST /api/BuildSystemJob/Create with CreateJobModel
  4.   -> BuildSystemJobController.Create: validates name/type/scm, throws InvalidServerStatusException if server != 'ready'
  5.   -> backendHelper.SearchForRepoForOwner(owner, repo, githubInstance) using GithubInstance.Token (only for ScmProvider='github')
  6.   -> generates RemoteAuthToken if (git + pipeline)
  7.   -> jenkinsService.CreateRootFolder(productShortName) — POSTs Launchpad/folder.xml at /createItem?name=<product>
  8.   -> jenkinsService.CreateFolder(productShortName, productName, componentName) — POSTs Launchpad/folder.xml at /job/<product>/createItem?name=<component>
  9.   -> jenkinsService.CreatePath(productShortName, JenkinsPath, GithubInstance) — JobConfigBuilder picks template (github_mb_pipeline.xml | git_mb_pipeline.xml | git_pipeline.xml), runs 6 traits to fill %TOKENS% (DiscoveryTrait, OriginPullRequestTrait, ForkPullRequestTrait, FolderScanTriggerTrait, NoTriggerBranchTrait, BranchBuildStrategyTrait), POSTs to /job/<product>/job/<component>/createItem?name=<job> with payload
  10.   -> buildSystemJobService.CreateJob(BuildSystemJob entity) -> SQL INSERT
  11.   -> returns JenkinsUrlDto { JenkinsUrl, Id }
- _Outputs:_ Jenkins folder hierarchy product/<P>/<C>/<JOB>; DB row in BuildSystemJob; for git+pipeline jobs a RemoteAuthToken is stored and embedded as <authToken> in the Jenkins config
- _Failure modes:_
  - AlreadyExistsException if name collides within the ComponentConfig
  - BadRequestException 'Github only supports multi branch jobs' if ScmProvider=github && Type!=mb pipeline
  - BadRequestException 'Bad repository' if GHE repo lookup fails
  - InvalidServerStatusException if product server is provisioning/destroying
  - ArgumentOutOfRangeException on PollingIntervalMinutes not in the 19-value whitelist (FolderScanTriggerTrait)
  - WebException pass-through with the Jenkins X-Error header surfaced as BadRequestException

**Cascade delete: BuildSystemJob removal**
- _Trigger:_ POST /api/BuildSystemJob/Delete
- _Steps:_
  1. Verify server='ready'
  2. jenkinsService.DeleteJob(FlatJob) — POST /job/<P>/job/<C>/job/<JOB>/doDelete
  3. If any JobTriggerConfigs reference this job: jobTriggerConfigService.deleteJobtriggerConfigByJobId(jobId) — deletes all JobTriggerParameterValues, JobTriggerParameters, JobTriggerConfigs in one txn AND sends a notification email per affected ComponentConfig listing the deleted trigger names
  4. buildSystemJobService.DeleteJob(id) — SQL DELETE on BuildSystemJob
- _Outputs:_ Job gone from Jenkins and DB; downstream triggers gone; notification emails sent
- _Failure modes:_
  - InvalidServerStatusException
  - Jenkins doDelete failure leaves DB intact (no compensating rollback)

**Milestone-driven automatic build trigger (TriggerJob action)**
- _Trigger:_ BuildMilestone change on a Component (drives MilestoneActionConfig chain in appsettings.Radar.MileStoneChangeAction)
- _Steps:_
  1. Get all JobTriggerConfigs for the component via getJobTriggerConfigsByComponentId — joins on ComponentId OR (ComponentId IS NULL AND any sibling Component in the same ComponentConfig)
  2. For each config whose SourceMilestoneId matches: jobs are resolved (BuildSystemJobService.GetFlatJob)
  3. Each JobTriggerParameter Value is materialized: Literal -> Value verbatim; *Reflection -> GetType().GetProperty(ColumnName).GetValue() on the BuildRecord / Component / ComponentConfig / Product (TriggerJob.cs:78-134)
  4. jenkinsService.TriggerBuild(productShortName, AuthenticationConfiguration.OrbitServiceAccountName, jobDetails [product/config/jobName(/branch)], parameters) — runs Scripts/ScheduleBuild.groovy via /scriptText with JSON payload; expects 'true' response
- _Outputs:_ Build queued on the per-product Jenkins server; one BuildMilestonesAction record per trigger (Info or Error)
- _Failure modes:_
  - 'no server provisioned' / status != 'ready' -> Error action + email
  - Unknown Reflection type -> Error + email
  - Empty resolved parameter value -> Error + email
  - jenkinsService.TriggerBuild ApplicationException if Scripts/ScheduleBuild.groovy returns anything other than 'true'

**ComponentConfig Active toggle side-effects**
- _Trigger:_ POST /api/Component/UpdateConfig changes the active flag
- _Steps:_
  1. If active flipped false->true: ProductService.CreateJobsForComponent — creates the Jenkins component folder if missing and re-pushes EVERY BuildSystemJob's XML via JenkinsService.CreatePath
  2. If active flipped true->false AND folder exists: JenkinsService.DeleteFolder removes the whole product/<P>/<C> tree in Jenkins (jobs in DB remain)
  3. If only ShortName changed AND folder exists: JenkinsService.RenameFolder (confirmRename)
  4. If ShortName or LongName changed: notificationService.Notify with template 'Component Name Change'
- _Outputs:_ Jenkins folder/job state synced to DB Active flag and name
- _Failure modes:_
  - If server status='none' the DB updates but Jenkins side-effects are skipped (status='ready'||'none' allowed)
  - Other server statuses -> InvalidServerStatusException, no changes

### Key files in radar-backend

- `repos/radar-backend/RadarBackend/Models/Entities/ComponentConfig.cs` - EF entity for the build-target catalog (4-level hierarchy node) (`14-63`)
- `repos/radar-backend/RadarBackend/Models/Entities/BuildSystemJob.cs` - EF entity for the Jenkins-job definition; carries all SCM, PR, branch and fork-trust settings (`12-103`)
- `repos/radar-backend/RadarBackend/Models/Entities/BuildSystem.cs` - Legacy lookup table only — NOT related to BuildSystemJob (`10-41`)
- `repos/radar-backend/RadarBackend/Models/Entities/BuildSystemsMapping.cs` - External project name -> (ProductName, ComponentName) translation (`9-48`)
- `repos/radar-backend/RadarBackend/Models/Entities/GithubInstance.cs` - GHE-instance config (domain, clone url, credential IDs, polling interval) (`10-53`)
- `repos/radar-backend/RadarBackend/Models/Entities/JobTriggerConfig.cs` - Wires (sourceMilestone, sourceConfig, sourceComponent?) -> (targetJob, targetBranch?) (`10-47`)
- `repos/radar-backend/RadarBackend/Models/Entities/JobTriggerParameter.cs` - Per-trigger Jenkins build-parameter row (`10-26`)
- `repos/radar-backend/RadarBackend/Models/Entities/JobTriggerParameterConfig.cs` - Catalog of reflection types (Literal | BuildReflection | ComponentReflection | ComponentConfigReflection | ProductReflection) (`10-29`)
- `repos/radar-backend/RadarBackend/Controllers/BuildSystemJobController.cs` - Job CRUD + Trigger + Webhook trigger; orchestrates Jenkins side-effects + DB writes (`Create:88-210, Update:216-377, Delete:384-418, Trigger:425-442, WebhookJobTrigger:491-520`)
- `repos/radar-backend/RadarBackend/Controllers/JobTriggerConfigController.cs` - Trigger CRUD + live Jenkins branch/parameter discovery (`36-189`)
- `repos/radar-backend/RadarBackend/Controllers/ComponentController.cs` - ComponentConfig + Component version CRUD; cascades Jenkins folder rename/delete (`CreateConfig:42-90, UpdateConfig:146-257, ManageComponentVersion:282-313`)
- `repos/radar-backend/RadarBackend/Controllers/GithubInstanceController.cs` - Read-only GitHub instance list (`18-22`)
- `repos/radar-backend/RadarBackend/Controllers/BuildSystemMappingsController.cs` - Read-only external-name lookup (`29-49`)
- `repos/radar-backend/RadarBackend/Services/impl/BuildSystemJobService.cs` - FlatJob construction, validation (type/scm/forkTrust whitelist) (`160-195`)
- `repos/radar-backend/RadarBackend/Services/impl/JobTriggerConfigService.cs` - Trigger CRUD + 'delete by job id' cascade + email (`32-186`)
- `repos/radar-backend/RadarBackend/Services/impl/JenkinsService.cs` - All Jenkins REST calls (folder create/rename/delete, job createItem/config.xml/doDelete, /api/json for branches/params, /scriptText for triggers) (`CreatePath:112-132, DeleteJob:138-151, GetJobUrlAndParameters:161-182, GetBranches:189-199, TriggerBuild:256-274`)
- `repos/radar-backend/RadarBackend/Services/impl/ProductService.cs` - CreateJobsForComponent (replays every BuildSystemJob's XML to Jenkins); GetServerStatus gate; GetJenkinsPath builder (`CreateJobsForComponent:152-166, GetJenkinsPath:175-199, GetServerStatus:236-239`)
- `repos/radar-backend/RadarBackend/Libraries/impl/JobConfig/JobConfigBuilder.cs` - Top-level XML builder; LoadXml + GetTokens + ApplyTraits + ReplaceTokens (`17-24`)
- `repos/radar-backend/RadarBackend/Libraries/impl/JobConfig/JobConfigHelper.cs` - Template selection (github vs git/pipeline vs git/mb), default token map, reflection-based %TOKEN% replacement (`LoadXml:17-36, GetTokens:44-65, ReplaceTokens:88-95`)
- `repos/radar-backend/RadarBackend/Libraries/impl/JobConfig/Traits/DiscoveryTrait.cs` - branches/tags/both -> Jenkins branch+tag discovery traits (validates ScmDiscovery enum) (`18-54`)
- `repos/radar-backend/RadarBackend/Libraries/impl/JobConfig/Traits/BranchBuildStrategyTrait.cs` - Default | SkipInitialBuildOnFirstBranchIndexing | SkipInitialBuildWhenGithubChecksAreSuccessful (`18-63`)
- `repos/radar-backend/RadarBackend/Libraries/impl/JobConfig/Traits/NoTriggerBranchTrait.cs` - NamedExceptionsBranchPropertyStrategy with NoTriggerBranchProperty for the named branch (`18-43`)
- `repos/radar-backend/RadarBackend/Libraries/impl/JobConfig/Traits/FolderScanTriggerTrait.cs` - PeriodicFolderTrigger crontab + millis derived from GithubInstance.PollingIntervalMinutes; enforces 19-value whitelist (`18-111`)
- `repos/radar-backend/RadarBackend/Libraries/impl/JobConfig/Traits/OriginPullRequestTrait.cs` - Origin PR discovery — strategyId 1/2/3 from BuildOriginPRMerge/Head flags (`18-44`)
- `repos/radar-backend/RadarBackend/Libraries/impl/JobConfig/Traits/ForkPullRequestTrait.cs` - Fork PR discovery + trust value enum (everyone/contributors/permission/nobody) (`18-71`)
- `repos/radar-backend/RadarBackend/Launchpad/folder.xml` - Generic CloudBees folder XML used for product and component containers (`1-34`)
- `repos/radar-backend/RadarBackend/Launchpad/git_pipeline.xml` - Single-branch CpsScmFlowDefinition with <authToken>%AuthToken%</authToken> for remote-trigger; retention 30 days/unlimited (`1-43`)
- `repos/radar-backend/RadarBackend/Launchpad/git_mb_pipeline.xml` - WorkflowMultiBranchProject backed by GitSCMSource (SSH cred); orphaned strategy daysToKeep=30 numToKeep=-1 (`1-60`)
- `repos/radar-backend/RadarBackend/Launchpad/github_mb_pipeline.xml` - WorkflowMultiBranchProject backed by GitHubSCMSource (PAT cred); supports origin+fork PR traits (`1-65`)
- `repos/radar-backend/RadarBackend/Actions/impl/TriggerJob.cs` - Milestone-chain action that materializes JobTriggerConfig parameters via reflection and calls JenkinsService.TriggerBuild (`23-167`)
- `repos/radar-backend/RadarBackend/Repositories/impl/BuildSystemJobRepository.cs` - FlatJob join across BuildSystemJob+ComponentConfig+Product+GithubInstance — filters out inactive everywhere (`GetJobs:37-56`)
- `repos/radar-backend/RadarBackend/Repositories/impl/JobTriggerConfigRepository.cs` - LEFT JOIN over 9 tables producing FlatTrigger; ExistsInProduct collision check spans an entire Product's ComponentConfigs (`getJobTriggerConfigsByComponentId:25-43, getJobTriggerConfigs:203-264, ExistsInProduct:72-79`)
- `repos/radar-backend/RadarBackend/Repositories/impl/GithubInstanceRepository.cs` - All 3 reads filter g.Active — inactive instances are invisible (`14-37`)
- `repos/radar-backend/RadarBackend/Dependencies.cs` - DI registration — confirms every service+repo+trait+action above is wired Scoped (`66-68 (JobConfig*), 95-96 (BuildSystemJobService, BuildSystemsMappingService), 104 (GithubInstanceService), 107 (JobTriggerConfigService), 128-129+135+137 (repos), 156 (TriggerJob action)`)
- `repos/radar-backend/RadarBackend/Migrations/20250808145157_InitialCreate.cs` - Schema origin — BuildSystems@461-487, BuildSystemsMappings@735-769 (`461-487, 735-769`)

### Open questions / things to verify

- How are GithubInstance rows seeded? No endpoint creates/updates them — presumably DB seed in the InitialCreate migration or hand-managed by ops. Confirm before MCP exposes a 'create GHE instance' tool.
- BuildSystem (singular) table and BuildSystemsMapping have NO write endpoints exposed by any controller — they are read at runtime only. The MCP should NOT advertise create/update mapping tools unless a SQL or admin-only path is added.
- FlatJob projection filters GithubInstance.Active==true AND Product.Active==1 AND ComponentConfig.Active==true. A job whose component or instance is inactive becomes invisible to listings even if BuildSystemJob.Active==1 — confirm whether this is intentional or a hidden gotcha for the MCP user.
- BuildSystemJob.Active is int? (0/1) but CreateJobModel.Active is bool — current Create code hardcodes Active=1 on create regardless of model.Active value. Update path honors it. Worth surfacing as a behavioral wart in MCP docs.
- There is NO endpoint to query JobTriggerConfigs by TargetJobId — only by ProductId or by ComponentId (for the action runtime). The composite radar_describe_job_full has to filter client-side.
- The Webhook trigger endpoint is [AllowEveryone] (no JWT). What is the authentication on the perimeter? Is there a reverse-proxy ACL or a per-job RemoteAuthToken check? RemoteAuthToken exists on git+pipeline jobs only and the webhook code does not appear to read it — needs validation before MCP exposes anything that mimics webhook calls.
- Retention policy is NOT configurable per BuildSystemJob — it is baked into the Launchpad XML templates as <daysToKeep>30</daysToKeep><numToKeep>-1</numToKeep>. Any 'retention' tool would have to either edit the template or be a no-op.
- The branchBuildStrategy enum has no validation when applied via Update (only CreateJobModel has [AllowedValues]); the trait silently falls through to Default for unknown strings. Worth tightening if MCP exposes a typed parameter.
- JobTriggerConfig has a redundant Branch column AND the trigger action also concatenates Branch into the job details — verify only one is needed.
- Does the orbit-pypeline / shared groovy library call any of these endpoints directly, or do they only call BuildController/BomController? That changes which composite tools are highest value for QA.

---

## Notifications, Webhooks, Events

### Summary

Radar's event surface is dramatically smaller than its name suggests. There is NO event bus, NO SignalR/SSE, NO long-poll endpoint, NO Slack/Google Chat/Teams integration, and NO generic outbound webhook framework. The single emit channel is SMTP email, routed via a thin `INotificationService -> IEmailService -> ISmtpService` pipeline that loads a Liquid template by name and sends to ONE pre-subscribed `Email` field per `(ProductId, NotificationId)` row. Notifications are fired synchronously from a handful of hard-coded call sites (the milestone Action chain `Notify`/`TriggerJob`, plus controller-level rename/delete handlers in Product/Component/DockerImage/JobTriggerConfig). Inbound webhook surface is also tiny: `BuildSystemJob/WebhookJobTrigger` (token-free, decodes raw body via `BackendHelper.GetParameters`), `BuildSystemJob/Trigger`, `Membership/SSOCallback`, and the implicit "scan-tool POSTs results" pattern on Coverity/Protex/QwietAi/VerDir/CodeCoverage/Test/InterOp/AvScan controllers (all still require JWT). The only queryable build-side event stream is `BuildLog` (per-build append-only log accessed via `GET /Build/Logs?buildRecordId=`); for milestone progression history use `GET /Build/BuildMilestoneHistory` which returns `BuildMilestonesRecord` rows with attached `BuildMilestonesAction` execution results — this is the closest thing Radar has to an "event stream" and is the right primitive for any MCP `subscribe_to_build` long-poll tool.

### Entities

**Notification** (`RadarBackend/Models/Entities/Notification.cs:1-48`)
- _Purpose:_ Catalog row defining a notification template + subject. NOT an instance — instances do not persist; an email goes out then disappears. Lookup keys: Id (int) AND Name (unique varchar(30)). Hard-coded names referenced in code: 'Milestone Change', 'Trigger Job Failure', 'Component Name Change', 'Product Name Change', 'Docker Config Change', 'Docker Config Deleted', 'Delete job trigger config'. Rows are NOT seeded by EF migrations — must be inserted by DB restore / manual seed.
- _Fields:_ `Id (PK int)`, `Name (unique varchar 30)`, `Description (varchar 100)`, `Subject (varchar 100)`, `TemplateName (varchar 100) — basename of file under EmailTemplates/<TemplateName>.liquid`, `CreatedBy/On, UpdatedBy/On`
- _FKs:_ `CreatedBy -> User.Id`, `UpdatedBy -> User.Id`
- _Lifecycle:_ Created out-of-band (DB restore). No CRUD controller endpoint exposes Notification create/update/delete in this repo. Read via NotificationRepository.GetNotification(int)/(string).

**Subscription** (`RadarBackend/Models/Entities/Subscription.cs:1-47`)
- _Purpose:_ Per-product opt-in to a Notification. Composite PK (NotificationId, ProductId). A single Email string per row — supports multiple recipients only by commas/spaces in that one string (parsed by EmailService.EmailsAsArray). Setting Email=null/empty via NotificationController/Subscription POST = unsubscribe (row deleted).
- _Fields:_ `NotificationId (PK FK)`, `ProductId (PK FK)`, `Email (varchar 255, comma/space-separated recipient list)`, `CreatedBy/On, UpdatedBy/On`
- _FKs:_ `NotificationId -> Notification.Id`, `ProductId -> Product.ProductId`
- _Lifecycle:_ Created/updated/deleted exclusively through NotificationController.Subscription (POST /api/Notification/Subscription) — NotificationRepository.ManageSubscription branches on (exists?, emailEmpty?) to insert/update/delete.

**BuildLog** (`RadarBackend/Models/Entities/BuildLog.cs:1-41`)
- _Purpose:_ Per-build append-only log entry — the ONLY first-party event-stream-like store in Radar. Indexed by BuildRecordId + (Type|Level|CreatedOn). Written by `POST /Build/BuildLog`, read by `GET /Build/Logs?buildRecordId=`. This is your subscribe-to-build polling target.
- _Fields:_ `Id (PK)`, `BuildRecordId (FK)`, `Type (varchar 50)`, `Level (varchar 50) — e.g. Info/Warning/Error`, `Stage (varchar 50)`, `Service (varchar 200)`, `Message (text)`, `CreatedOn (datetime)`
- _FKs:_ `BuildRecordId -> BuildRecord`
- _Enums/statuses:_
  - Level values are free-form strings; canonical values not enumerated in code
- _Lifecycle:_ Append-only. No retention/cleanup logic in this domain. SetRetainPermanentlyFlag action operates on BuildRecord, not BuildLog.

**BuildMilestonesAction** (`RadarBackend/Models/Entities/BuildMilestonesAction.cs:1-38`)
- _Purpose:_ Persisted execution result of one Action invocation during a milestone change. Type ∈ {Info, Warning, Error}, Message free-form, Timestamp UTC. Linked back to BuildMilestonesRecord (the milestone transition) and optionally BuildRecord. This is the audit trail of milestone-triggered side effects (Notify/TriggerJob/TagGithub/TriggerAvScan/SetRetainPermanentlyFlag).
- _Fields:_ `Id (PK)`, `BuildMilestonesRecordId (FK)`, `BuildRecordId (nullable FK)`, `Name (varchar 100) — action class name`, `Type (varchar 10) — Info/Warning/Error`, `Message (text)`, `Timestamp (datetime)`
- _FKs:_ `BuildMilestonesRecordId -> BuildMilestonesRecord`, `BuildRecordId -> BuildRecord (nullable)`
- _Enums/statuses:_
  - Type: Info, Warning, Error — set by BaseAction.Info/Warning/Error helpers
- _Lifecycle:_ Inserted by BuildController.BuildMilestoneTransition after each `action.Execute(actionModel)` call (see BuildController.cs:365-373). Returned to clients in `BuildMilestoneHistory` (GET /Build/BuildMilestoneHistory).

**MilestoneActionConfig** (`RadarBackend/Models/Entities/MilestoneActionConfig.cs:1-44`)
- _Purpose:_ DB row describing one available milestone action: Name, Description, ClassInfo (the C# class basename that ActionFactory will resolve via reflection from `RadarBackend.Actions.impl.<ClassInfo>`), and MinPromotionState (the minimum build-milestone promotion state at which this action runs). Despite the config-driven sound, the ordering/priority actually used is taken from appsettings `Radar:MileStoneChangeAction` string — see CLAUDE.md gotcha.
- _Fields:_ `Id`, `Name (unique varchar 30)`, `Description`, `ClassInfo (varchar 100, e.g. 'Notify')`, `MinPromotionState (int)`
- _FKs:_ `CreatedBy/UpdatedBy -> User`
- _Lifecycle:_ Read by buildService.GetMilestoneActionConfigs(promotionState); no CRUD endpoint visible in this domain

**JobTriggerConfig** (`RadarBackend/Models/Entities/JobTriggerConfig.cs:1-47`)
- _Purpose:_ Configures which Jenkins job to fire (and with which params) when a given component's build reaches a given BuildMilestone. Loaded inside Actions.impl.TriggerJob.Execute and matched by `config.BuildMilestoneId == model.BuildMilestoneId`. Effectively the rule-store for downstream-job webhooks.
- _Fields:_ `Id`, `Name`, `BuildMilestoneId (FK)`, `ComponentId (nullable FK)`, `BuildSystemJobId (FK)`, `Branch (varchar 512)`, `ComponentConfigId (FK)`, `JobTriggerParameters (collection)`
- _FKs:_ `BuildMilestoneId, ComponentId, BuildSystemJobId, ComponentConfigId`
- _Lifecycle:_ CRUD via JobTriggerConfigController (not deeply inspected in this domain); deletion of a parent job cascades via JobTriggerConfigService.deleteJobtriggerConfigByJobId which fires a 'Delete job trigger config' notification per affected component.

**ServerLogging** (`RadarBackend/Models/Entities/ServerLogging.cs:1-31`)
- _Purpose:_ Append-only log of provisioner-side errors for a Server (Operation = 'CREATE'/'DESTROY'/etc., Type 5-char). Written by ProvisioningController.Error -> ProvisioningService.LogError. No GET endpoint exposing this was found in the controllers I read — possibly queried only indirectly through Server status.
- _Fields:_ `ServerLogId (PK)`, `Id (FK -> Server.Id)`, `Operation (varchar 45)`, `Type (varchar 5)`, `Message (text)`, `CreatedOn`
- _FKs:_ `Id -> Server`
- _Lifecycle:_ Inserted in provisioner error callback path; not surfaced via documented controller GET.

**DockerImagesAuditLog / DockerNodesAuditLog / BuildConfigurationValuesAuditLog / BuildConfigurationGroupsAuditLog / BuildConfigurationGroupValueAuditLog** (`RadarBackend/Models/Entities/DockerImagesAuditLog.cs:1-45, DockerNodesAuditLog.cs:1-37, BuildConfigurationValuesAuditLog.cs:1-44`)
- _Purpose:_ DB-side audit trail (Action ∈ 'INSERT'/'UPDATE'/'DELETE' style 6-char strings; DbUser captured). These are populated by SQL triggers, not by application code — there are no INSERT statements against these tables anywhere in the C# code (grep'd). NOT exposed by any REST endpoint. Effectively dead from an API/MCP perspective.
- _Fields:_ `Id, <Owning>Id, Action (varchar 6), DbUser (varchar 128), Timestamp, plus snapshot of the audited row`
- _Enums/statuses:_
  - Action: INSERT/UPDATE/DELETE per DB trigger convention
- _Lifecycle:_ Populated by DB triggers (no C# writers); never read by any controller — purely a DBA-side artifact.

**BuildMilestonesRecord** (`RadarBackend/Models/Entities/BuildMilestonesRecord.cs (entity name referenced from BuildController.cs:306-316)`)
- _Purpose:_ Each milestone transition for a build (previous->new milestone, who did it, comment, timestamp). Parent of BuildMilestonesAction. This is the row a milestone-change-listening MCP tool would poll.
- _Fields:_ `Id`, `BuildRecordId`, `PreviousBuildMilestoneId`, `NewBuildMilestoneId`, `Username`, `Comment`, `Timestamp`, `CreatedOn`
- _FKs:_ `BuildRecordId -> BuildRecord`, `PreviousBuildMilestoneId/NewBuildMilestoneId -> BuildMilestone`
- _Lifecycle:_ Inserted by buildService.CreateBuildMilestone inside BuildController.BuildMilestoneTransition. Returned via GET /Build/BuildMilestoneHistory.

### Endpoints

| Method | Path | Purpose | Auth | Callers | Prerequisites |
|---|---|---|---|---|---|
| POST | `/api/Notification/Subscription` | Create / update / delete a Subscription. Empty/null Email = delete. Body validated by [ValidateModelFilter]; [ProductAction] enforces caller has rights on ProductId. | JWT required ([Authorize] on controller); ProductAction filter checks productId-scoped permission | Radar UI Settings page | Need NotificationId — there is NO list-all-notifications endpoint. Caller must either know IDs out-of-band or call GET /api/Notification/Subscriptions?productId=X which returns the full notification catalog joined with that product's subscriptions (DefaultIfEmpty). |
| GET | `/api/Notification/Subscriptions?productId={id}` | Returns ALL notifications joined with the product's subscriptions (left outer join in NotificationRepository.GetSubscriptions). Use this to discover both available notification names AND the current subscription state in one call. Email is null for unsubscribed notifications. | JWT required | Radar UI Settings page; this is also the de-facto list-notifications endpoint | Product must exist |
| POST | `/api/BuildSystemJob/WebhookJobTrigger` | Token-free trigger of a Jenkins job. Reads all query string params + raw body into a Dictionary<string,object>; requires 'jobId' (int) and 'branch' as parameters. Generates orbitGUID. Hands off to BuildSystemJobService.TriggerBuild. Internally the caller is recorded as 'upstream-process' (no auth). | [AllowEveryone] — NO auth required (this is the marquee inbound webhook) | GitHub Enterprise webhooks, any external CI/cron caller; service-account JWTs not required | Job must exist (BuildSystemJob row, by BuildSystemJobId); Product's Server status must be 'ready' (otherwise InvalidServerStatusException) |
| POST | `/api/BuildSystemJob/Trigger` | Authenticated cousin of WebhookJobTrigger — accepts a typed TriggerBuildModel body, fills orbitGUID, calls same TriggerBuild path. The MCP would use this rather than the webhook variant. | JWT required ([AllowEveryone] is paired with [Authorize] here — quirk; AllowEveryone bypasses ProductAction but Authorize still required) | Radar UI 'Run job' button; orbit-pypeline; the MCP | Resolve jobId via GET /api/BuildSystemJob/GetBuildSystemJobIdByName?productName=&componentName=&jobName=; Server status must be 'ready' (GET /api/Provisioning/Server) |
| POST | `/api/Build/BuildLog` | Append one log entry to a build. Caller chooses Type/Level/Stage/Service/Message. Authorized by ProductAction via BuildRecordId in body. This is what every Jenkins-side `radar.log(...)` call hits. | JWT + ProductAction (BuildRecordIdInModel) | pipeline-common Groovy steps; orbit-pypeline | BuildRecord must exist |
| GET | `/api/Build/Logs?buildRecordId={id}` | Returns ALL BuildLog rows for a build, newest in DB order. No filter args (no level/type/since), no streaming — full list each call. To 'subscribe' the MCP must poll and diff on Id. | JWT required | Radar UI build-detail view | BuildRecord must exist |
| GET | `/api/Build/ConsoleLog?buildRecordId={id}&start={offset}` | Streams a chunk of the Jenkins console log via the Jenkins reverse proxy. Supports byte offset for incremental tailing (matches Jenkins's progressiveText pattern). This IS the right primitive for a live-tail-Jenkins-console MCP tool. | JWT required | Radar UI Console tab; MCP for tailing builds | BuildRecord must have an associated Jenkins build; Server must be reachable |
| GET | `/api/Build/BuildMilestoneHistory?buildRecordId={id}` | Returns ordered list of BuildMilestonesRecord rows (the milestone-change events for this build) with embedded BuildMilestonesAction execution results (Info/Warning/Error per action). The richest 'what happened to this build' event stream available. | JWT required | Radar UI build-detail view | BuildRecord must exist |
| POST | `/api/Membership/SSOCallback` | Inbound SAML response endpoint for Okta SSO. Reads form params SAMLResponse + RelayState, validates against Saml/cert.cer, mints JWT, redirects to RelayState URL. | [AllowEveryone] — no auth (SAML signature IS the auth) | Okta IdP browser-mediated POST | User initiated GET /api/Membership/SSOLogin first |
| POST | `/api/Provisioning/Success and /api/Provisioning/Error` | Callbacks from orbit-provisioner (consumer of the RabbitMQ provision/configure/destroy/restart queues). Success updates ServerStatus; Error inserts a ServerLogging row AND flips ServerStatus to 'Error'. | JWT required ([Authorize] on ProvisioningController) | orbit-provisioner only | Server row must exist (provisioner has the Id from the queue message) |
| POST | `(implicit inbound webhooks from scan tools) /api/Coverity/CoverityResults, /api/Protex/..., /api/QwietAI/..., /api/VerDir/..., /api/CodeCoverage/..., /api/Test/..., /api/InterOp/..., /api/BuildSigning/..., /api/AvScan/AntivirusDatVer/.../UpdateAvScan...` | Result-push endpoints used by external scanners. All authenticated (JWT, no [AllowEveryone]). They are inbound-event-shaped — tool POSTs a result, Radar persists it — but they are not framed as 'webhooks' in code. | JWT required (typically service-account token) | External scanner integrations driven by orbit-pypeline | Associated BuildRecord must exist |

#### Request / response shapes

`POST /api/Notification/Subscription`
- _Request:_ SubscriptionModel { ProductId: int, NotificationId: int, Email?: string (max 255, comma/space-separated, validated against Smtp.ValidEmailDomains = 'mcafee.com,trellix.com') }
- _Response:_ SubscriptionDto { Id (=Notification.Id), Name, Description, Email? }

`GET /api/Notification/Subscriptions?productId={id}`
- _Request:_ Query: productId (int)
- _Response:_ IEnumerable<SubscriptionDto> { Id, Name, Description, Email? }

`POST /api/BuildSystemJob/WebhookJobTrigger`
- _Request:_ Arbitrary form/query/body; parsed by BackendHelper.GetParameters into TriggerBuildModel.Parameters (Dictionary). Body is also stuffed under key 'payload'. MUST include jobId (int) and branch (string).
- _Response:_ TriggerBuildDto { Url, OrbitGuid }

`POST /api/BuildSystemJob/Trigger`
- _Request:_ TriggerBuildModel { Id: int (jobId), Branch: string, Parameters: Dictionary<string,object> }
- _Response:_ TriggerBuildDto { Url, OrbitGuid }

`POST /api/Build/BuildLog`
- _Request:_ BuildLogModel { BuildRecordId, Type, Level, Stage, Service, Message }
- _Response:_ 204 No Content

`GET /api/Build/Logs?buildRecordId={id}`
- _Request:_ Query: buildRecordId (int)
- _Response:_ IEnumerable<BuildLogDto> — each carries Type/Level/Stage/Service/Message/CreatedOn

`GET /api/Build/ConsoleLog?buildRecordId={id}&start={offset}`
- _Request:_ Query: buildRecordId (int, required), start (long, default 0)
- _Response:_ Proxied response from Jenkins. 200 = text/plain log chunk; non-200 = application/json error

`GET /api/Build/BuildMilestoneHistory?buildRecordId={id}`
- _Request:_ Query: buildRecordId (int)
- _Response:_ IEnumerable<BuildMilestoneRecordDto> { Id, PreviousBuildMilestoneId/Name, NewBuildMilestoneId/Name, Username, Comment, Timestamp, Actions: [{Name, Type, Message, Timestamp}] }

`POST /api/Membership/SSOCallback`
- _Request:_ Form POST: SAMLResponse (base64 XML), RelayState (base64 URL)
- _Response:_ 302 redirect

`POST /api/Provisioning/Success and /api/Provisioning/Error`
- _Request:_ Success: ProvisioningStatusModel { Id (serverId), Operation, Status, Ip? }. Error: ProvisioningLogModel { Id, Operation, Message }
- _Response:_ 204

`POST (implicit inbound webhooks from scan tools) /api/Coverity/CoverityResults, /api/Protex/..., /api/QwietAI/..., /api/VerDir/..., /api/CodeCoverage/..., /api/Test/..., /api/InterOp/..., /api/BuildSigning/..., /api/AvScan/AntivirusDatVer/.../UpdateAvScan...`
- _Request:_ Tool-specific; see each controller
- _Response:_ Typically 204 or a small Dto

### Flows (multi-step operations)

**Milestone change -> email + downstream job + AV scan + GitHub tag (the main event chain)**
- _Trigger:_ POST /api/Build/BuildMilestoneTransition (BuildController.cs:~250-374)
- _Steps:_
  1. buildService.CreateBuildMilestone(...) inserts BuildMilestonesRecord row
  2. If ECM mocked records exist, buildService.UpdateEcmBuildMilestone(...) per record (external ECM REST call)
  3. Build ActionModel with Product/Component/Build snapshot fields
  4. buildService.GetMilestoneActionConfigs(promotionState) -> list of action class names eligible at the new milestone's promotion state
  5. For each: actionFactory.CreateAction(actionConfig.ClassInfo) — reflection-resolved from 'RadarBackend.Actions.impl.<ClassInfo>' (ActionFactory.cs:9-21). Action types wired: Notify, TriggerJob, TagGithub, TriggerAvScan, SetRetainPermanentlyFlag
  6. action.Execute(actionModel) — each returns IEnumerable<BuildMilestonesAction> (Info/Warning/Error rows)
  7. buildService.AddActionsToBuildMilestone(milestoneRecordId, responses) persists them
  8. Notify action: notificationService.Notify(productId, 'Milestone Change', actionModel) -> renders EmailTemplates/MilestoneChange.liquid with {BuildMilestone, NewBuildMilestone, Username, ProductName, ComponentName, ComponentVersion, BuildNumber} -> SmtpService.SendEmail to subscription.Email
  9. TriggerJob action: looks up JobTriggerConfigs for componentId where config.BuildMilestoneId == newMilestoneId, builds Jenkins job-path + reflected parameters, calls jenkinsService.TriggerBuild(productShortName, OrbitServiceAccountName, jobPath, parameters); on failure SendFailureEmail -> notificationService.Notify(productId, 'Trigger Job Failure', { bodyMessage })
  10. TriggerAvScan action: avScanService.TriggerScan(buildRecordId) submits an AWS Batch job
  11. TagGithub action: bomService.TagGitCodeExport for each git CodeExport associated with the build
- _Outputs:_ BuildMilestonesRecord row + N BuildMilestonesAction rows. Optionally: outbound email to subscribed DL, Jenkins job triggered, AWS Batch job submitted, GitHub tag created. Returned via GET /Build/BuildMilestoneHistory.
- _Failure modes:_
  - If ActionFactory cannot resolve ClassInfo -> InvalidOperationException thrown SYNCHRONOUSLY, aborts the whole transition (no try/catch around the loop in BuildController)
  - Email send errors are SWALLOWED inside EmailService (try/catch + logger.LogError) — caller sees 'success' but no email went out (EmailService.cs:46-52)
  - TriggerJob action sends a failure-notification email when it can't trigger, then returns Error response — but only IF a 'Trigger Job Failure' Notification row + Subscription exist
  - AV scan / GitHub tag failures are captured as Error BuildMilestonesAction rows but do NOT roll back the milestone transition

**Subscribe a product DL to a notification**
- _Trigger:_ POST /api/Notification/Subscription with { ProductId, NotificationId, Email }
- _Steps:_
  1. ProductAction filter validates caller has rights on ProductId
  2. NotificationService.ManageSubscription: validates product+notification exist; validates email domains via EmailService.ValidateDomains against Smtp.ValidEmailDomains
  3. NotificationRepository.ManageSubscription branches: (existing sub + empty email) -> Remove; (existing sub + email) -> Update; (no sub + email) -> Insert
  4. SaveChanges + return FlatSubscription -> SubscriptionDto
- _Outputs:_ Subscription row inserted/updated/deleted
- _Failure modes:_
  - BadRequestException when email domain not in Smtp.ValidEmailDomains (default: mcafee.com, trellix.com)
  - NotFoundException when product or notification missing
  - If neither subscription exists AND email is empty -> returns the bare Notification info (no-op, not an error)

**Inbound webhook -> trigger Jenkins job (the only true outbound-system-friendly webhook)**
- _Trigger:_ POST /api/BuildSystemJob/WebhookJobTrigger (no auth)
- _Steps:_
  1. BackendHelper.GetParameters() reads query string into Dictionary, reads raw body into Parameters['payload']
  2. Extracts jobId + branch (required), removes them from Parameters
  3. Adds orbitGUID to Parameters
  4. BuildSystemJobService.GetJob(jobId) -> Job entity
  5. If type=='mb pipeline' && branch empty -> BranchMissingException (400)
  6. productService.GetServerStatus(productId) — must be 'ready', else InvalidServerStatusException (400)
  7. jenkinsService.TriggerBuild on the Jenkins reverse proxy with username='upstream-process'
- _Outputs:_ Jenkins build queued. Response: TriggerBuildDto { Url, OrbitGuid }. NO BuildRecord row created here — the Jenkins job is expected to call POST /api/Build/BuildRecord itself.
- _Failure modes:_
  - Missing jobId in body/query -> 400 'The job id was not passed in as a parameter.'
  - Missing branch on mb-pipeline jobs -> 400
  - Server not ready -> 400 with current status string
  - No signature validation / no shared secret — anyone with network access can POST

**Provisioner async callback chain (Radar -> RabbitMQ -> orbit-provisioner -> Radar)**
- _Trigger:_ User calls POST /api/Provisioning/Provision (or Reconfigure/Restart/Destroy)
- _Steps:_
  1. ProvisioningService publishes ProvisionMessage/ReconfigureMessage/OperationMessage to one of four RabbitMQ queues: provision/configure/restart/destroy (per CLAUDE.md MessageQueue.cs)
  2. Channel.BasicPublishAsync — fire-and-forget, NO publisher confirms
  3. orbit-provisioner (external) consumes, performs the operation
  4. On completion provisioner calls back POST /api/Provisioning/Success { Id, Operation, Status, Ip? } -> UpdateServerStatus
  5. On error provisioner calls back POST /api/Provisioning/Error { Id, Operation, Message } -> LogError (insert ServerLogging) + UpdateServerStatus to 'Error'
- _Outputs:_ Server.Status transitions through Provisioning/Ready/Error/etc.; ServerLogging row appended on errors
- _Failure modes:_
  - No DLQ visible from Radar side — if orbit-provisioner is down, messages queue indefinitely with no Radar-side awareness
  - ServerLogging never exposed via a GET endpoint — error history is invisible to API consumers

**Out-of-band notification emits (controller/service direct calls)**
- _Trigger:_ Specific mutation endpoints
- _Steps:_
  1. ProductController.Update (when ShortName/LongName change) -> notificationService.Notify(productId, 'Product Name Change', { Username, Old/New Short/Long }) [ProductController.cs:239-251]
  2. ComponentController (when component config name changes) -> notificationService.Notify(productId, 'Component Name Change', { Username, Old/New Short/Long }) [ComponentController.cs:244-256]
  3. DockerImageController.UpdateDockerImage -> 'Docker Config Change' [DockerImageController.cs:142-154]
  4. DockerImageController.Delete -> 'Docker Config Deleted' [DockerImageController.cs:181-191]
  5. JobTriggerConfigService.deleteJobtriggerConfigByJobId (on cascade) -> 'Delete job trigger config' (one per affected component) [JobTriggerConfigService.cs:133, 147]
- _Outputs:_ Synchronous SMTP send if matching Subscription exists; silently no-op (Info-logged) if no Subscription
- _Failure modes:_
  - If the Notification row doesn't exist by that exact Name -> NotificationService.Notify logs error + returns Result, the calling controller does NOT propagate the error (Result is discarded except inside the Notify Action)
  - Email send failures swallowed inside EmailService

### Key files in radar-backend

- `RadarBackend/Controllers/NotificationController.cs` - Sole notification HTTP surface — 2 endpoints (POST Subscription, GET Subscriptions). No list-all-notifications, no get-by-id, no send-on-demand. (`1-47 (full file)`)
- `RadarBackend/Services/impl/NotificationService.cs` - Orchestrator: validates product/notification existence, validates email domain, fans out to EmailService. Notify(productId, name, model) is what all callers use. (`22-51 (Notify), 60-85 (ManageSubscription)`)
- `RadarBackend/Services/impl/EmailService.cs` - Renders Liquid templates (FluidParserWrapper.Parse 'EmailTemplates/{template}.liquid'), composes MimeMessage, calls SmtpService.SendEmail. Errors caught and returned as string (not thrown). (`24-53 (SendEmail), 80-91 (ValidateDomains)`)
- `RadarBackend/Repositories/impl/NotificationRepository.cs` - EF queries for Notification (by id, by name) and Subscription (composite key by productId+notificationId). ManageSubscription is the CRUD branch logic (insert/update/delete in one method). (`29-65 (ManageSubscription), 85-95 (GetSubscriptions left-join)`)
- `RadarBackend/Models/Entities/Notification.cs` - Catalog row (Id/Name/Subject/TemplateName); UC_Notification_Name unique index on Name. (`11-43`)
- `RadarBackend/Models/Entities/Subscription.cs` - Composite-key join (NotificationId, ProductId) + Email string. ONE email field per row, parsed as comma-separated. (`9-30`)
- `RadarBackend/EmailTemplates/*.liquid` - Six Liquid templates: ComponentNameChange, DockerConfigChange, DockerConfigDeleted, GenericBody (used by anything passing { bodyMessage }), MilestoneChange, ProductNameChange. Notification.TemplateName matches the basename. (`MilestoneChange.liquid renders {{BuildMilestone}}/{{NewBuildMilestone}}/{{Username}}/{{ProductName}}/{{ComponentName}}/{{ComponentVersion}}/{{BuildNumber}}`)
- `RadarBackend/Actions/impl/Notify.cs` - The milestone-driven email action. Hard-codes notification name 'Milestone Change' and passes the ActionModel as the Liquid model. (`9-15 (whole class)`)
- `RadarBackend/Actions/impl/TriggerJob.cs` - The milestone-driven Jenkins job-trigger action. Maps JobTriggerConfig rows to Jenkins calls; on failure fires 'Trigger Job Failure' notification via GenericBody template. (`23-44 (orchestration), 48-167 (TriggerSingleJob), 183-186 (SendFailureEmail)`)
- `RadarBackend/Actions/impl/ActionFactory.cs` - Reflection-based resolver: Type.GetType('RadarBackend.Actions.impl.' + name) then serviceProvider.GetService. This is how 'MileStoneChangeAction' config strings become live IAction instances. (`9-21`)
- `RadarBackend/Actions/impl/BaseAction.cs` - Response helpers (Info/Warning/Error) that produce BuildMilestonesAction rows. Standardizes Type ∈ {Info, Warning, Error}. (`27-77`)
- `RadarBackend/Controllers/BuildController.cs` - Hosts the milestone-transition orchestration loop (calls ActionFactory.CreateAction per config) AND the BuildLog write/read endpoints AND the ConsoleLog Jenkins proxy. The MCP's prime event-source. (`365-373 (action loop), 481-503 (BuildLog/Logs), 898-... (ConsoleLog proxy)`)
- `RadarBackend/Controllers/BuildSystemJobController.cs` - Hosts the only true unauthenticated inbound webhook: WebhookJobTrigger. Plus the authenticated Trigger sibling. (`421-442 (Trigger), 487-520 (WebhookJobTrigger)`)
- `RadarBackend/Libraries/impl/BackendHelper.cs` - GetParameters() — the raw-body+query-string parser used by WebhookJobTrigger. Stuffs raw body under Parameters['payload']. (`342-362`)
- `RadarBackend/Attributes/AllowEveryone.cs` - Marker attribute checked by AuthorizationFilter to bypass authorization (not authentication). Applied to 12 actions across Build/BuildSystemJob/Membership/Product controllers; only BuildSystemJob/WebhookJobTrigger is also un-Authorized in practice. (`1-8`)
- `RadarBackend/Filters/AuthorizationFilter.cs` - Custom filter for POSTs; honors AllowEveryone, ROOT group bypass, group-permission check, falls back to ProductAction filter. NOT applied class-wide here — most controllers wire this only on POST verbs. (`14-62`)
- `RadarBackend/Configuration/impl/RadarConfiguration.cs (+IRadarConfiguration.cs)` - Binds Radar:MileStoneChangeAction (the action-chain priority list: '420,SetRetainPermanentlyFlag,orbit:20,TriggerJob,orbit:90,TagGithub,orbit:21,Notify,orbit:20,TriggerAvScan,orbit'). Format is 'priority,ClassName,serviceList' colon-separated. (`10-12`)
- `RadarBackend/Middlewares/HttpRequestSummaryMiddleware.cs` - Adds UserAgent/Referer/X-Real-IP to Serilog diagnostic context — NOT a DB audit log. Combined with UseSerilogRequestLogging() this is the ONLY per-request audit trail and it lives in GCP Cloud Logging, not MSSQL. (`15-26`)
- `RadarBackend/Libraries/impl/BackgroundWorker.cs (+IBackgroundWorker.cs)` - Generic Channel<Func<IServiceProvider,Task>> background queue (BackgroundService). Used ONLY by ProvisioningController. Notification sends are NOT enqueued here — they run on the request thread. (`5-26`)
- `RadarBackend/Models/Entities/BuildLog.cs` - The only first-party time-series-style event store. Indexed on BuildRecordId / Level / Type / CreatedOn. (`10-13 (indexes), 16-36 (columns)`)
- `RadarBackend/Models/Entities/BuildMilestonesAction.cs` - Action execution audit rows attached to milestone transitions. Type ∈ Info/Warning/Error. (`12-29`)
- `RadarBackend/Sql/PermissionsReset/Root.sql` - Lists every endpoint path the ROOT group sees by default. Confirms inventory: notificationcontroller/subscription, buildsystemjobcontroller/webhookjobtrigger, membershipcontroller/ssocallback are all enumerated here. (`49 (webhookjobtrigger), 85 (ssocallback), 87 (notification/subscription)`)
- `RadarBackend/appsettings.json` - MileStoneChangeAction priority chain, Smtp.ValidEmailDomains, Smtp.SmtpHost/Port. NO Slack/Teams/Webhook URL config keys exist. (`57 (action chain), 68-76 (Smtp section)`)

### Open questions / things to verify

- Notification seeding: Notification rows are NOT inserted by any visible EF migration (20250808145157_InitialCreate.cs only creates the table; later migrations don't seed it either). Question: where do the seven hard-coded notification names ('Milestone Change', 'Trigger Job Failure', 'Component Name Change', 'Product Name Change', 'Docker Config Change', 'Docker Config Deleted', 'Delete job trigger config') get inserted in real environments? Probably a manual DB script or a baseline DB restore step that's outside the repo.
- If 'Trigger Job Failure' notification name doesn't exist as a Notification row, then TriggerJob.SendFailureEmail will log 'notification config' NotFoundException and the calling Action will still return the original Error response — confirmed via NotificationService.Notify(). This means a misconfigured DB silently loses failure visibility. Worth verifying in real environments.
- ServerLogging is written but never read by any visible endpoint. Question: is it queried via SQL directly by an operator dashboard outside Radar? If so the MCP should add an unblessed direct-query tool.
- DockerImagesAuditLog / DockerNodesAuditLog / BuildConfigurationValuesAuditLog / BuildConfigurationGroupsAuditLog / BuildConfigurationGroupValueAuditLog: zero C# writers, zero readers. These are DB-trigger populated. Confirming there are SQL triggers (likely in a baseline schema script not committed here) — if so, exposing read-only queries on them would be useful audit material.
- BuildLog.Level values: code doesn't enumerate canonical strings (Info/Warning/Error vs Debug/Trace?). To build a Level filter for the MCP, need to either grep callers in orbit-pypeline / pipeline-common or document the de facto values.
- WebhookJobTrigger has NO HMAC signature check or shared-secret verification. The seed permission row exists ('buildsystemjobcontroller/webhookjobtrigger') but with no auth gating that grant is academic. Is there an upstream WAF / IP allowlist? Worth confirming before suggesting MCP users invoke it from arbitrary networks.
- ConsoleLog incremental fetch — does Jenkins respond with an X-More-Data + X-Text-Size header that the C# proxy preserves, or does the proxy strip them? Need to test against a live instance to know whether the MCP can correctly chunk-tail.
- Does the milestone transition loop swallow per-action exceptions? BuildController.cs:365-373 has no try/catch around action.Execute — an exception thrown by one action will abort all subsequent actions AND fail the whole milestone transition request, even though the transition itself was already persisted. Worth verifying because this affects 'partial success' semantics that an MCP tool would need to surface.
- Notification.Notify runs SYNCHRONOUSLY on the request thread (no BackgroundWorker.Enqueue). High-volume milestone transitions could be slowed by SMTP. The BackgroundWorker exists and is wired but is only used by ProvisioningController.

---

## Miscellaneous Controllers + Dependent-Chain Composite Tools

### Summary

Beyond the headline Auth/Product/Component/Build/BOM/Job controllers that are already documented in `radar-api.md`, Radar exposes ~14 smaller controllers that are essential glue for a QA-grade MCP: `Index`, `Navigation`, `Query`, `Validation`, `User`, `CostCenter`, `Proxy`, `Version`, `BuildConfiguration`, `JobTriggerConfig`, `Server`, `Provisioning`, `Notification`, `BuildSystemMappings`, `ArtifactoryInstance`, `GithubInstance`, plus the per-tool scan controllers (`Coverity`, `QwietAi`, `VerDir`, `Protex`, `CodeCoverage`, `BuildSigning`, `Signing`, `DockerImage`, `Test`, `InterOp`, `Artifacts`). These exist because **Radar is the system-of-record join point**: a Jenkins URL, a Git commit, a PR number, a service-account login, or an external build system's project name all need a translation step into Radar's `(ProductId, ComponentConfigId, BuildSystemJobId, BuildRecordId)` 4-tuple before any deeper action becomes possible. The real value of a Radar MCP is **NOT wrapping these endpoints 1:1** — that just shifts the n+1-lookup problem onto Claude. It's exposing ~12 composite operations that chain these lookups internally (e.g., "from Jenkins URL → BuildRecord", "from PR commit → every affected build", "from BuildRecordId → full RTQA-readiness report", "create product/component/job in one shot", "promote build through gated milestones + notify"). Each composite encodes the cross-controller orchestration that QA scripts repeatedly stitch together by hand today. Most chains terminate at `BuildRecordId`, the universal key.

### Entities

**Server** (`RadarBackend/Services/impl/ProvisioningService.cs:59-78`)
- _Purpose:_ Per-product Jenkins controller VM record - status string is the gate for almost every mutating endpoint (must be 'ready'). One Server per active Product.
- _Fields:_ `ServerId`, `VMName`, `TemplateName`, `TemplateVersion`, `VMSize`, `CreatedOn`
- _FKs:_ `Product.ProductId`
- _Enums/statuses:_
  - none (never provisioned)
  - provisioning
  - configuring
  - ready
  - error
  - destroying
  - terminating
  - renaming
- _Lifecycle:_ Created via /Provisioning/Provision -> RabbitMQ -> orbit-provisioner -> /Provisioning/Success or /Provisioning/Error callbacks. Destroyed via /Destroy. Renamed via /Update flow on Product.

**BuildConfigurationValue** (`RadarBackend/Controllers/BuildConfigurationController.cs:22-272`)
- _Purpose:_ Key-value config served to pypeline and Jenkins controllers at every build start. Grouped by topic (e.g. ORBIT_PYPELINE).
- _Fields:_ `Id`, `Key`, `Value`, `Description`
- _FKs:_ `BuildConfigurationGroup.Id`
- _Lifecycle:_ CRUD via /BuildConfiguration/Create|Update|Delete|AddValueToGroup. Read on every pipeline start.

**JobTriggerConfig** (`RadarBackend/Controllers/JobTriggerConfigController.cs:24-190`)
- _Purpose:_ Cascading downstream-job trigger (e.g. Build job -> QA job -> Release job). One source-job emits, one target-job is triggered with optional branch/params.
- _Fields:_ `Id`, `Name`, `SourceConfigId`, `TargetJobId`, `TargetBranch`
- _FKs:_ `BuildSystemJob.Id (source via SourceConfigId)`, `BuildSystemJob.Id (target via TargetJobId)`
- _Lifecycle:_ Created via /JobTriggerConfig POST. Deleted automatically when parent BuildSystemJob is deleted (see BuildSystemJobController:407-412).

**Subscription** (`RadarBackend/Controllers/NotificationController.cs:22-46`)
- _Purpose:_ Product-level notification subscription - binds a (ProductId, NotificationId, Email) for events like 'Product Name Change', 'Docker Config Change', 'Component Name Change', milestone advances.
- _Fields:_ `ProductId`, `NotificationId`, `Email`
- _FKs:_ `Product.ProductId`, `Notification.Id`
- _Lifecycle:_ Managed via /Notification/Subscription POST (upsert). Fired by INotificationService.Notify from many controllers.

**ArtifactoryInstance** (`RadarBackend/Controllers/ArtifactoryInstanceController.cs:14-44`)
- _Purpose:_ Registry of Artifactory hosts (Trellix prod, Skyhigh, etc.). Referenced by BuildRecord.ArtifactoryUrl, CodeExport.LfsArtifactoryInstance, ArtifactoryDependency.
- _Fields:_ `Id`, `Name`, `Domain`, `Active`
- _Lifecycle:_ Read-only via API (/GetAll, /GetByName). Managed in DB directly.

**GithubInstance** (`RadarBackend/Controllers/GithubInstanceController.cs:14-23`)
- _Purpose:_ Registered GHE hosts. Provides CloneUrl format string + Domain + UseProxy flag. Drives Proxy bypass list (Proxy/Settings) and is required for any job creation.
- _Fields:_ `Id`, `Domain`, `CloneUrl`, `UseProxy`, `Active`
- _Lifecycle:_ Read-only via /GithubInstance/GetAll. Used internally by BomService.SplitScmUrl to resolve commits.

**BuildSystemMapping** (`RadarBackend/Controllers/BuildSystemMappingsController.cs:18-50`)
- _Purpose:_ External-build-system project-name -> Radar product/component lookup. Used by /Build/Create for non-Jenkins builders.
- _Fields:_ `ProductName`, `ComponentName`
- _Lifecycle:_ Read-only via /GetBuildSystemMapping. Maintained in DB directly.

**CostCenter (DTO)** (`RadarBackend/Controllers/CostCenterController.cs:11-26`)
- _Purpose:_ Per-user/per-product cost-center info (Cost_Center, Business_Group, Business_Unit). Pulled into Product on create from logged-in admin (ProductController.cs:87-89).
- _Fields:_ `Cost_Center`, `Business_Group`, `Business_Unit`
- _Lifecycle:_ Read-only computed. Called by pypeline before every node provision (per radar-api.md).

**VMTemplate** (`RadarBackend/Controllers/ProvisioningController.cs:84-85`)
- _Purpose:_ Catalog of available VM templates for Jenkins server provisioning (e.g. 'OrbitJenkins'). Versioned, drives /Version/PipelineCommon lookup.
- _Fields:_ `Name`, `Version`
- _Lifecycle:_ Read-only via /Provisioning/Templates.

**BuildRecord (cross-ref)** (`RadarBackend/Controllers/BuildController.cs:112-223`)
- _Purpose:_ The universal join key (BuildRecordId). Most miscellaneous controllers ultimately read/write keyed by this. Has BuildUrl (Jenkins URL), Guid (correlation), AvScanStatus, WhitelistingStatus, BuildMilestone.
- _Fields:_ `BuildRecordId`, `Guid`, `BuildNumber`, `PackageNumber`, `BuildUrl`, `ProductId`, `ComponentId`, `BuildMilestone`
- _Lifecycle:_ Created via POST /Build/BuildRecord; promoted via /BuildMilestone; cleaned via /CleanUp.

### Endpoints

| Method | Path | Purpose | Auth | Callers | Prerequisites |
|---|---|---|---|---|---|
| GET | `/v1/api/Navigation/Navigation` | Build the product->component->version tree for the UI sidebar in one call. Single-shot taxonomy enumeration. | JWT | Radar UI sidebar on first page load. | - |
| GET | `/v1/api/Query/Products` | List active products + their components. Heavier sibling to Product/GetAllProducts. | JWT | UI dashboards, MCP discovery. | - |
| GET | `/v1/api/Query/Components` | Flat list of all active components across all products. | JWT | Cross-product search. | - |
| GET | `/v1/api/Query/ProductID` | Short-name -> integer ProductId. Returns -1 when not found (does NOT 404). | JWT | Every pypeline/Jenkins script that has a product short-name and needs the int FK. | - |
| GET | `/v1/api/Query/ComponentID` | componentName+version -> ComponentId. Returns -1 when not found. | JWT | pypeline before BuildRecord create. | - |
| GET | `/v1/api/Query/ComponentShortName \| /ComponentLongName \| /ComponentVersionAsString \| /ProductLongName \| /ProductShortName` | Reverse-lookup family. Returns 'Not Found' string (not 404) when missing. | JWT | Email/notification templates, dashboards. | - |
| GET | `/v1/api/Query/ComponentVersions` | All known versions for a given component name (across config rows). | JWT | Build picker dropdowns. | - |
| GET | `/v1/api/Validation/ProductNameValidation \| /ComponentNameValidation \| /ComponentVersionValidation` | Pre-flight existence check before attempting to Create. Returns {IsValid: bool}. | JWT | UI form validation. | - |
| GET | `/v1/api/User/GetUsername \| /GetId` | Echo current JWT user. Reads ClaimTypes.NameIdentifier and ClaimTypes.Name from the token. | JWT | UI greeting; MCP whoami. | Membership/Authenticate or AuthenticateService |
| GET | `/v1/api/CostCenter/Get` | Resolve cost-center triple for a product (and optional buildSystemLogin). Cited as called on EVERY provision by pypeline. | JWT | orbit-pypeline before node createPod. | - |
| GET | `/v1/api/Proxy/Settings` | Returns ProxyHost+Port+ bypass list (domains of GithubInstances with UseProxy=false + active ArtifactoryInstances). Single-call network config for pipeline scripts. | JWT | pypeline at init; build-node scripts. | - |
| GET | `/v1/api/Version/Version` | Radar backend assembly version. Used for compatibility checks. | JWT | Health/version probes. | - |
| GET | `/v1/api/Version/PipelineCommon` | Deduces deployed pipeline-common Groovy library version by reading the latest OrbitJenkins server template, looking up that template's Build record, and extracting the PIPELINE_COMMON_VERSION build parameter. THREE-CALL CHAIN encoded in one endpoint. | JWT | Release-validation; CI drift checks. | productService.GetServers (TemplateName=='OrbitJenkins'); buildService.GetBuildRecord('jenkins-templates', ...); buildService.GetBuildParameters |
| GET/POST | `/v1/api/BuildConfiguration/{GetGroups,GetValues,GetValuesForGroup,GetValue,CreateGroup,UpdateGroup,DeleteGroup,CreateValue,UpdateValue,DeleteValue,AddValueToGroup,RemoveValueFromGroup}` | Full CRUD on key-value config used by pypeline + Jenkins server scripts. GetValuesForGroup is the hot path - pypeline reads ORBIT_PYPELINE group every build. | JWT (no [ProductAction] - global config) | pypeline init; Radar UI Admin/Configuration page. | - |
| GET | `/v1/api/JobTriggerConfig/Triggers` | One-shot bundle: all job-trigger configs for a product + all available parameter-config types. UI uses this to draw the triggers page. | JWT | UI Triggers page. | - |
| GET | `/v1/api/JobTriggerConfig/GetJobBranches` | Live discovered branches for an mb-pipeline job. Proxies to Jenkins at request time - branch list is NOT cached in Radar. Requires server 'ready'. | JWT | Trigger UI dropdown. | BuildSystemJob/GetBuildSystemJobByJobId; Provisioning server ready |
| GET | `/v1/api/JobTriggerConfig/GetJobParameters` | Live job parameters from Jenkins for a (job, branch). Proxies to Jenkins. | JWT | Trigger UI param builder. | BuildSystemJob lookup; server ready |
| POST | `/v1/api/JobTriggerConfig/JobTriggerConfig \| /EditJobTriggerConfig \| /DeleteJobTriggerConfig` | CRUD on cascading build-triggers (source job emits -> target job runs). | JWT + [ProductAction(BuildSystemJobIdInModel,'TargetJobId')] or (JobTriggerConfigIdInModel,'Id') | UI Triggers page. | - |
| POST | `/v1/api/Server/RunScript` | Execute one of the catalog'd Groovy scripts on a product's Jenkins controller (read-eval, no arbitrary code - script names are whitelisted by ServerService). | JWT | Admin tooling; QA scripts. | Provisioning server ready |
| POST | `/v1/api/Server/BulkRunScript` | Same script across up to 16 product Jenkins instances in PARALLEL. Each spawn gets its own DI scope (EF Core is not thread-safe). Catches per-product exceptions and surfaces them per-row. | JWT | Fleet-wide ops (apply same script everywhere). | Each product's server must be ready |
| GET | `/v1/api/Server/GetScripts` | Discover catalog of available scripts + their declared parameters (parsed from script source). | JWT | UI script picker; MCP discovery. | - |
| GET | `/v1/api/Provisioning/Server` | Single server by id. | JWT | UI Server panel. | - |
| POST | `/v1/api/Provisioning/Provision \| /BulkProvision` | Provision (or fleet-provision) Jenkins server VMs. Async via IMessageQueue -> orbit-provisioner. Bulk uses IBackgroundWorker to fire-and-forget per id. | JWT + ProductAction | UI Servers page; product onboarding flow. | Product/Create; Provisioning/Templates |
| POST | `/v1/api/Provisioning/Destroy \| /BulkDestroy \| /Reboot \| /BulkReboot \| /Reconfigure \| /BulkReconfigure` | Lifecycle ops on servers. All async via RabbitMQ. Bulk variants enqueue per-id. | JWT + ProductAction | UI Servers page; cleanup scripts. | - |
| POST | `/v1/api/Provisioning/Success \| /Error` | INBOUND CALLBACKS from orbit-provisioner. /Error logs + flips status to Error; /Success accepts {Id, Operation, Status[, Ip]}. | JWT (provisioner has a long-lived service token) | orbit-provisioner ONLY. | - |
| GET | `/v1/api/Provisioning/Templates` | Catalog of VM templates available for /Provision. | JWT | Provisioning UI. | - |
| GET | `/v1/api/Provisioning/GetActiveVMs` | All VM names currently registered. Sanity-check vs cloud-side reality. | JWT | Admin tooling. | - |
| POST/GET | `/v1/api/Notification/Subscription \| /Subscriptions` | Per-product event subscription. POST upserts (ProductId, NotificationId, Email) - NOT additive. GET lists for a product. Fired internally by Product/Update, Component/Update, DockerImage/Update etc. | JWT + [ProductAction(ProductIdInModel,'ProductId')] | UI Notifications tab. | - |
| GET | `/v1/api/BuildSystemMappings/GetBuildSystemMapping` | External-system project-name -> Radar (product, component). Required as the FIRST step for /Build/Create from non-Jenkins builders. | JWT | External CI integrations (radar-uploader, etc.). | - |
| GET | `/v1/api/ArtifactoryInstance/GetAll \| /GetByName` | List active Artifactory hosts; resolve one by name (needed for /Build/ArtifactoryUrl and /Bom/CodeExport with LFS). | JWT | pypeline; UI artifact UI. | - |
| GET | `/v1/api/GithubInstance/GetAll` | All registered GHE hosts with CloneUrl+Domain+UseProxy+Active. Called at every pipeline start (per radar-api.md). | JWT | pypeline; BuildSystemJob/Create as prereq for GithubInstanceId. | - |
| GET | `/` | Anonymous health/info page returning a string identifier. The ONLY unauthenticated endpoint in the surface. | NONE | Health monitors, load balancers. | - |
| POST | `/v1/api/Build/CleanUp` | Mark a set of BuildRecordIds as cleaned-up (artifact retention sweep). Takes the JWT user as cleanup-by. | JWT | Retention/cleanup jobs. | - |
| POST | `/v1/api/Build/SetS3Copied \| /Note \| /RescheduleAvScan \| /RetainBuildPermanently` | Operational toggles on a single BuildRecord. Retain-permanently is the manual override of the milestone-based retention policy. | JWT + [ProductAction(BuildRecordIdInModel,...)] | Admin scripts. | - |

#### Request / response shapes

`GET /v1/api/Navigation/Navigation`
- _Request:_ (none)
- _Response:_ IEnumerable<ProductNodeDto>

`GET /v1/api/Query/Products`
- _Request:_ (none)
- _Response:_ IEnumerable<ProductDto>

`GET /v1/api/Query/Components`
- _Request:_ (none)
- _Response:_ IEnumerable<ComponentDto>

`GET /v1/api/Query/ProductID`
- _Request:_ ?productName=<string>
- _Response:_ {Result: int}

`GET /v1/api/Query/ComponentID`
- _Request:_ ?componentName=&componentVersion=[&productName=]
- _Response:_ {Result: int}

`GET /v1/api/Query/ComponentShortName \| /ComponentLongName \| /ComponentVersionAsString \| /ProductLongName \| /ProductShortName`
- _Request:_ ?componentId= OR ?productId=
- _Response:_ {Result: string}

`GET /v1/api/Query/ComponentVersions`
- _Request:_ ?componentName=
- _Response:_ IEnumerable<string>

`GET /v1/api/Validation/ProductNameValidation \| /ComponentNameValidation \| /ComponentVersionValidation`
- _Request:_ ?productName= [&componentName= [&componentVersion=]]
- _Response:_ ValidationResult{IsValid:bool}

`GET /v1/api/User/GetUsername \| /GetId`
- _Request:_ (none)
- _Response:_ {Username:string} or {UserId:int}

`GET /v1/api/CostCenter/Get`
- _Request:_ ?productShortName=X[&buildSystemLogin=Y]
- _Response:_ CostCenterDto{Cost_Center, Business_Group, Business_Unit}

`GET /v1/api/Proxy/Settings`
- _Request:_ (none)
- _Response:_ ProxySettingsDto

`GET /v1/api/Version/Version`
- _Request:_ (none)
- _Response:_ string (e.g. '1.42.0.123')

`GET /v1/api/Version/PipelineCommon`
- _Request:_ (none)
- _Response:_ string (semver)

`GET/POST /v1/api/BuildConfiguration/{GetGroups,GetValues,GetValuesForGroup,GetValue,CreateGroup,UpdateGroup,DeleteGroup,CreateValue,UpdateValue,DeleteValue,AddValueToGroup,RemoveValueFromGroup}`
- _Request:_ Group/Value model objects
- _Response:_ BuildConfigurationGroupDto / dict<string,string> / 204

`GET /v1/api/JobTriggerConfig/Triggers`
- _Request:_ ?productId=
- _Response:_ TriggersDto{Triggers, Configs}

`GET /v1/api/JobTriggerConfig/GetJobBranches`
- _Request:_ ?id=<buildSystemJobId>
- _Response:_ IEnumerable<string>

`GET /v1/api/JobTriggerConfig/GetJobParameters`
- _Request:_ ?id=&branch=
- _Response:_ JenkinsJobUrlAndParamsDto

`POST /v1/api/JobTriggerConfig/JobTriggerConfig \| /EditJobTriggerConfig \| /DeleteJobTriggerConfig`
- _Request:_ CreateTriggerModel / EditTriggerModel / DeleteByIdModel
- _Response:_ TriggerDto or 204

`POST /v1/api/Server/RunScript`
- _Request:_ ServerScriptModel{ScriptName, Parameters, ProductId}
- _Response:_ JenkinsResponse{output, error}

`POST /v1/api/Server/BulkRunScript`
- _Request:_ ServersScriptModel{ProductIds[], ScriptName, Parameters}
- _Response:_ IEnumerable<JenkinsResponse>

`GET /v1/api/Server/GetScripts`
- _Request:_ (none)
- _Response:_ IEnumerable<JenkinsScriptDto>

`GET /v1/api/Provisioning/Server`
- _Request:_ ?serverId=
- _Response:_ ServerDto

`POST /v1/api/Provisioning/Provision \| /BulkProvision`
- _Request:_ ProvisionProductModel{ProductId,TemplateName,TemplateVersion,VMSize,Active}
- _Response:_ ServerDto (single) or 204 (bulk)

`POST /v1/api/Provisioning/Destroy \| /BulkDestroy \| /Reboot \| /BulkReboot \| /Reconfigure \| /BulkReconfigure`
- _Request:_ ActionByServerId{ServerId} or ActionByServerIds{ServerIds[]}
- _Response:_ 204

`POST /v1/api/Provisioning/Success \| /Error`
- _Request:_ ProvisioningStatusModel or ProvisioningLogModel
- _Response:_ 204

`GET /v1/api/Provisioning/Templates`
- _Request:_ (none)
- _Response:_ IEnumerable<VMTemplate>

`GET /v1/api/Provisioning/GetActiveVMs`
- _Request:_ (none)
- _Response:_ IEnumerable<string>

`POST/GET /v1/api/Notification/Subscription \| /Subscriptions`
- _Request:_ SubscriptionModel{ProductId, NotificationId, Email}
- _Response:_ SubscriptionDto

`GET /v1/api/BuildSystemMappings/GetBuildSystemMapping`
- _Request:_ ?value=&buildSystemName=
- _Response:_ BuildSystemMappingDto{ProductName, ComponentName}

`GET /v1/api/ArtifactoryInstance/GetAll \| /GetByName`
- _Request:_ (none) or ?name=
- _Response:_ IEnumerable<ArtifactoryInstanceDto> or ArtifactoryInstanceDto

`GET /v1/api/GithubInstance/GetAll`
- _Request:_ (none)
- _Response:_ IEnumerable<GithubInstanceDto>

`GET /`
- _Request:_ (none)
- _Response:_ string

`POST /v1/api/Build/CleanUp`
- _Request:_ int[] (BuildRecordIds)
- _Response:_ 204

`POST /v1/api/Build/SetS3Copied \| /Note \| /RescheduleAvScan \| /RetainBuildPermanently`
- _Request:_ BuildRecordId-keyed models
- _Response:_ 204

### Flows (multi-step operations)

**Jenkins URL -> Radar BuildRecord**
- _Trigger:_ QA pastes a Jenkins build URL (e.g. https://jenkins.../job/Foo/job/main/123/) and needs the matching BuildRecord
- _Steps:_
  1. Parse URL -> extract productShortName (root folder), componentShortName (subfolder), jobName, branch, buildNumber (per orbit-pypeline conventions documented in radar-api.md UI->backend mapping)
  2. GET /Product/GetProductByShortName?shortName=<productShortName> -> Product{ProductId}
  3. GET /BuildSystemJob/GetBuildSystemJobIdByName?productName=&componentName=&jobName= -> {BuildSystemJobId}  (BuildSystemJobController.cs:457-475)
  4. GET /Build/BuildRecord?componentName=&componentVersion=&buildNumber=&type=Build -> BuildRecordDto  (BuildController.cs:86-105)
  5. Alternative: if the Jenkins build emitted an orbitGUID, prefer GET /Build/GetBuildByGuid?guid=<guid>  (BuildController.cs:951-957) - O(1) by Guid index
- _Outputs:_ BuildRecordDto including BuildRecordId, BuildUrl, BuildMilestone, AvScanStatus
- _Failure modes:_
  - Product short name 'Not Found' (404)
  - Job exists in Jenkins but NOT in Radar (created out-of-band) - BuildSystemJobRepository.GetJobs filters by Active flags
  - BuildNumber > 1 but no BuildRecord (build was triggered manually in Jenkins UI without radar.call())

**PR# / commit SHA -> every Radar BuildRecord that included that PR**
- _Trigger:_ Investigating a regression - 'which builds shipped commit abc1234?'
- _Steps:_
  1. GH API: resolve PR# -> head commit SHA (out-of-band, via gh CLI/REST)
  2. Iterate active Products: GET /Product/GetAllProducts -> filter to relevant org/repo
  3. For candidate components: POST /Build/GetBuildsForComponent (BuildController.cs:833-857) with date filter
  4. For each candidate BuildRecord: GET /Bom/ExternalBom?buildRecordId= -> inspect CodeExports[].ScmCommit  (BomController.cs:322-333) and OrbitDependencies[].DependencyBuildRecordId
  5. Recurse into OrbitDependency build records (BomService.GetDependencyGraph - BomController.cs:341-345) to catch transitive inclusions
  6. Filter results where any CodeExport.SourceCode.ScmCommit == target SHA
- _Outputs:_ List[{BuildRecordId, Product, Component, Version, BuildNumber, BuildMilestone, MatchType (direct\|transitive)}]
- _Failure modes:_
  - Commit not yet in any BOM (build still in progress) - poll later
  - Squash-merged PRs change the SHA - must search by merge-commit AND PR-head
  - BOM not yet posted - DoesBomExist returns false (BomController.cs:64-67)
  - Transitive depth unbounded - cap recursion at depth=N via BuildDependencyGraph?depth=N

**Create Product + Component + Job end-to-end**
- _Trigger:_ Onboarding a new component to Orbit
- _Steps:_
  1. POST /Product/Create body={ShortName,LongName} -> {Id:productId}  (ProductController.cs:52-95). [AllowEveryone] - any authed user. Auto-adds current user via membershipService.AddUsersToProduct.
  2. POST /Provisioning/Provision body={ProductId,TemplateName:'OrbitJenkins',TemplateVersion,VMSize:'small',Active:true} -> ServerDto (async; goes to RabbitMQ -> orbit-provisioner)
  3. POLL: GET /Product/Server?productId= until ServerStatus == 'ready'  (productService.GetServerStatus)
  4. POST /Component/CreateConfig body={productId,shortName,longName,whitelistingPromotionState,whitelistingExclusions[]} -> {Id:componentConfigId}  (ComponentController.cs:42-90)
  5. GET /GithubInstance/GetAll -> pick GithubInstanceId
  6. POST /BuildSystemJob/Create body={Name,ComponentConfigId,Type:'mb pipeline'|'pipeline',ScmProvider:'github',ScmScriptPath:'.orbit/standard.groovy',RepoOwner,RepoName,GithubInstanceId,...} -> {JenkinsUrl,Id:jobId}  (BuildSystemJobController.cs:99-210). Validates GHE repo exists via backendHelper.SearchForRepoForOwner.
  7. (optional) POST /JobTriggerConfig/JobTriggerConfig body={Name,SourceConfigId,TargetJobId:<jobId>,TargetBranch} to chain a downstream job
- _Outputs:_ Full product onboarded: ProductId, ServerId (ready), ComponentConfigId, BuildSystemJobId, JenkinsUrl
- _Failure modes:_
  - Short name regex violation (BackendHelper.validateAgainstTaxonomyNameRegEx; underscores in product name banned ProductController.cs:270-273)
  - Server provision timeout (no callback within N min - check /Provisioning/Server status='error')
  - RepoOwner does not own RepoName on the GithubInstance
  - Job creation requires status=='ready' (BuildSystemJobController.cs:113-117) - fails if server still configuring

**Trigger build -> wait -> get BOM + console + results**
- _Trigger:_ QA wants to trigger a job, see its outcome, pull every artifact
- _Steps:_
  1. POST /BuildSystemJob/Trigger body={Id:jobId,Branch,Parameters{}} -> {JobUrl,orbitGUID}  (BuildSystemJobController.cs:427-442). Auto-injects orbitGUID for correlation.
  2. POLL: GET /Build/GetBuildByGuid?guid=<orbitGUID> every Ns - returns 404 until pipeline-common's radar.call() posts the BuildRecord. Then returns BuildRecordDto with BuildRecordId.
  3. POLL: GET /Build/BuildMilestone?... or GET /Build/BuildMilestoneHistory?buildRecordId= - watch for terminal milestone (BUILD PASSED=20, BUILD FAILED=15, RTQA=100)
  4. GET /Build/ConsoleLog?buildRecordId=&start=0 (BuildController.cs:898-930) - PROXIES to Jenkins cleanLogText/progressiveText. Stream by advancing start.
  5. GET /Bom/Bom?buildRecordId= -> BomDto
  6. GET /Bom/BuildDependencyTable?buildRecordId= -> all OrbitDependencies, EcmDependencies, ArtifactoryDependencies, CodeExports
  7. GET /Test/TestResults?buildRecordId= + /InterOp/InterOpTestResults + /CodeCoverage/CodeCoverageResults + /Coverity/CoverityResults + /QwietAi/Scans + /VerDir/VerDirResults + /Protex/ProtexResults + /Artifacts/Artifacts
- _Outputs:_ Full end-to-end build observation: status, console, BOM, all scan results, artifacts
- _Failure modes:_
  - Server status != 'ready' at trigger time -> InvalidServerStatusException 400
  - Multibranch pipeline triggered without Branch -> BranchMissingException 400 (BuildSystemJobController.cs:562-565)
  - orbitGUID never appears because radar.call() crashed before BuildRecord POST
  - ConsoleLog rejects if build's CreatedOn predates server re-provision (BuildController.cs:915-918)
  - RescheduleAvScan needed if AV is stuck (POST /Build/RescheduleAvScan)

**Promote build through gated milestones with auto-actions + notifications**
- _Trigger:_ Manual RTQA promotion after validation passes
- _Steps:_
  1. GET /Build/BuildMilestoneProgressions?buildRecordId= -> list of valid next milestones (BuildController.cs:396-403)
  2. POST /Bom/LockBom body={BuildRecordId} - REQUIRED before promoting past gating milestones (BomController.cs:269-289)
  3. POST /Build/BuildMilestone body={BuildRecordID, BuildMilestone:'RTQA', Comment, TagGithub:true|false, CustomTag} -> IEnumerable<BuildMilestoneRecordDto>  (BuildController.cs:252-375). Internally: runs MileStoneChangeValidation chain; runs MileStoneChangeAction chain (SetRetainPermanentlyFlag, TriggerJob, Notify) keyed by promotion state; updates ECM master records; appends history.
  4. GET /Build/BuildMilestoneHistory?buildRecordId= -> confirm advance
  5. (side-effect happens automatically) Notification chain fires via INotificationService.Notify for subscribers
- _Outputs:_ Build advanced; ECM mocked records updated; subscribers emailed; optional downstream jobs triggered
- _Failure modes:_
  - Validation chain rejects (e.g. test results missing) -> 400 BadRequest with validator response (BuildController.cs:289-300)
  - Locked-BOM requirements not met
  - Trying to skip states - milestone progression enforces graph
  - ECM master record lookup empty -> only logs info, does not fail (BuildController.cs:322-327)

**Add user to product (Jenkins-synced)**
- _Trigger:_ Adding a contributor to a product
- _Steps:_
  1. GET /Membership/Users -> resolve target username(s) to userIds
  2. POST /Membership/AddUsersToProduct body={userIds[],productId}  (MembershipController.cs:540-566). Requires server.Status=='ready'. Pulls LDAP entries for each user (membershipService.GetLdapUsers), then jenkinsService.UpdateUserRoles(productShortName, users, 'product_user', true) - SYNCS TO JENKINS - then writes ProductGroupUser rows.
  3. (optional) POST /Membership/UpdateProductGroupUser body={userId,productId,groupId} to put user in a non-default product group  (MembershipController.cs:619-650). Enforces AdminWillExistAfterUpdate.
- _Outputs:_ User now appears in Jenkins folder ACL AND Radar product permission table
- _Failure modes:_
  - Server not ready -> 400 InvalidServerStatusException
  - User id not in LDAP -> 400 'invalid user'
  - Last admin removal blocked: AdminWillExistAfterRemoval check (MembershipController.cs:586-590)

**Service-account login + product enumeration + permission audit**
- _Trigger:_ MCP boot - need to know what this service token can do
- _Steps:_
  1. POST /Membership/AuthenticateService body={username,password} -> {Token,Expiry}. (OR use the long-lived token from Vault as orbit_radar_cred.)
  2. GET /Membership/LoggedInUserPermissions Auth: Bearer -> {isRoot, global:[perms], productGroups:[{name,permissions,productIds}]}  (MembershipController.cs:694-734)
  3. GET /Membership/Permissions -> universe of permission strings to compare against (MembershipController.cs:458-481)
  4. GET /Product/GetAllProducts -> intersect with permissions to know what's actionable
- _Outputs:_ Capability matrix: which products this token can mutate, which it can only read
- _Failure modes:_
  - Bad service-account password -> 401
  - Token has expired (interactive token issued 24h ago via /Authenticate path) - call /Membership/RefreshToken

**Fleet-wide Groovy script execution + result aggregation**
- _Trigger:_ 'Apply this Groovy script to every Jenkins controller'
- _Steps:_
  1. GET /Server/GetScripts -> verify ScriptName is in the whitelist (ServerController.cs:42-46)
  2. GET /Product/Servers -> all servers (productService.GetServers)
  3. Filter to status=='ready' productIds
  4. POST /Server/BulkRunScript body={ProductIds[], ScriptName, Parameters} -> IEnumerable<JenkinsResponse>  (ServerController.cs:60-83). Runs up to 16 in parallel with per-thread DI scope. Catches per-product exceptions into {productId, error} entries.
  5. Aggregate: bucket responses by success/error; surface error rows for retry
- _Outputs:_ Per-product script output; failure ledger
- _Failure modes:_
  - Some products have status != 'ready' - script throws InvalidServerStatusException for those, captured per-row
  - Script name not in catalog -> 404 ScriptNotFound
  - Parallelism cap 16 - very large fleets serialize

**RTQA-readiness gate report for a build**
- _Trigger:_ Before promoting a build, want a single 'is this build safe to ship to QA?' verdict
- _Steps:_
  1. GET /Build/BuildRecord?buildRecordId= -> base record (BuildMilestone, AvScanStatus, WhitelistingStatus)
  2. GET /Build/HighLevelBuildReport?productName=&componentName=&componentVersion=&buildNumber=&branch= -> KPI summary  (BuildController.cs:429-)
  3. GET /Bom/Bom + /Bom/BuildDependencyTable -> verify BOM exists + locked (BomService.IsBomLocked)
  4. GET /Test/TestResults + /InterOp/InterOpTestResults -> any Failed? any Pending?
  5. GET /CodeCoverage/CodeCoverageResults -> threshold check
  6. GET /Coverity/CoverityResults -> NewDefectsFound count
  7. GET /QwietAi/Scans + /VerDir/VerDirResults + /Protex/ProtexResults -> security/compliance status
  8. GET /Build/BuildMilestoneProgressions -> is RTQA in the allowed list? (if not, gates are unmet)
  9. GET /Artifacts/Artifacts -> artifacts present + AV-scanned
- _Outputs:_ Composite report {ready:bool, blockers:[...], warnings:[...]}
- _Failure modes:_
  - Some scan controllers return empty array when no data submitted - distinguish 'absent' (gate failure) from 'present and clean'
  - BuildMilestoneProgressions requires the build to exist + BomLockable - throws BuildNotFoundException for stale BRIs

**External (non-Jenkins) build ingest in one shot**
- _Trigger:_ External CI (e.g. radar-uploader, an internal team's Bamboo) wants to post a whole completed build
- _Steps:_
  1. GET /BuildSystemMappings/GetBuildSystemMapping?value=<external-project>&buildSystemName=<sys> -> {ProductName, ComponentName} (BuildSystemMappingsController.cs:33-49). Required FIRST step - external project names don't match Radar taxonomy.
  2. POST /Build/Create body={ProductName, ComponentName, BuildSystemName, ComponentVersion, BuildNumber, Type, BuildResult, Artifacts:[], Boms:[], Milestones:[], ...} -> {BuildRecordId, BuildNumber, PackageNumber}  (BuildController.cs:983-1252; per radar-api.md /Create is 'everything-at-once' for external integrators). Uses ITaxonomyConfiguration.Mappers to load a per-build-system mapper class.
  3. (automatic inside /Create) Milestone history walked - actions fire as if the build progressed naturally
- _Outputs:_ Fully-formed BuildRecord with BOM + milestones + artifacts
- _Failure modes:_
  - Mapping not registered for this BuildSystemName -> 404
  - Mapper finds nothing for project -> NotFoundException 'Found taxonomy mapper but could not find product/component'  (BuildController.cs:1012-1016)
  - Build/Package conflicts (already exists)

**Rename product with full propagation (Jenkins folder + reverse-proxy cache + ECM)**
- _Trigger:_ Product needs a renamed short name
- _Steps:_
  1. GET /Product/Server?productId= -> verify Server.Status in ('none','ready')
  2. POST /Product/Update body={Id,ShortName,LongName,User_warned:true}  (ProductController.cs:136-252). Internally: Jenkins folder rename via jenkinsService.RenameFolder; reverseProxyService.EvictProductFromCache; provisioningService.LogInfo+UpdateServerStatus('renaming','Configuring'); messageQueue.ReconfigureServerAsync('RENAME') with a freshly-minted service-account token for the product; notificationService.Notify subscribers of 'Product Name Change'
  3. POLL: GET /Provisioning/Server until back to 'ready'
- _Outputs:_ Renamed product everywhere with reload semantics
- _Failure modes:_
  - User_warned!=true and name actually changed -> ConflictException 409
  - Server status not in (none,ready) -> InvalidServerStatusException
  - Notify failure does NOT roll back the rename

**Set up cascading build chain (Build -> QA -> Release)**
- _Trigger:_ Wiring up downstream automation after a job exists
- _Steps:_
  1. GET /JobTriggerConfig/JobTriggerParameterConfigs -> list of available parameter-config strategy names
  2. GET /BuildSystemJob/GetBuildSystemJobsByProductId?productId= -> resolve source + target jobs to ids
  3. GET /JobTriggerConfig/GetJobParameters?id=<targetJobId>&branch= -> learn target's parameter shape
  4. POST /JobTriggerConfig/JobTriggerConfig body={Name,SourceConfigId,TargetJobId,TargetBranch,Parameters[]} -> TriggerDto  (JobTriggerConfigController.cs:128-140). Enforces uniqueness per product (ExistsInProduct).
  5. (optional) Repeat for additional Source->Target edges
- _Outputs:_ Trigger graph saved
- _Failure modes:_
  - Target is mb-pipeline but TargetBranch omitted -> BranchMissingException 400
  - Duplicate trigger name within product -> AlreadyExistsException

### Key files in radar-backend

- `RadarBackend/Controllers/NavigationController.cs` - One-call product->component->version tree for UI sidebar (`14-22 - delegates to IComponentService.GetComponentsForNavigation()`)
- `RadarBackend/Controllers/QueryController.cs` - ID<->name lookup utilities; returns Result:-1 instead of 404 on miss (`44-46 ProductID, 56-67 ComponentID, 76-85 ComponentShortName, 161-166 ComponentVersions`)
- `RadarBackend/Controllers/ValidationController.cs` - Pre-flight existence checks before Create flows (`25-26, 36-54, 65-84`)
- `RadarBackend/Controllers/UserController.cs` - JWT whoami; reads Claims via IClaimHandler (`18-32`)
- `RadarBackend/Controllers/CostCenterController.cs` - Cost-center triple resolver - called by pypeline on every node provision (`22-25`)
- `RadarBackend/Controllers/ProxyController.cs` - Computed proxy settings + bypass list (GH instances UseProxy=false + active Artifactory domains) (`25-35`)
- `RadarBackend/Controllers/VersionController.cs` - Radar assembly version + pipeline-common version via 3-step latest-template-build chain (`22-30 Version, 36-60 PipelineCommon (the in-built composite)`)
- `RadarBackend/Controllers/BuildConfigurationController.cs` - Global key-value config CRUD; GetValuesForGroup is pypeline hot path (`44-54 GetValuesForGroup, 78-95 CreateGroup, 148-165 CreateValue, 218-241 AddValueToGroup`)
- `RadarBackend/Controllers/JobTriggerConfigController.cs` - Cascading trigger CRUD + live branch/parameter proxies to Jenkins (`38-43 Triggers (bundle), 77-94 GetJobBranches, 105-115 GetJobParameters, 128-140 Create`)
- `RadarBackend/Controllers/ServerController.cs` - Jenkins script execution including 16-way parallel BulkRunScript with per-thread DI scope (`35-36 RunScript, 60-83 BulkRunScript (note Parallel.ForEach with per-thread scope.ServiceProvider.CreateScope())`)
- `RadarBackend/Controllers/ProvisioningController.cs` - Jenkins SERVER lifecycle (not build nodes); async via RabbitMQ; receives provisioner callbacks (`39-42 Server, 53-56 Success callback, 67-78 Error callback, 97-99 Destroy, 128-131 Provision, 140-155 BulkProvision (uses IBackgroundWorker)`)
- `RadarBackend/Controllers/NotificationController.cs` - Per-product event subscription management (`28-36 Subscription, 42-45 Subscriptions`)
- `RadarBackend/Controllers/BuildSystemMappingsController.cs` - External-build-system project-name to Radar taxonomy translator (`33-49`)
- `RadarBackend/Controllers/ArtifactoryInstanceController.cs` - Artifactory host registry read API (`23-24 GetAll, 34-42 GetByName`)
- `RadarBackend/Controllers/GithubInstanceController.cs` - GHE host registry read API (single endpoint) (`20-21 GetAll`)
- `RadarBackend/Controllers/IndexController.cs` - Only unauthenticated endpoint (`16-18`)
- `RadarBackend/Controllers/BuildController.cs` - Universal BuildRecord controller - composite chains start/end here (`112-223 BuildRecord POST, 252-375 BuildMilestone POST (validators+actions+ECM+notify chain), 396-403 BuildMilestoneProgressions, 627-681 BuildSearch/BuildSearchByType, 898-930 ConsoleLog (Jenkins proxy), 951-957 GetBuildByGuid, 963-974 CleanUp, 983-1252 Create (external one-shot)`)
- `RadarBackend/Controllers/BomController.cs` - BOM aggregate - feeds dependency-graph composites and lock-before-promote (`39-50 Bom GET, 56-78 Bom POST (one-time), 133-192 CodeExport, 269-289 LockBom, 322-333 ExternalBom, 341-345 BuildDependencyGraph`)
- `RadarBackend/Controllers/BuildSystemJobController.cs` - Job CRUD; Trigger and WebhookJobTrigger; the chain anchor (`99-210 Create (also creates Jenkins folders + path via CreatePath), 213-377 Update, 427-442 Trigger, 457-475 GetBuildSystemJobIdByName, 491-520 WebhookJobTrigger (no-auth)`)
- `RadarBackend/Controllers/ProductController.cs` - Product CRUD with full propagation to Jenkins+ReverseProxy+MessageQueue+Notifications on rename (`52-95 Create ([AllowEveryone]), 136-252 Update (rename chain), 315-331 CreateJobsForProduct, 360-371 UpdateActiveFlag (destroys all servers), 377-388 Disable`)
- `RadarBackend/Controllers/ComponentController.cs` - ComponentConfig + Component CRUD; Jenkins folder rename/delete coupling (`42-90 CreateConfig, 146-257 UpdateConfig, 276-313 ManageComponentVersion`)
- `RadarBackend/Controllers/MembershipController.cs` - Auth + group/permission + per-product user mgmt with Jenkins ACL sync (`48-70 Authenticate (LDAP), 77-103 AuthenticateService (SHA1 salted), 108-126 RefreshToken, 458-481 Permissions (reflection-based universe), 540-566 AddUsersToProduct (Jenkins-synced), 694-734 LoggedInUserPermissions`)
- `RadarBackend/Services/impl/BomService.cs` - BOM service - powers dependency-graph composite + commit lookups (`31 DoesBomExist, 41 IsBomLocked, 143 LockBom, 386 GetDependencyGraph, 399 CreateSourceCode(commitSha)`)
- `RadarBackend/Services/impl/ProvisioningService.cs` - Server lifecycle + message-queue publishing + callback handling (`59-78 GetServer/GetServerStatus/UpdateServerStatus, 119 GetVmTemplates, 177 CreateServer, 288 GetActiveVMs, 454 GetServerCreationTime`)

### Open questions / things to verify

- Is /v1/api/Build/CleanUp protected by any authorization filter other than [Authorize]? It can mark large batches as cleaned up - check if it should require ROOT.
- BuildSystemJob/WebhookJobTrigger is [AllowEveryone] - confirm whether it uses RemoteAuthToken stored on git-pipeline jobs to gate, or whether anyone with the URL can trigger any job by id.
- /Provisioning/Success and /Error don't have a [ProductAction] - the provisioner's service-account JWT is enough? Or is there an IP allowlist at the reverse proxy?
- Bom/BuildDependencyGraph - what's the default depth? Controller signature shows depth=1 default (BomController.cs:342) - confirm this is what UI uses.
- Composite 'Find builds containing commit' - is there a faster path? GetBuildsForComponent date-filter + ExternalBom scan is O(N). Consider whether the DB has a direct CodeExports.ScmCommit index that could be exposed.
- Does pipeline-common emit a structured 'all stages complete' event we can subscribe to, or must MCP composites poll BuildMilestoneHistory?
- /Server/BulkRunScript parallelism is capped at 16 (ServerController.cs:65) - is this configurable? Composite would need awareness for very large fleets (>50 products).
- Are there Reports/Search/RadarLogs/Configuration/Integrations/Ldap/Roles/Masks/Retention/RadarVersion controllers mentioned in the task brief? Inventory of Controllers/ shows none of them exist - confirm they aren't elsewhere (e.g. plugged in by reflection or a separate project).
- /Build/Create signature (BuildController.cs:983-1252) returns BuildNumberDto<int> while POST /BuildRecord returns BuildNumberDto<string> - what is the int form? Need to confirm the difference matters for composite design.

---

## Dependent-chain catalogue

Multi-step flows across domains - these are the high-value composite operations a QA engineer would script. Each is sourced from a domain's ``flows`` array.

### 1. BOM lifecycle for one build (pipeline-common driven)

_Domain:_ BOM (Bill of Materials)
_Trigger:_ Jenkins pipeline reaches the BOM stage after BuildRecord create.

_Steps:_
1. POST Build/BuildRecord -> get BuildRecordId (NOT a BOM endpoint, but prerequisite)
2. POST Bom/Bom { BuildRecordId, BomType:'BuildSystem Environment', BuildSystem:'Orbit', BuildSystemVersion } -- pipeline-common/vars/bom.groovy:4-18
3. Loop per Git checkout: POST Bom/CodeExport { BuildRecordId, BomType, ScmType:'GIT', ScmCommit, ScmBranch, Credential, ScmUrl, LfsRepository? } -- bom.groovy:43-67
4. Loop per upstream Orbit build: POST Bom/OrbitDependency { BuildRecordId, BomType:'Orbit', DependencyBuildRecordId } -- bom.groovy:121-133
5. Loop per ECM dep: POST Bom/EcmDependency { ... } -- bom.groovy:89-108
6. Loop per Artifactory upload root: POST Bom/ArtifactoryDependency { BuildRecordId, ArtifactoryInstanceName, Root, Files[] }
7. Symbol push (Windows builds): POST Bom/SymbolTransaction { BuildRecordId, TransactionId }
8. Mocked ECM (if applicable): POST Bom/EcmMockMasterRecord { BuildRecordID, EcmMockMasterRecordId } -- bom.groovy:175-186
9. AV scan done: POST Build/AntivirusDatVer { BuildRecordId, Version } -- NOT a BomController route despite pipeline-common naming it 'bom/AntiVirusDatVer' (URL is dead; the actual updater is BuildController.AntivirusDatVer at BuildController.cs:815-824 calling BuildService.UpdateAvDatVersion)
10. POST Bom/LockBom { BuildRecordId } -- bom.groovy:195-203 -- BOM is now immutable

_Outputs:_ BOM, CodeExport(s), OrbitDependency(s), EcmDependency(s), ArtifactoryDependency(s) + ArtifactoryDependencyFile(s), SymbolTransaction(s), EcmMasterRecord(s) rows all written; Bom.BomLocked=1.

### 2. UI dependency view render

_Domain:_ BOM (Bill of Materials)
_Trigger:_ User opens the Dependencies tab on a build detail page in radar-client.

_Steps:_
1. fetchDependenciesEpic dispatches GET Bom/BuildDependencyTable?BuildRecordId=N (radar-client/src/redux/epics/build/fetchDependenciesEpic.ts:10)
2. BomController.BuildDependencyTable -> BomService.GetBuildDependencies -> 5 sub-queries (ArtifactoryDeps, OrbitDeps downstream, UpstreamOrbitDeps, EcmDeps, GitCheckouts)
3. Each row is decorated with Trellix-URL links via TrellixUrl.ForRadar for click-through to the dependency build

_Outputs:_ AllBuildDependenciesDto rendered as table.

### 3. UI dependency graph render

_Domain:_ BOM (Bill of Materials)
_Trigger:_ User opens the dependency-graph view.

_Steps:_
1. fetchGraphEpic dispatches GET bom/BuildDependencyGraph?buildRecordId=N&depth=D (radar-client/src/redux/epics/build/fetchGraphEpic.ts:16)
2. BomController.BuildDependencyGraph -> BomService.GetDependencyGraph -> IGraphHelper (CompleteGraphHelper = OrbitGraphHelper + EcmGraphHelper merged via GraphHelper)
3. OrbitGraphHelper recursively walks OrbitDependencies via BomRepository.GetDependencyIds up to depth (capped 10), builds edges, then BomRepository.GetBuildInfo enriches each id with product/component/config/milestone, classifies node group (THIS_BUILD / ORBIT_BUILD / ORBIT_PACKAGE / ECM_BUILD / ECM_PACKAGE) and assigns color per GraphGroup enum
4. EcmGraphHelper adds ECM nodes (negative ids = ecm master id * -1)
5. Result merged -> DependencyGraph with nodes/edges/groups/tooltips/urls/legend

_Outputs:_ DependencyGraph JSON the UI renders as a node-link diagram.

### 4. External BOM export

_Domain:_ BOM (Bill of Materials)
_Trigger:_ External/audit consumer calls GET Bom/ExternalBom.

_Steps:_
1. BomController.ExternalBom -> BomService.GetExternalBom
2. Loads BuildRecord, Bom, BuildMilestone, Product, CodeExports, EcmDeps, FlatOrbitDeps
3. Builds ExternalBomDto -- pulls BuildScriptScmSHA from CodeExport whose BomType lower-case == 'build', SourceCodeScmSHA[] from BomType == 'scm'
4. Appends all Ecm + Orbit dependencies into a single flat Dependencies list with Trellix URLs

_Outputs:_ ExternalBomDto JSON.

### 5. Jenkins build lifecycle (create -> step updates -> milestone promotions -> finalization)

_Domain:_ BuildRecord lifecycle (BuildController + BuildService + BuildRepository + entire BuildRecords/* satellite-table family)
_Trigger:_ Jenkins pipeline start (radar.groovy private call() at vars/radar.groovy:11)

_Steps:_
1. 1. POST /Build/BuildRecord with BuildMilestone='Queued', BuildSystemNumber=Jenkins BUILD_NUMBER, GUID=orbitGUID, Type from env.ORBIT_JOB_TYPE — server auto-generates BuildNumber (and PackageNumber if type allows) under syncLock; BuildResult is forced to 'IN_PROGRESS'
2. 2. Response: { BuildRecordID, BuildNumber, PackageNumber } — saved by pipeline via orbit.buildRecordId(response.BuildRecordID) at radar.groovy:57
3. 3. bom.initBOM() creates the CMDB BOM record (radar.groovy:94)
4. 4. As stages execute: repeated POST /Build/BuildStep with (StepName, StepResult) — upsert pattern
5. 5. POST /Build/ArtifactoryUrl after artifacts upload (vars/radar.groovy:171-185)
6. 6. Optional POST /Build/Node + POST /BuildSigning/Create for signed artifacts
7. 7. AvScan flow: AvScanService submits AWS Batch job -> SetAvScanJobId; on callback POST /Build/AvScanStatus + POST /Build/AntivirusDatVer
8. 8. POST /Build/BuildResult to set 'SUCCESS' or 'FAILED' (vars/radar.groovy:110-122)
9. 9. POST /Build/BuildMilestone to transition to a terminal milestone ('BUILD PASSED', 'BUILD FAILED', 'BUILD ABORTED') — this runs validators + actions and writes a BuildMilestonesRecord + N BuildMilestonesAction rows
10. 10. (Optional) Later milestone promotions: POST /Build/BuildMilestone repeatedly as the build is promoted to higher PromotionStates (e.g. RTQA, RTW). Each promotion fires its action chain (TriggerJob to launch downstream component builds, TagGithub, Notify, SetRetainPermanentlyFlag at RTW, TriggerAvScan)

_Outputs:_ BuildRecord row + Boms + BuildMilestonesRecord chain + BuildMilestonesAction logs + BuildSteps + BuildLogs + BuildArtifactArtifactory + BuildNode(s) + BuildSigning(s) + BuildParameter rows. Downstream: child JobTriggerConfig jobs kicked off on milestone transitions create their own BuildRecord rows.

### 6. Build number generation (race-safe)

_Domain:_ BuildRecord lifecycle (BuildController + BuildService + BuildRepository + entire BuildRecords/* satellite-table family)
_Trigger:_ POST /Build/BuildRecord with Type in (Default/Build/BuildAndPackage)

_Steps:_
1. 1. Controller enters `lock (syncLock)` block (BuildController.cs:204)
2. 2. BuildService.AddNewBuildRecord called
3. 3. If component.NextBuildNumber is set (caller-pinned): use it once, clear it (BuildService.cs:116-125)
4. 4. Else BuildRepository.GetNextBuildNumber: MAX(BuildNumber) WHERE ComponentId=X + 1 (BuildRepository.cs:307-312)
5. 5. SaveBuildRecord -> INSERT
6. 6. Controller exits lock

_Outputs:_ Unique BuildNumber per Component (enforced both by the lock AND by IX_BuildRecords_BuildNumber_ComponentId index)

### 7. Package-number generation

_Domain:_ BuildRecord lifecycle (BuildController + BuildService + BuildRepository + entire BuildRecords/* satellite-table family)
_Trigger:_ Type=Package or BuildAndPackage

_Steps:_
1. 1. GetLatestPackageByComponentAndBuildNumber to find max PackageNumber for that (componentId, buildNumber)
2. 2. Return latestPackage.PackageNumber + 1, or 1 if none (BuildService.GeneratePackageNumber:826-845)

_Outputs:_ PackageNumber unique within (component, buildNumber)

### 8. Milestone promotion (full action+validator chain)

_Domain:_ BuildRecord lifecycle (BuildController + BuildService + BuildRepository + entire BuildRecords/* satellite-table family)
_Trigger:_ POST /Build/BuildMilestone

_Steps:_
1. 1. Lookup BuildRecord (BuildController.BuildMilestone:260)
2. 2. Lookup new milestone by name -> get NewBuildMilestoneId
3. 3. Get nextPromotionState = promotion state of new milestone
4. 4. Parse RadarConfiguration.MileStoneChangeValidation (format `promotionState,validatorClass,buildSystems~separated`)
5. 5. For each validation config where nextPromotionState >= validationMilestone AND build's BOM.BuildSystem matches: instantiate validator via ValidatorFactory.CreateValidator (reflection over RadarBackend.Validators.impl.*), call Validate(model) — non-empty response -> 400 (BuildController.BuildMilestone:281-302)
6. 6. INSERT BuildMilestonesRecord (history) and UPDATE BuildRecord.BuildMilestone, UpdatedBy/UpdatedOn — atomic SaveChanges (BuildRepository.CreateBuildMilestone:132-142)
7. 7. Lookup any ECM mocked master record IDs (bomRepository.GetEcmMockMasterRecordIds) and call IEcmApiHelper.UpdateEcmBuildMilestone for each
8. 8. Build ActionModel (BuildController.BuildMilestone:343-361) populated with current Component/Product/Config/Build values
9. 9. GetMilestoneActionConfigs(promotionState) — all rows where MinPromotionState <= new promotion state (BuildRepository.GetMilestoneActionConfigs:1152-1155)
10. 10. For each action config: ActionFactory.CreateAction(ClassInfo) -> action.Execute(actionModel) -> AddActionsToBuildMilestone with the returned BuildMilestonesAction rows (BuildController.BuildMilestone:365-373)
11. 11. Return full BuildMilestoneHistory

_Outputs:_ 1 new BuildMilestonesRecord + N BuildMilestonesAction rows + side effects (Jenkins job triggered, GitHub tag created, email sent, RetainPermanently flagged, AV scan re-queued, ECM mock updated)

### 9. Downstream job trigger via JobTriggerConfig

_Domain:_ BuildRecord lifecycle (BuildController + BuildService + BuildRepository + entire BuildRecords/* satellite-table family)
_Trigger:_ Milestone promotion fires TriggerJob action (configured in MilestoneActionConfig with ClassInfo='TriggerJob')

_Steps:_
1. 1. TriggerJob.Execute pulls all JobTriggerConfig rows for the component (TriggerJob.cs:29)
2. 2. Filter to configs where BuildMilestoneId equals just-reached milestone (TriggerJob.cs:48)
3. 3. Check product server status == 'ready' (TriggerJob.cs:54-66)
4. 4. Build parameters dict by iterating JobTriggerParameter rows; resolve values per Type (Literal / BuildReflection / ComponentReflection / ComponentConfigReflection / ProductReflection) — reflection over the relevant entity's column (TriggerJob.cs:77-134)
5. 5. jenkinsService.TriggerBuild with (productShortName, OrbitServiceAccountName, jobDetails, parameters) (TriggerJob.cs:138-144)
6. 6. Return Info/Error BuildMilestonesAction row

_Outputs:_ Downstream Jenkins job started (which will itself POST /Build/BuildRecord, creating a new chained BuildRecord). Use orbitGUID for trace correlation.

### 10. Cleanup

_Domain:_ BuildRecord lifecycle (BuildController + BuildService + BuildRepository + entire BuildRecords/* satellite-table family)
_Trigger:_ POST /Build/CleanUp with list of buildRecordIds (called by external scheduled job)

_Steps:_
1. Bulk update: set CleanUpComplete=1, UpdatedOn=now, UpdatedBy=caller for each build (BuildRepository.CleanUp around line 1017-1030)
2. Does NOT delete rows
3. Once flagged, CleanedUpRecordValidator will block further milestone promotions on these records

_Outputs:_ BuildRecord.CleanUpComplete = 1; build effectively frozen

### 11. Full Jenkins build lifecycle (Radar's view)

_Domain:_ Jenkins -> Radar callbacks (how Jenkins / pipeline-common talks to Radar)
_Trigger:_ Jenkins job starts; orbitbuild.groovy enters initialization stage

_Steps:_
1. 0. (one-time at server boot) GET /BuildConfiguration/GetValues + GET /GithubInstance/getAll -- bootstrap pipeline config
2. 1. radar.groovy::call() POST /Build/BuildRecord with {Product, Component, ComponentVersion, BuildMilestone='Queued', BuildSystemJobName, BuildSystemNumber=env.BUILD_NUMBER, Url=env.BUILD_URL, Guid=env.orbitGUID, Type, Parameters} -> returns BuildRecordID + BuildNumber
3. 2. bom.groovy::initBOM() POST /Bom/Bom {BuildRecordId, BomType='BuildSystem Environment', BuildSystem='Orbit', BuildSystemVersion='2.11.0'}
4. 3. node.groovy acquires Jenkins agent -> radar.createNodeRecord POST /Build/Node -> returns NodeId stored in orbit.Store.buildNodes
5. 4. (per git checkout) bom.scmBOM POST /Bom/CodeExport (creates SourceCode + CodeExport row)
6. 5. (per stage) radar.markBuildStep POST /Build/BuildStep {StepName=Compile, StepResult=Pass}
7. 6. (build success) artifacts.upload -> artifacts.setArtifactoryUrlInRadar POST /Build/ArtifactoryUrl, then radar.postArtifacts POST /Artifacts/Artifacts with [{Path, CheckSum}]
8. 7. (AV scan) antivirus.scanWorkspace -> on detection radar.updateAvScanFlag POST /Build/AVScanStatus + radar.updateBuildMileStoneInRadar 'BUILD IS A THROW-AWAY'
9. 8. (coverage) bullseye.* -> radar.setBullseyeResults POST /CodeCoverage/CodeCoverageResults
10. 9. (signing) radar.addBuildSigningInRadar POST /BuildSigning/Create (per file)
11. 10. (symbols) radar.sendSymbolsTransactionID POST /Bom/SymbolTransaction
12. 11. (eCM dependency, if applicable) bom.eCMBOM POST /Bom/EcmDependency + bom.ecmMockedRecordID POST /Bom/EcmMockMasterRecord
13. 12. (downstream dep, if applicable) bom.orbitBOM POST /Bom/OrbitDependency
14. 13. bom.lockBOM POST /Bom/LockBom -- BOM frozen from here on
15. 14. radar.updateBuildMileStoneInRadar POST /Build/BuildMilestone 'BUILD PASSED' -- this fires the milestone action chain (TriggerJob etc.) and may notify eCM
16. 15. radar.updateBuildResultInRadar POST /Build/BuildResult {BuildResult='SUCCESS'}
17. 16. radar.markBuildComplete -- triggers ADMIN/uploadConsoleTextToArtifactory job
18. 17. (later, by a cleanup job) POST /Build/CleanUp / POST /Build/SetS3Copied

_Outputs:_ One BuildRecord with full BOM, milestone history, test results, coverage, signing rows, artifact pointers, log lines.

### 12. Cross-build trigger (one Orbit build triggers another)

_Domain:_ Jenkins -> Radar callbacks (how Jenkins / pipeline-common talks to Radar)
_Trigger:_ Either (a) explicit orbit.triggerBuild() call from a pipeline, or (b) milestone advance fires the TriggerJob action via JobTriggerConfig

_Steps:_
1. 1. GET /BuildSystemJob/getBuildSystemJobIdByName?productName=&componentName=&jobName= -> {BuildSystemJobId}
2. 2. POST /BuildSystemJob/Trigger {Id=jobId, Branch, Parameters} -> {JobUrl, orbitGUID}
3. 3. (radar internally) jenkinsService.TriggerBuild forwards to Jenkins reverse-proxy with orbitGUID injected as a build parameter
4. 4. The new build starts, its pipeline-common executes radar.groovy with env.orbitGUID set, POSTs /Build/BuildRecord with Guid=that orbitGUID
5. 5. (if waitFor) caller polls GET /Build/GetBuildByGuid?guid= until BuildResult is SUCCESS/non-IN_PROGRESS

_Outputs:_ Two linked BuildRecords sharing an orbitGUID -- queryable from either end.

### 13. Webhook-driven build trigger

_Domain:_ Jenkins -> Radar callbacks (how Jenkins / pipeline-common talks to Radar)
_Trigger:_ GitHub push / Artifactory event hits webhook URL

_Steps:_
1. 1. External system POSTs raw JSON to /api/BuildSystemJob/WebhookJobTrigger -- NO Authorization header
2. 2. BackendHelper.GetParameters() reads body+query into a parameters dict, body becomes parameters['payload']
3. 3. Extracts jobId + branch from parameters; throws 400 if jobId missing
4. 4. Generates orbitGUID, calls TriggerBuild (same path as authenticated /Trigger)
5. 5. Returns {JobUrl, orbitGUID}

_Outputs:_ Same as cross-build trigger.

### 14. Build Promotion (the milestone-advance flow)

_Domain:_ Promotion / Milestones / Build Lifecycle Stages
_Trigger:_ POST /api/Build/BuildMilestone (called by orbit-pypeline at the end of a successful build stage, or manually by an operator)

_Steps:_
1. BuildController.BuildMilestone(BuildMilestoneData) — RadarBackend/Controllers/BuildController.cs:258-375
2. Resolve current BuildRecord; resolve new BuildMilestone by name -> id (throws NotFound if name unknown) — line 260-267
3. Compute nextPromotionState = buildService.GetBuildMilestonePromotionState(newBuildMileStoneId) — line 270
4. **Run validator chain** — parse Radar.MileStoneChangeValidation config 'priority,className,buildSystemTag~tag2:priority,...' (default in appsettings.json:58: '0,CleanedUpRecordValidator,orbit:0,MilestoneProgressionValidator,orbit:100,AvScanStatusMilestoneValidator,orbit'). For each entry: if BoM.BuildSystem matches the tag list AND nextPromotionState >= validation's priority, instantiate via ValidatorFactory.CreateValidator(className) which resolves DI via 'RadarBackend.Validators.impl.<className>' (RadarBackend/Validators/impl/ValidatorFactory.cs:9-22). Run Validate(ValidatorModel) — if it returns non-empty string, throw BadRequestException — promotion aborts BEFORE any state change. — lines 279-302
5. Built-in validators wired up (in DI Dependencies.cs:163-165): CleanedUpRecordValidator (blocks if CleanUpComplete=1, RadarBackend/Validators/impl/CleanedUpRecordValidator.cs:7-13), MilestoneProgressionValidator (blocks unless newLevel >= currentLevel OR currentMilestone.CanRepeatMilestoneLevel == newLevel — RadarBackend/Services/impl/BuildService.cs:224-236 + RadarBackend/Validators/impl/MilestoneProgressionValidator.cs:6-18), AvScanStatusMilestoneValidator (blocks if BuildArtifactArtifactory != null AND AV scan not successful, RadarBackend/Validators/impl/AVScanStatusMilestoneValidator.cs:13-21), ValidateUserGroup (NOT in default chain — only registered; blocks if BuildRecord.CreatedBy is not in a Radar.UserPermissionGroups group, RadarBackend/Validators/impl/ValidateUserGroup.cs:14-32)
6. **Persist transition** — new BuildMilestonesRecord {BuildRecordId, PreviousBuildMilestoneId, NewBuildMilestoneId, Username, Comment, Timestamp, CreatedOn}; CALL buildService.CreateBuildMilestone -> buildRepository.CreateBuildMilestone (RadarBackend/Repositories/impl/BuildRepository.cs:132-142): INSERT BuildMilestonesRecord + UPDATE BuildRecord.BuildMilestone = newId in same SaveChanges. — lines 305-316
7. **ECM mirror** — Look up Ecm 'master record IDs' for the build (CMDB-mocked records). For each, call buildService.UpdateEcmBuildMilestone -> ecmApiHelper.UpdateEcmBuildMilestone(ecmId, newMilestoneName, comment) — POST to Ecm.ApiUrl. Best-effort. — lines 318-335
8. **Build ActionModel** — fetches BuildRecord/Product/Component/Config; populates {ArtifactoryURL, AvScanStatus, BuildMilestoneId/Name, BuildNumber (with package suffix), ComponentId/Name/Version, CustomTag, ProductId/Name, TagGithub, Username, WhitelistingStatus} — lines 343-361
9. **Run action chain** — actionConfigs = buildService.GetMilestoneActionConfigs(promotionState) — loads MilestoneActionConfig rows where MinPromotionState <= target's PromotionState. For each: actionFactory.CreateAction(actionConfig.ClassInfo) resolves DI via 'RadarBackend.Actions.impl.<ClassInfo>' (RadarBackend/Actions/impl/ActionFactory.cs:9-22). action.Execute(actionModel) returns IEnumerable<BuildMilestonesAction>. buildService.AddActionsToBuildMilestone(recordId, responses) persists them. — lines 362-373. Note: action errors do NOT roll back the milestone — they are recorded as Type='Error' rows and surfaced in the response.
10. **Built-in actions (DI Dependencies.cs:152-156, appsettings Radar.MileStoneChangeAction='420,SetRetainPermanentlyFlag,orbit:20,TriggerJob,orbit:90,TagGithub,orbit:21,Notify,orbit:20,TriggerAvScan,orbit')**: SetRetainPermanentlyFlag (cascades to orbit-dependencies, RadarBackend/Actions/impl/SetRetainPermanentlyFlag.cs:7-26 + BuildService.cs:1002-1022), TriggerJob (looks up JobTriggerConfigs for this component, filters where BuildMilestoneId==current target, builds parameters via reflection on BuildRecord/Component/ComponentConfig/Product, calls jenkinsService.TriggerBuild via reverse proxy — guarded by server status=='ready', RadarBackend/Actions/impl/TriggerJob.cs:23-167), TagGithub (gated by Integrations.TagGithubStatus=='on' AND model.TagGithub==true; auto-names tag '{Product}_{Component}_v{Version}_b{BuildNumber}' if no CustomTag; tags every CodeExport git ref, RadarBackend/Actions/impl/TagGithub.cs:17-65), Notify (sends Liquid-templated email 'Milestone Change' (EmailTemplates/MilestoneChange.liquid) to product subscribers, RadarBackend/Actions/impl/Notify.cs:11-15 + NotificationService.cs:22-51), TriggerAvScan (skips if AvScanStatus in {Successful,Submitted,In Progress} or ArtifactoryURL is empty; calls avScanService.TriggerScan which submits to AWS Batch, RadarBackend/Actions/impl/TriggerAvScan.cs:12-36)
11. Return buildService.GetBuildMilestoneHistory(buildRecordId) — full timeline including this new record + all action responses

_Outputs:_ (1) New BuildMilestonesRecord row, (2) BuildRecord.BuildMilestone updated, (3) BuildMilestonesAction rows for each action's responses, (4) ECM mock record updated, (5) Side-effects: Jenkins downstream job triggered, GitHub tag created, AWS Batch AV scan submitted, SMTP email sent, RetainPermanently flag cascaded to dependencies

### 15. Build Promotion attempted on a previous level (re-promotion check)

_Domain:_ Promotion / Milestones / Build Lifecycle Stages
_Trigger:_ POST /api/Build/BuildMilestone with a newMilestone whose Level is LOWER than current

_Steps:_
1. MilestoneProgressionValidator runs (default chain, priority 0 — always fires)
2. Checks: newLevel >= currentLevel || currentMilestone.CanRepeatMilestoneLevel == newLevel
3. If neither -> returns 'You cannot progress from milestone X to milestone Y.' -> BadRequestException

_Outputs:_ Blocked. No state change.

### 16. Permanent Retention (manual entry point + automatic action)

_Domain:_ Promotion / Milestones / Build Lifecycle Stages
_Trigger:_ POST /api/Build/RetainBuildPermanently (manual) OR SetRetainPermanentlyFlag action fired during promotion to a milestone whose PromotionState >= 420

_Steps:_
1. Manual entry: BuildController.RetainBuildPermanently(ActionByBuildRecordId) — RadarBackend/Controllers/BuildController.cs:455-475
2. Calls buildService.SetRetainPermanentlyFlag(buildRecordId, isDependency=false) — BuildService.cs:1002-1022
3. Recurses into orbit dependencies (bomRepository.GetOrbitDependenciesByBuildId): for each dependency with RetainPermanently != 1, recursively call SetRetainPermanentlyFlag(dependency.BuildRecordId, true)
4. If any recursive call returns Type='Error', short-circuits with errors
5. Finally sets RetainPermanently=1 on the main BuildRecord
6. Returns list of FlatBuildMilestoneAction — surfaced as BuildMilestoneActionDto[]. If Type='Error' anywhere -> RetainedWithErrorsException.

_Outputs:_ RetainPermanently=1 on the build and all its (recursive) orbit dependencies. BuildMilestonesAction rows recording the operation.

### 17. Downstream Jenkins job trigger via JobTriggerConfig

_Domain:_ Promotion / Milestones / Build Lifecycle Stages
_Trigger:_ TriggerJob action executes during a promotion (when a JobTriggerConfig row exists with matching ComponentId AND BuildMilestoneId==target)

_Steps:_
1. TriggerJob.Execute(ActionModel) — RadarBackend/Actions/impl/TriggerJob.cs:23-44
2. jobTriggerConfigService.getJobTriggerConfigsByComponentId(componentId) — fetch all configs for this component
3. For each config: if config.BuildMilestoneId == model.BuildMilestoneId, proceed (otherwise skip silently — line 48)
4. Look up BuildSystemJob via buildSystemJobService.GetFlatJob(config.BuildSystemJobId)
5. Check productService.GetServerStatus(productId) — must be 'ready' (otherwise return Error)
6. Build Jenkins job path: {Product.ProductShortName_with_underscores}/{Config.ShortName}/{Job.Name}/{Branch?}
7. For each JobTriggerParameter, resolve value: Literal (use directly), BuildReflection (GetValueFromObject(BuildRecord, columnName)), ComponentReflection, ComponentConfigReflection, ProductReflection. Unknown type or empty resolved value -> SendFailureEmail + Error response.
8. Call jenkinsService.TriggerBuild(productShortName, OrbitServiceAccountName, jobPath, parameters) — uses Integrations.JenkinsReverseProxy raw HTTP
9. On exception: SendFailureEmail (Notify with 'Trigger Job Failure' template) + Error response

_Outputs:_ Downstream Jenkins job queued. BuildMilestonesAction row with status. On failure, additional email sent.

### 18. Functional test reporting (multi-call streaming)

_Domain:_ Test / Quality / Security results (Radar Backend)
_Trigger:_ Jenkins test stage in orbit-pypeline calls radar.test_record_*

_Steps:_
1. 1. POST /api/Test/TestRecord with Suites[] and (optionally) inline TestCases — get back TestRecordId
2. 2. Optionally: per-case POST /api/Test/TestCaseResult { TestRecordId, TestSuiteName, TestCaseName, TestCaseResult } (streaming as tests finish)
3. 3. Final POST /api/Test/TestRecordResult { TestRecordID, TestResult: 'Passed'|'Failed'|'Pending' }

_Outputs:_ TestRecord row + TestSuite rows + TestCaseResult rows; surfaced via GET /api/Test/TestResults and aggregated into V_HighLevelBuildReportsForComponent.TestResult

### 19. InterOp test reporting (parallel surface to functional)

_Domain:_ Test / Quality / Security results (Radar Backend)
_Trigger:_ Jenkins cross-product test stage

_Steps:_
1. 1. POST /api/InterOp/InterOpTestRecord (URL is REQUIRED here, optional on Test)
2. 2. Per-suite POST /api/InterOp/InterOpTestSuiteResult with Passed/Failed counts
3. 3. POST /api/InterOp/InterOpTestRecordResult with final result

_Outputs:_ InterOpTestRecord + InterOpTestSuite rows; rolled into V_HighLevelBuildReportsForComponent.InteropResult

### 20. AV scan lifecycle (the only outbound scan)

_Domain:_ Test / Quality / Security results (Radar Backend)
_Trigger:_ Build reaches promotion state 20 (typically RTW/Released). Configured in appsettings.json: MileStoneChangeAction = '...20,TriggerAvScan,orbit'. Each milestone action runs in priority order; AvScan kicks in at state 20.

_Steps:_
1. 1. Build POSTs /api/Build/ArtifactoryUrl (sets BuildArtifactArtifactory)
2. 2. Build POSTs /api/Artifacts/Artifacts with paths + checksums (must happen while AvScanStatus is null)
3. 3. Build hits promotion state 20 -> BuildController.BuildMilestone iterates MilestoneActionConfigs, invokes TriggerAvScan.Execute(actionModel)
4. 4. TriggerAvScan checks ArtifactoryURL not empty + AvScanStatus not Successful/Submitted/In Progress, then calls AvScanService.TriggerScan(buildRecordId)
5. 5. AvScanService.TriggerScan asserts: build exists, has ArtifactoryUrl, AvScanStatus null or 'Failed', PromotionState >= 20
6. 6. AvScanService.TriggerScan -> AwsBatchJob.AvScan(...) -> AWS Batch SubmitJobRequest { JobDefinition=cfg.AvScanJobDefinition, JobQueue=cfg.AvScanJobQueue, JobName='orbit-avscan-{env}-{product}-{component}-{buildRecordId}', Parameters={Env, buildRecordId, productId}, ContainerOverrides.Env[ORBIT_PYPELINE_VERSION] }
7. 7. AvScanService persists JobId via BuildRepository.SetAvScanJobId + sets status='Submitted', promotionState=1
8. 8. External AV scanner posts back via /api/Build/AvScanStatus as it progresses. Statuses validated against Enumerates table domain 14 and enforced strictly monotonic by PromotionState.
9. 9. Optionally /api/Build/AntivirusDatVer to log DAT version used
10. 10. AvScanStatusMilestoneValidator gates further milestone promotion: if BuildArtifactArtifactory exists and AvScanStatus != 'successful', further milestone POSTs are rejected with 'The AV scan must complete successfully to proceed.'

_Outputs:_ BuildRecord.AvScanStatus/AvScanError/AvScanJobId/AvScanDatVersion columns updated; surfaced in BuildRecordDto.AVScanStatus/AvScanError/AvScanDatVersion

### 21. Coverity result submission

_Domain:_ Test / Quality / Security results (Radar Backend)
_Trigger:_ Jenkins post-Coverity-analysis step

_Steps:_
1. 1. POST /api/Coverity/CoverityResults with summary + DefectsList[]
2. 2. Service checks CoverityResultsExist(BuildRecordId, BuildTarget) — 400 if duplicate
3. 3. Insert CoverityResult + all CoverityFailure rows in one SaveChanges

_Outputs:_ CoverityResult + CoverityFailure rows; rolled up as CoverityDefects count in V_HighLevelBuildReportsForComponent

### 22. Per-build aggregation (UI dashboard)

_Domain:_ Test / Quality / Security results (Radar Backend)
_Trigger:_ User navigates to component/build view in radar-client

_Steps:_
1. Option A — single build: GET /api/Build/HighLevelBuildReport?productName=&componentName=&componentVersion=&buildNumber=&branch= -> service queries all of CoverityResult, VerDirResult, QwietAiScan count, TestRepository.GetOverallTestResult, CodeCoverageResult count, InterOp result, ProtexResult count, plus prev/next build links
2. Option B — component-wide grid: POST /api/Build/GetBuildsForComponent — single SELECT against the V_HighLevelBuildReportsForComponent SQL view (already denormalized)

_Outputs:_ Either HighLevelBuildReportDto or BuildsForComponentDto

### 23. Per-request authorization for a global (non-product) POST endpoint

_Domain:_ Permissions & Authorization Resolution
_Trigger:_ Any HTTP POST to a controller inheriting BaseController, except where action has [AllowEveryone].

_Steps:_
1. ASP.NET pipeline: UseAuthentication (Program.cs:175) validates JWT and populates HttpContext.User claims.
2. AuthorizationFilter.OnActionExecuting fires (AuthorizationFilter.cs:14, class-level via [AuthorizationFilter] on BaseController:7).
3. Guard check (line 20): only POSTs are gated AND only when IsAllowEveryoneAttributeApplied is false. [AllowEveryone] methods (e.g. Authenticate, AuthenticateService, RefreshToken, LogOut, SSOLogin, SSOCallback) skip permission resolution entirely.
4. permission = controller + 'controller/' + action, ALL lower-case implicit via route values (AuthorizationHelper.cs:30). E.g. POST /api/Build/BuildRecord -> 'buildcontroller/buildrecord'.
5. currentUserId = ClaimHandler.GetLoggedInUserId() — parses ClaimTypes.NameIdentifier from JWT claims (ClaimHandler.cs:23-26).
6. DB hit #1: membershipService.GetGroupsByUser(currentUserId) -> EF query: GroupUsers WHERE UserId=N INCLUDE Group INCLUDE GroupPermissions INCLUDE User (MembershipRepository.cs:632-641). Materializes user's global group memberships.
7. ROOT bypass: if any of those groups has Name == 'ROOT' (case-sensitive string compare, AuthorizationFilter.cs:28), set HttpContext.Items['Authorized']=true and RETURN. No further checks.
8. DB hit #2: membershipService.GetGroupsByPermission(permission) -> SELECT * FROM GroupPermissions WHERE Permission = @perm (MembershipRepository.cs:648-651). Note: case-sensitive equality — relies on DB collation default (Radar default = SQL_Latin1_General_CP1_CI_AS, i.e. case-INSENSITIVE).
9. Loop: if any returned GroupPermission row has a GroupId matching any of the user's groups -> Authorized=true, return.
10. If no global match AND action has [ProductAction] attribute -> just return (no ForbidResult), letting the ProductAction filter take over.
11. If no global match AND no [ProductAction] -> context.Result = new ForbidResult() => HTTP 403.

_Outputs:_ HttpContext.Items['Authorized']=true OR HTTP 403 ForbidResult. (Note: the 'allow access' return at the end (line 60-61) is reached only for non-POST methods OR [AllowEveryone] POSTs — it sets Authorized=true for those.)

### 24. Per-request authorization for a per-product POST endpoint ([ProductAction])

_Domain:_ Permissions & Authorization Resolution
_Trigger:_ Any POST whose action method has [ProductAction(AuthorizationArgumentsType, propertyName)] attribute. Examples: BomController.Bom, MembershipController.AddUsersToProduct, MembershipController.UpdateProductGroupUser.

_Steps:_
1. First: AuthorizationFilter runs as in the previous flow. If the user is in ROOT or a global Group has the permission, Items['Authorized']=true is set.
2. Then: ProductAction.OnActionExecuting fires (ProductAction.cs:16, method-level filter).
3. IsAlreadyAuthorized check (line 22): reads HttpContext.Items['Authorized']. If true, the per-product check is SKIPPED — global permission wins.
4. Else: GetProductIdByProductActionType(type, propertyName, context). This is a switch over AuthorizationArgumentsType enum (12 variants — see AuthorizationArgumentsType.cs:3-17 and AuthorizationHelper.cs:96-151).
5. Argument extraction: reads the named property out of the action's bound model arguments via reflection (GetValueFromModelByPropertyName, AuthorizationHelper.cs:74-94). Walks context.ActionArguments.Values (the deserialized body / query / route models), finds the first one with a matching property (case-insensitive), returns its value. Throws PropertyInModelException if none found.
6. If type != ProductIdInModel/ProductNameInModel, do a repository lookup to map the supplied id to a ProductId. E.g. BuildRecordIdInModel -> IBuildRepository.GetBuildRecordByBuildRecordId(id).ProductId; ComponentIdInModel -> componentRepository.getComponentById(id).ProductId; DockerImageIdInModel -> dockerImageRepository.GetProductIdForImage(id); ServerIdInModel -> productRepository.GetProductIdByServerId(id). Each lookup returns -1 on not-found.
7. If productId == -1: respond 400 BadRequest with ErrorResponse 'Could not find the related product to check the permissions...'. Note: NOT a 403 or 404 — it's deliberately 400 so callers know the entity reference is invalid.
8. permission = controller+action (same formula).
9. DB hit: membershipService.GetProductGroupsByPermission(permission) -> SELECT ProductGroupPermissions WHERE Permission=@perm (MembershipRepository.cs:658-661).
10. Loop: for each matching ProductGroupPermission, query ProductGroupUser WHERE ProductId=@pid AND ProductGroupId=@pgid AND UserId=@uid (MembershipRepository.cs:670-675). One DB hit per candidate ProductGroup.
11. If any match found: return (no ForbidResult — implicitly authorized).
12. Else: context.Result = new ForbidResult() => HTTP 403.

_Outputs:_ Implicit allow OR HTTP 403 OR HTTP 400 (bad reference).

### 25. Login -> permission cache warm-up (UI client flow)

_Domain:_ Permissions & Authorization Resolution
_Trigger:_ Radar UI on app load.

_Steps:_
1. POST /api/Membership/Authenticate (LDAP) OR AuthenticateService (service-account password) OR SAML SSO callback -> issues JWT.
2. UI: GET /api/Membership/LoggedInUserPermissions -> returns UserPermissionsDto { isRoot, global, productGroups[{name, permissions, productIds}] }.
3. Implementation (MembershipController.cs:696-733): claimHandler.GetLoggedInUserId(); membershipService.GetGroupsByUser(currentUserId) -> isRoot check; if not root: dedupe all GroupPermissions strings into 'global'; membershipService.GetProductGroupsByUserId(currentUserId) (MembershipRepository.cs:750-762, includes ProductGroupPermissions + ProductGroupUsers); for each product group, list its permissions and the productIds the user is bound to within it.
4. UI uses this to enable/disable buttons; backend ALSO enforces per request (defense in depth).

_Outputs:_ Client-side permission map. NOT cached server-side — each call hits the DB fresh.

### 26. Defaults reset / permission catalog sync

_Domain:_ Permissions & Authorization Resolution
_Trigger:_ Manual DBA operation. Run after adding new endpoints OR when re-seeding a fresh Radar DB.

_Steps:_
1. Add new controller method with [HttpPost]. No code changes needed for it to BE a permission — GET /api/Membership/Permissions will pick it up via reflection on next call.
2. BUT no Group has it yet, so only ROOT can call it.
3. DBA opens Sql/PermissionsReset/Root.sql, adds the new '<controller>controller/<action>' line in alphabetical position, runs the script (DELETE FROM GroupPermissions WHERE GroupId=ROOT; INSERT all). Same for ProductAdmin.sql / ProductWrite.sql / GlobalProductWrite.sql / OrbitServiceAccounts.sql as appropriate.
4. Alternative: call POST /api/Membership/AddPermissionsToGroup (or AddPermissionsToProductGroup) for each group needing the new perm — preserves existing rows (uses INSERT, throws on dup due to unique index).

_Outputs:_ Updated [GroupPermissions] / [ProductGroupPermissions] rows.

### 27. Provision new active server (greenfield)

_Domain:_ Server lifecycle (provisioning, configure, reboot, destroy, blue/green standby, script execution)
_Trigger:_ POST /api/Provisioning/Provision with Active=true (UI button)

_Steps:_
1. ProvisioningService.ProvisionServer (RadarBackend/Services/impl/ProvisioningService.cs:187)
2. Validate template via ApiUtils.GetVmTemplates (GET {ProvisionerApiUrl}/image/all)
3. Validate VMSize <= product.MaxVmsize via SystemService.GetEnumeratesByDomain
4. If existing Active server exists and its status in {ready, error}: ReverseProxyService.EvictProductFromCache, then await DestroyServer(existingServerId, username) — see Destroy flow
5. Construct vmName = 'orbit-jenkins-' + sanitized(productShortName) + '-' + UTC timestamp
6. ProvisioningRepository.CreateServer -> INSERT Servers (Status=None, Active=model.Active) + INSERT ServerLogging('Initialized server.')
7. MembershipService.GetServiceAccountForProduct -> TokenService.GetToken (non-expiring service-account JWT)
8. MessageQueue.ProvisionServerAsync -> RabbitMQ queue 'provision' with ProvisionMessage{RequestId,Id,VMName,ProductName,ProductId,VMSize,Token,Action='PROVISION',Name=TemplateName,Version=TemplateVersion,Active}
9. Return GetServerByProduct(productId) DTO (status will still be 'None' immediately after call)

_Outputs:_ Server row exists with Status=None and Active=true; RabbitMQ provision message queued; orbit-provisioner is expected to call /Provisioning/Success with progressive status updates (Configuring -> Ready) and finally invoke /Product/CreateJobsForProduct + /Provisioning/Success(Ready).

### 28. Provision standby (blue/green warm spare)

_Domain:_ Server lifecycle (provisioning, configure, reboot, destroy, blue/green standby, script execution)
_Trigger:_ POST /api/Provisioning/Provision with Active=false

_Steps:_
1. Same validations as above
2. Branch `if (server != null && model.Active)` evaluates FALSE — existing active server is NOT destroyed
3. INSERT new Server row with Active=false
4. Publish to RabbitMQ 'provision' with Active=false

_Outputs:_ Two Server rows exist for the same ProductId — one Active=true, one Active=false (unique index allows this because the index is on (ProductId, Active) as a composite — only ONE Active=true is allowed). Standby's final reported status from orbit-provisioner is conventionally 'Standby'.

### 29. Promote standby to active (the blue/green 'Promote')

_Domain:_ Server lifecycle (provisioning, configure, reboot, destroy, blue/green standby, script execution)
_Trigger:_ POST /api/Provisioning/Reconfigure with a serverId whose Server.Active=false (status=Standby)

_Steps:_
1. ProvisioningService.ReconfigureServer (RadarBackend/Services/impl/ProvisioningService.cs:298)
2. Detect !server.Active -> call ProvisioningService.Activate(serverId, productId, username) (line 311)
3. Activate: iterate ALL other Server rows for the product (productService.GetServers) and DestroyServer each one — synchronously, one at a time (RadarBackend/Services/impl/ProvisioningService.cs:39-52)
4. After siblings destroyed, ProvisioningRepository.Activate flips this row's Active=true
5. Status precondition revalidated (must be ready or standby — now 'standby')
6. MessageQueue.ReconfigureServerAsync to 'configure' queue with Action='CONFIGURE' (because was standby)
7. UpdateServerStatus(Configuring)

_Outputs:_ One Server row for product; was Active=false now Active=true; status transitions Standby -> Configuring -> Ready (last step by provisioner callback).

### 30. Destroy server

_Domain:_ Server lifecycle (provisioning, configure, reboot, destroy, blue/green standby, script execution)
_Trigger:_ POST /api/Provisioning/Destroy

_Steps:_
1. ProvisioningService.DestroyServer (RadarBackend/Services/impl/ProvisioningService.cs:129)
2. Set status='Terminating' (via UpdateServerStatus)
3. Read Scripts/TerminateInstance.groovy from disk -> JenkinsService.Execute on the product (puts Jenkins into quiet mode, cancels build queue, force-interrupts executors, terminates k8s pods, removes build nodes)
4. BuildService.CancelAllBuildsForProduct -> mark in-flight BuildRecords as Cancelled
5. For each cancelled build: ApiUtils.NpsFreeLease -> GET {CDA_URL}/Services/Provisioning/CDAAPI/freeLease?jobGuid=... (basic auth: integrationConfiguration.CdaUsername/Password)
6. ReverseProxyService.EvictProductFromCache -> {JenkinsReverseProxy}:9999/product/{shortName}/
7. ProvisioningRepository.DeleteServer -> DELETE FROM Servers (Token + ServerLogging FK references go with it depending on cascade — see open_questions)
8. MessageQueue.DestroyServerAsync -> RabbitMQ queue 'destroy' with OperationMessage{RequestId,Id,VMName}

_Outputs:_ Server row gone, Jenkins is quiesced/torn-down, builds cancelled, NPS leases freed, RabbitMQ destroy message published. orbit-provisioner is expected to actually delete the GCP VM and is NOT expected to call back to Radar (the row no longer exists).

### 31. Reconfigure existing active server

_Domain:_ Server lifecycle (provisioning, configure, reboot, destroy, blue/green standby, script execution)
_Trigger:_ POST /api/Provisioning/Reconfigure with serverId of an Active server

_Steps:_
1. Status must be 'ready' (Standby branch handled by promote flow)
2. MessageQueue.ReconfigureServerAsync to 'configure' queue with Action='RECONFIGURE'
3. UpdateServerStatus(Configuring)

_Outputs:_ RabbitMQ configure message published; provisioner re-runs configure.py and callbacks Status=Ready.

### 32. Reconfigure due to product short-name change (RENAME)

_Domain:_ Server lifecycle (provisioning, configure, reboot, destroy, blue/green standby, script execution)
_Trigger:_ POST /api/Product/Update with a new ShortName for an existing product that already has a Ready server

_Steps:_
1. ProductController.Update (RadarBackend/Controllers/ProductController.cs:140) validates name changes and User_warned flag
2. JenkinsService.RenameFolder on the existing Jenkins folder
3. UpdateProduct in DB
4. ReverseProxyService.EvictProductFromCache(oldName)
5. ProvisioningService.LogInfo('renaming', ...)
6. ProvisioningService.UpdateServerStatus(Operation='renaming', Status='Configuring')
7. MessageQueue.ReconfigureServerAsync(..., Action='RENAME')

_Outputs:_ Folder renamed on Jenkins, server status=Configuring, RabbitMQ 'configure' message with Action='RENAME' so provisioner can update internal mappings.

### 33. Reboot server

_Domain:_ Server lifecycle (provisioning, configure, reboot, destroy, blue/green standby, script execution)
_Trigger:_ POST /api/Provisioning/Reboot

_Steps:_
1. Validate status=='ready', VmName!=null, Ip!=null
2. MessageQueue.RebootServerAsync -> 'restart' queue with OperationMessage{RequestId,Id,VMName}
3. UpdateServerStatus(Restarting)

_Outputs:_ Status=Restarting; provisioner reboots VM and posts back Status=Ready via /Provisioning/Success.

### 34. Provisioner -> Radar status callback

_Domain:_ Server lifecycle (provisioning, configure, reboot, destroy, blue/green standby, script execution)
_Trigger:_ orbit-provisioner POST /api/Provisioning/Success (or /Error)

_Steps:_
1. ProvisioningController.Success (RadarBackend/Controllers/ProvisioningController.cs:53)
2. ProvisioningService.UpdateServerStatus (RadarBackend/Services/impl/ProvisioningService.cs:78)
3. Diff-then-log: per field (Status, Ip, VmName) only logs+writes if changed
4. ProvisioningRepository.UpdateServerStatus -> resolve Status text to ServerStatus.Id, UPDATE Servers

_Outputs:_ Servers row reflects the provisioner's view of reality. ServerLogging gets one Info row per changed field.

### 35. Configuring -> Ready hand-off

_Domain:_ Server lifecycle (provisioning, configure, reboot, destroy, blue/green standby, script execution)
_Trigger:_ After ProvisioningController.Success sets status='Configuring' on a freshly provisioned VM, orbit-provisioner is expected to call POST /api/Product/CreateJobsForProduct, then POST /api/Provisioning/Success with Status='Ready'

_Steps:_
1. ProductController.CreateJobsForProduct (RadarBackend/Controllers/ProductController.cs:318): requires status=='configuring'
2. ProductService.CreateJobsForProduct (RadarBackend/Services/impl/ProductService.cs:136)
3. JenkinsService.CreateRootFolder -> POST {ReverseProxy}/product/{shortName}/createItem?name=... with Launchpad/folder.xml
4. For each ComponentConfig: CreateFolder + for each BuildSystemJob -> CreatePath (renders job XML from Launchpad/git_pipeline.xml or github_mb_pipeline.xml or git_mb_pipeline.xml)
5. When done, orbit-provisioner posts /Provisioning/Success with Status='Ready'

_Outputs:_ Jenkins folder tree and all jobs materialised; status transitions Configuring -> Ready.

### 36. Run script on Jenkins script console

_Domain:_ Server lifecycle (provisioning, configure, reboot, destroy, blue/green standby, script execution)
_Trigger:_ POST /api/Server/RunScript

_Steps:_
1. ServerService.RunScript (RadarBackend/Services/impl/ServerService.cs:123)
2. Resolve script by name; verify all <%param> placeholders are present in Parameters; substitute
3. Wrap body in try/catch that JSON-encodes any thrown exception (TryCatchScriptWrapper)
4. Verify product status == 'ready'
5. JenkinsService.Execute -> ApiUtils.JenkinsRequestApiHelperWithScript -> POST {ReverseProxy}/product/{shortName}/scriptText with basic auth (uses cached server.Token via GetJenkinsToken; fetches a new one from Jenkins user/token endpoint if absent and saves to Server.Token)
6. INSERT JenkinsScriptRecord
7. Deserialize Jenkins response into JenkinsResponse; if deserialize fails, swallow into JenkinsResponse.error

_Outputs:_ Script ran on Jenkins script console as the Orbit service account; audit row created.

### 37. Bulk run script (16-wide parallel)

_Domain:_ Server lifecycle (provisioning, configure, reboot, destroy, blue/green standby, script execution)
_Trigger:_ POST /api/Server/BulkRunScript

_Steps:_
1. ServerController.BulkRunScript (RadarBackend/Controllers/ServerController.cs:60)
2. Parallel.ForEach with MaxDegreeOfParallelism=16
3. Per item: serviceProvider.CreateScope -> resolve fresh IServerService (DbContext is not thread-safe), call RunScript, catch all exceptions into JenkinsResponse.error
4. Aggregate into ConcurrentBag, return as list

_Outputs:_ List of JenkinsResponse, one per ProductId. Order not guaranteed (ConcurrentBag).

### 38. Provision a new Jenkins job for a component

_Domain:_ BuildSystem / ComponentConfig catalog (configuration plane)
_Trigger:_ User clicks 'New Job' in the UI; Server status MUST equal 'ready'

_Steps:_
1. GET /api/GithubInstance/GetAll -> pick GithubInstanceId
2. GET /api/Component/GetComponentConfigsByProductId -> pick ComponentConfigId
3. POST /api/BuildSystemJob/Create with CreateJobModel
4.   -> BuildSystemJobController.Create: validates name/type/scm, throws InvalidServerStatusException if server != 'ready'
5.   -> backendHelper.SearchForRepoForOwner(owner, repo, githubInstance) using GithubInstance.Token (only for ScmProvider='github')
6.   -> generates RemoteAuthToken if (git + pipeline)
7.   -> jenkinsService.CreateRootFolder(productShortName) — POSTs Launchpad/folder.xml at /createItem?name=<product>
8.   -> jenkinsService.CreateFolder(productShortName, productName, componentName) — POSTs Launchpad/folder.xml at /job/<product>/createItem?name=<component>
9.   -> jenkinsService.CreatePath(productShortName, JenkinsPath, GithubInstance) — JobConfigBuilder picks template (github_mb_pipeline.xml | git_mb_pipeline.xml | git_pipeline.xml), runs 6 traits to fill %TOKENS% (DiscoveryTrait, OriginPullRequestTrait, ForkPullRequestTrait, FolderScanTriggerTrait, NoTriggerBranchTrait, BranchBuildStrategyTrait), POSTs to /job/<product>/job/<component>/createItem?name=<job> with payload
10.   -> buildSystemJobService.CreateJob(BuildSystemJob entity) -> SQL INSERT
11.   -> returns JenkinsUrlDto { JenkinsUrl, Id }

_Outputs:_ Jenkins folder hierarchy product/<P>/<C>/<JOB>; DB row in BuildSystemJob; for git+pipeline jobs a RemoteAuthToken is stored and embedded as <authToken> in the Jenkins config

### 39. Cascade delete: BuildSystemJob removal

_Domain:_ BuildSystem / ComponentConfig catalog (configuration plane)
_Trigger:_ POST /api/BuildSystemJob/Delete

_Steps:_
1. Verify server='ready'
2. jenkinsService.DeleteJob(FlatJob) — POST /job/<P>/job/<C>/job/<JOB>/doDelete
3. If any JobTriggerConfigs reference this job: jobTriggerConfigService.deleteJobtriggerConfigByJobId(jobId) — deletes all JobTriggerParameterValues, JobTriggerParameters, JobTriggerConfigs in one txn AND sends a notification email per affected ComponentConfig listing the deleted trigger names
4. buildSystemJobService.DeleteJob(id) — SQL DELETE on BuildSystemJob

_Outputs:_ Job gone from Jenkins and DB; downstream triggers gone; notification emails sent

### 40. Milestone-driven automatic build trigger (TriggerJob action)

_Domain:_ BuildSystem / ComponentConfig catalog (configuration plane)
_Trigger:_ BuildMilestone change on a Component (drives MilestoneActionConfig chain in appsettings.Radar.MileStoneChangeAction)

_Steps:_
1. Get all JobTriggerConfigs for the component via getJobTriggerConfigsByComponentId — joins on ComponentId OR (ComponentId IS NULL AND any sibling Component in the same ComponentConfig)
2. For each config whose SourceMilestoneId matches: jobs are resolved (BuildSystemJobService.GetFlatJob)
3. Each JobTriggerParameter Value is materialized: Literal -> Value verbatim; *Reflection -> GetType().GetProperty(ColumnName).GetValue() on the BuildRecord / Component / ComponentConfig / Product (TriggerJob.cs:78-134)
4. jenkinsService.TriggerBuild(productShortName, AuthenticationConfiguration.OrbitServiceAccountName, jobDetails [product/config/jobName(/branch)], parameters) — runs Scripts/ScheduleBuild.groovy via /scriptText with JSON payload; expects 'true' response

_Outputs:_ Build queued on the per-product Jenkins server; one BuildMilestonesAction record per trigger (Info or Error)

### 41. ComponentConfig Active toggle side-effects

_Domain:_ BuildSystem / ComponentConfig catalog (configuration plane)
_Trigger:_ POST /api/Component/UpdateConfig changes the active flag

_Steps:_
1. If active flipped false->true: ProductService.CreateJobsForComponent — creates the Jenkins component folder if missing and re-pushes EVERY BuildSystemJob's XML via JenkinsService.CreatePath
2. If active flipped true->false AND folder exists: JenkinsService.DeleteFolder removes the whole product/<P>/<C> tree in Jenkins (jobs in DB remain)
3. If only ShortName changed AND folder exists: JenkinsService.RenameFolder (confirmRename)
4. If ShortName or LongName changed: notificationService.Notify with template 'Component Name Change'

_Outputs:_ Jenkins folder/job state synced to DB Active flag and name

### 42. Milestone change -> email + downstream job + AV scan + GitHub tag (the main event chain)

_Domain:_ Notifications, Webhooks, Events
_Trigger:_ POST /api/Build/BuildMilestoneTransition (BuildController.cs:~250-374)

_Steps:_
1. buildService.CreateBuildMilestone(...) inserts BuildMilestonesRecord row
2. If ECM mocked records exist, buildService.UpdateEcmBuildMilestone(...) per record (external ECM REST call)
3. Build ActionModel with Product/Component/Build snapshot fields
4. buildService.GetMilestoneActionConfigs(promotionState) -> list of action class names eligible at the new milestone's promotion state
5. For each: actionFactory.CreateAction(actionConfig.ClassInfo) — reflection-resolved from 'RadarBackend.Actions.impl.<ClassInfo>' (ActionFactory.cs:9-21). Action types wired: Notify, TriggerJob, TagGithub, TriggerAvScan, SetRetainPermanentlyFlag
6. action.Execute(actionModel) — each returns IEnumerable<BuildMilestonesAction> (Info/Warning/Error rows)
7. buildService.AddActionsToBuildMilestone(milestoneRecordId, responses) persists them
8. Notify action: notificationService.Notify(productId, 'Milestone Change', actionModel) -> renders EmailTemplates/MilestoneChange.liquid with {BuildMilestone, NewBuildMilestone, Username, ProductName, ComponentName, ComponentVersion, BuildNumber} -> SmtpService.SendEmail to subscription.Email
9. TriggerJob action: looks up JobTriggerConfigs for componentId where config.BuildMilestoneId == newMilestoneId, builds Jenkins job-path + reflected parameters, calls jenkinsService.TriggerBuild(productShortName, OrbitServiceAccountName, jobPath, parameters); on failure SendFailureEmail -> notificationService.Notify(productId, 'Trigger Job Failure', { bodyMessage })
10. TriggerAvScan action: avScanService.TriggerScan(buildRecordId) submits an AWS Batch job
11. TagGithub action: bomService.TagGitCodeExport for each git CodeExport associated with the build

_Outputs:_ BuildMilestonesRecord row + N BuildMilestonesAction rows. Optionally: outbound email to subscribed DL, Jenkins job triggered, AWS Batch job submitted, GitHub tag created. Returned via GET /Build/BuildMilestoneHistory.

### 43. Subscribe a product DL to a notification

_Domain:_ Notifications, Webhooks, Events
_Trigger:_ POST /api/Notification/Subscription with { ProductId, NotificationId, Email }

_Steps:_
1. ProductAction filter validates caller has rights on ProductId
2. NotificationService.ManageSubscription: validates product+notification exist; validates email domains via EmailService.ValidateDomains against Smtp.ValidEmailDomains
3. NotificationRepository.ManageSubscription branches: (existing sub + empty email) -> Remove; (existing sub + email) -> Update; (no sub + email) -> Insert
4. SaveChanges + return FlatSubscription -> SubscriptionDto

_Outputs:_ Subscription row inserted/updated/deleted

### 44. Inbound webhook -> trigger Jenkins job (the only true outbound-system-friendly webhook)

_Domain:_ Notifications, Webhooks, Events
_Trigger:_ POST /api/BuildSystemJob/WebhookJobTrigger (no auth)

_Steps:_
1. BackendHelper.GetParameters() reads query string into Dictionary, reads raw body into Parameters['payload']
2. Extracts jobId + branch (required), removes them from Parameters
3. Adds orbitGUID to Parameters
4. BuildSystemJobService.GetJob(jobId) -> Job entity
5. If type=='mb pipeline' && branch empty -> BranchMissingException (400)
6. productService.GetServerStatus(productId) — must be 'ready', else InvalidServerStatusException (400)
7. jenkinsService.TriggerBuild on the Jenkins reverse proxy with username='upstream-process'

_Outputs:_ Jenkins build queued. Response: TriggerBuildDto { Url, OrbitGuid }. NO BuildRecord row created here — the Jenkins job is expected to call POST /api/Build/BuildRecord itself.

### 45. Provisioner async callback chain (Radar -> RabbitMQ -> orbit-provisioner -> Radar)

_Domain:_ Notifications, Webhooks, Events
_Trigger:_ User calls POST /api/Provisioning/Provision (or Reconfigure/Restart/Destroy)

_Steps:_
1. ProvisioningService publishes ProvisionMessage/ReconfigureMessage/OperationMessage to one of four RabbitMQ queues: provision/configure/restart/destroy (per CLAUDE.md MessageQueue.cs)
2. Channel.BasicPublishAsync — fire-and-forget, NO publisher confirms
3. orbit-provisioner (external) consumes, performs the operation
4. On completion provisioner calls back POST /api/Provisioning/Success { Id, Operation, Status, Ip? } -> UpdateServerStatus
5. On error provisioner calls back POST /api/Provisioning/Error { Id, Operation, Message } -> LogError (insert ServerLogging) + UpdateServerStatus to 'Error'

_Outputs:_ Server.Status transitions through Provisioning/Ready/Error/etc.; ServerLogging row appended on errors

### 46. Out-of-band notification emits (controller/service direct calls)

_Domain:_ Notifications, Webhooks, Events
_Trigger:_ Specific mutation endpoints

_Steps:_
1. ProductController.Update (when ShortName/LongName change) -> notificationService.Notify(productId, 'Product Name Change', { Username, Old/New Short/Long }) [ProductController.cs:239-251]
2. ComponentController (when component config name changes) -> notificationService.Notify(productId, 'Component Name Change', { Username, Old/New Short/Long }) [ComponentController.cs:244-256]
3. DockerImageController.UpdateDockerImage -> 'Docker Config Change' [DockerImageController.cs:142-154]
4. DockerImageController.Delete -> 'Docker Config Deleted' [DockerImageController.cs:181-191]
5. JobTriggerConfigService.deleteJobtriggerConfigByJobId (on cascade) -> 'Delete job trigger config' (one per affected component) [JobTriggerConfigService.cs:133, 147]

_Outputs:_ Synchronous SMTP send if matching Subscription exists; silently no-op (Info-logged) if no Subscription

### 47. Jenkins URL -> Radar BuildRecord

_Domain:_ Miscellaneous Controllers + Dependent-Chain Composite Tools
_Trigger:_ QA pastes a Jenkins build URL (e.g. https://jenkins.../job/Foo/job/main/123/) and needs the matching BuildRecord

_Steps:_
1. Parse URL -> extract productShortName (root folder), componentShortName (subfolder), jobName, branch, buildNumber (per orbit-pypeline conventions documented in radar-api.md UI->backend mapping)
2. GET /Product/GetProductByShortName?shortName=<productShortName> -> Product{ProductId}
3. GET /BuildSystemJob/GetBuildSystemJobIdByName?productName=&componentName=&jobName= -> {BuildSystemJobId}  (BuildSystemJobController.cs:457-475)
4. GET /Build/BuildRecord?componentName=&componentVersion=&buildNumber=&type=Build -> BuildRecordDto  (BuildController.cs:86-105)
5. Alternative: if the Jenkins build emitted an orbitGUID, prefer GET /Build/GetBuildByGuid?guid=<guid>  (BuildController.cs:951-957) - O(1) by Guid index

_Outputs:_ BuildRecordDto including BuildRecordId, BuildUrl, BuildMilestone, AvScanStatus

### 48. PR# / commit SHA -> every Radar BuildRecord that included that PR

_Domain:_ Miscellaneous Controllers + Dependent-Chain Composite Tools
_Trigger:_ Investigating a regression - 'which builds shipped commit abc1234?'

_Steps:_
1. GH API: resolve PR# -> head commit SHA (out-of-band, via gh CLI/REST)
2. Iterate active Products: GET /Product/GetAllProducts -> filter to relevant org/repo
3. For candidate components: POST /Build/GetBuildsForComponent (BuildController.cs:833-857) with date filter
4. For each candidate BuildRecord: GET /Bom/ExternalBom?buildRecordId= -> inspect CodeExports[].ScmCommit  (BomController.cs:322-333) and OrbitDependencies[].DependencyBuildRecordId
5. Recurse into OrbitDependency build records (BomService.GetDependencyGraph - BomController.cs:341-345) to catch transitive inclusions
6. Filter results where any CodeExport.SourceCode.ScmCommit == target SHA

_Outputs:_ List[{BuildRecordId, Product, Component, Version, BuildNumber, BuildMilestone, MatchType (direct|transitive)}]

### 49. Create Product + Component + Job end-to-end

_Domain:_ Miscellaneous Controllers + Dependent-Chain Composite Tools
_Trigger:_ Onboarding a new component to Orbit

_Steps:_
1. POST /Product/Create body={ShortName,LongName} -> {Id:productId}  (ProductController.cs:52-95). [AllowEveryone] - any authed user. Auto-adds current user via membershipService.AddUsersToProduct.
2. POST /Provisioning/Provision body={ProductId,TemplateName:'OrbitJenkins',TemplateVersion,VMSize:'small',Active:true} -> ServerDto (async; goes to RabbitMQ -> orbit-provisioner)
3. POLL: GET /Product/Server?productId= until ServerStatus == 'ready'  (productService.GetServerStatus)
4. POST /Component/CreateConfig body={productId,shortName,longName,whitelistingPromotionState,whitelistingExclusions[]} -> {Id:componentConfigId}  (ComponentController.cs:42-90)
5. GET /GithubInstance/GetAll -> pick GithubInstanceId
6. POST /BuildSystemJob/Create body={Name,ComponentConfigId,Type:'mb pipeline'|'pipeline',ScmProvider:'github',ScmScriptPath:'.orbit/standard.groovy',RepoOwner,RepoName,GithubInstanceId,...} -> {JenkinsUrl,Id:jobId}  (BuildSystemJobController.cs:99-210). Validates GHE repo exists via backendHelper.SearchForRepoForOwner.
7. (optional) POST /JobTriggerConfig/JobTriggerConfig body={Name,SourceConfigId,TargetJobId:<jobId>,TargetBranch} to chain a downstream job

_Outputs:_ Full product onboarded: ProductId, ServerId (ready), ComponentConfigId, BuildSystemJobId, JenkinsUrl

### 50. Trigger build -> wait -> get BOM + console + results

_Domain:_ Miscellaneous Controllers + Dependent-Chain Composite Tools
_Trigger:_ QA wants to trigger a job, see its outcome, pull every artifact

_Steps:_
1. POST /BuildSystemJob/Trigger body={Id:jobId,Branch,Parameters{}} -> {JobUrl,orbitGUID}  (BuildSystemJobController.cs:427-442). Auto-injects orbitGUID for correlation.
2. POLL: GET /Build/GetBuildByGuid?guid=<orbitGUID> every Ns - returns 404 until pipeline-common's radar.call() posts the BuildRecord. Then returns BuildRecordDto with BuildRecordId.
3. POLL: GET /Build/BuildMilestone?... or GET /Build/BuildMilestoneHistory?buildRecordId= - watch for terminal milestone (BUILD PASSED=20, BUILD FAILED=15, RTQA=100)
4. GET /Build/ConsoleLog?buildRecordId=&start=0 (BuildController.cs:898-930) - PROXIES to Jenkins cleanLogText/progressiveText. Stream by advancing start.
5. GET /Bom/Bom?buildRecordId= -> BomDto
6. GET /Bom/BuildDependencyTable?buildRecordId= -> all OrbitDependencies, EcmDependencies, ArtifactoryDependencies, CodeExports
7. GET /Test/TestResults?buildRecordId= + /InterOp/InterOpTestResults + /CodeCoverage/CodeCoverageResults + /Coverity/CoverityResults + /QwietAi/Scans + /VerDir/VerDirResults + /Protex/ProtexResults + /Artifacts/Artifacts

_Outputs:_ Full end-to-end build observation: status, console, BOM, all scan results, artifacts

### 51. Promote build through gated milestones with auto-actions + notifications

_Domain:_ Miscellaneous Controllers + Dependent-Chain Composite Tools
_Trigger:_ Manual RTQA promotion after validation passes

_Steps:_
1. GET /Build/BuildMilestoneProgressions?buildRecordId= -> list of valid next milestones (BuildController.cs:396-403)
2. POST /Bom/LockBom body={BuildRecordId} - REQUIRED before promoting past gating milestones (BomController.cs:269-289)
3. POST /Build/BuildMilestone body={BuildRecordID, BuildMilestone:'RTQA', Comment, TagGithub:true|false, CustomTag} -> IEnumerable<BuildMilestoneRecordDto>  (BuildController.cs:252-375). Internally: runs MileStoneChangeValidation chain; runs MileStoneChangeAction chain (SetRetainPermanentlyFlag, TriggerJob, Notify) keyed by promotion state; updates ECM master records; appends history.
4. GET /Build/BuildMilestoneHistory?buildRecordId= -> confirm advance
5. (side-effect happens automatically) Notification chain fires via INotificationService.Notify for subscribers

_Outputs:_ Build advanced; ECM mocked records updated; subscribers emailed; optional downstream jobs triggered

### 52. Add user to product (Jenkins-synced)

_Domain:_ Miscellaneous Controllers + Dependent-Chain Composite Tools
_Trigger:_ Adding a contributor to a product

_Steps:_
1. GET /Membership/Users -> resolve target username(s) to userIds
2. POST /Membership/AddUsersToProduct body={userIds[],productId}  (MembershipController.cs:540-566). Requires server.Status=='ready'. Pulls LDAP entries for each user (membershipService.GetLdapUsers), then jenkinsService.UpdateUserRoles(productShortName, users, 'product_user', true) - SYNCS TO JENKINS - then writes ProductGroupUser rows.
3. (optional) POST /Membership/UpdateProductGroupUser body={userId,productId,groupId} to put user in a non-default product group  (MembershipController.cs:619-650). Enforces AdminWillExistAfterUpdate.

_Outputs:_ User now appears in Jenkins folder ACL AND Radar product permission table

### 53. Service-account login + product enumeration + permission audit

_Domain:_ Miscellaneous Controllers + Dependent-Chain Composite Tools
_Trigger:_ MCP boot - need to know what this service token can do

_Steps:_
1. POST /Membership/AuthenticateService body={username,password} -> {Token,Expiry}. (OR use the long-lived token from Vault as orbit_radar_cred.)
2. GET /Membership/LoggedInUserPermissions Auth: Bearer -> {isRoot, global:[perms], productGroups:[{name,permissions,productIds}]}  (MembershipController.cs:694-734)
3. GET /Membership/Permissions -> universe of permission strings to compare against (MembershipController.cs:458-481)
4. GET /Product/GetAllProducts -> intersect with permissions to know what's actionable

_Outputs:_ Capability matrix: which products this token can mutate, which it can only read

### 54. Fleet-wide Groovy script execution + result aggregation

_Domain:_ Miscellaneous Controllers + Dependent-Chain Composite Tools
_Trigger:_ 'Apply this Groovy script to every Jenkins controller'

_Steps:_
1. GET /Server/GetScripts -> verify ScriptName is in the whitelist (ServerController.cs:42-46)
2. GET /Product/Servers -> all servers (productService.GetServers)
3. Filter to status=='ready' productIds
4. POST /Server/BulkRunScript body={ProductIds[], ScriptName, Parameters} -> IEnumerable<JenkinsResponse>  (ServerController.cs:60-83). Runs up to 16 in parallel with per-thread DI scope. Catches per-product exceptions into {productId, error} entries.
5. Aggregate: bucket responses by success/error; surface error rows for retry

_Outputs:_ Per-product script output; failure ledger

### 55. RTQA-readiness gate report for a build

_Domain:_ Miscellaneous Controllers + Dependent-Chain Composite Tools
_Trigger:_ Before promoting a build, want a single 'is this build safe to ship to QA?' verdict

_Steps:_
1. GET /Build/BuildRecord?buildRecordId= -> base record (BuildMilestone, AvScanStatus, WhitelistingStatus)
2. GET /Build/HighLevelBuildReport?productName=&componentName=&componentVersion=&buildNumber=&branch= -> KPI summary  (BuildController.cs:429-)
3. GET /Bom/Bom + /Bom/BuildDependencyTable -> verify BOM exists + locked (BomService.IsBomLocked)
4. GET /Test/TestResults + /InterOp/InterOpTestResults -> any Failed? any Pending?
5. GET /CodeCoverage/CodeCoverageResults -> threshold check
6. GET /Coverity/CoverityResults -> NewDefectsFound count
7. GET /QwietAi/Scans + /VerDir/VerDirResults + /Protex/ProtexResults -> security/compliance status
8. GET /Build/BuildMilestoneProgressions -> is RTQA in the allowed list? (if not, gates are unmet)
9. GET /Artifacts/Artifacts -> artifacts present + AV-scanned

_Outputs:_ Composite report {ready:bool, blockers:[...], warnings:[...]}

### 56. External (non-Jenkins) build ingest in one shot

_Domain:_ Miscellaneous Controllers + Dependent-Chain Composite Tools
_Trigger:_ External CI (e.g. radar-uploader, an internal team's Bamboo) wants to post a whole completed build

_Steps:_
1. GET /BuildSystemMappings/GetBuildSystemMapping?value=<external-project>&buildSystemName=<sys> -> {ProductName, ComponentName} (BuildSystemMappingsController.cs:33-49). Required FIRST step - external project names don't match Radar taxonomy.
2. POST /Build/Create body={ProductName, ComponentName, BuildSystemName, ComponentVersion, BuildNumber, Type, BuildResult, Artifacts:[], Boms:[], Milestones:[], ...} -> {BuildRecordId, BuildNumber, PackageNumber}  (BuildController.cs:983-1252; per radar-api.md /Create is 'everything-at-once' for external integrators). Uses ITaxonomyConfiguration.Mappers to load a per-build-system mapper class.
3. (automatic inside /Create) Milestone history walked - actions fire as if the build progressed naturally

_Outputs:_ Fully-formed BuildRecord with BOM + milestones + artifacts

### 57. Rename product with full propagation (Jenkins folder + reverse-proxy cache + ECM)

_Domain:_ Miscellaneous Controllers + Dependent-Chain Composite Tools
_Trigger:_ Product needs a renamed short name

_Steps:_
1. GET /Product/Server?productId= -> verify Server.Status in ('none','ready')
2. POST /Product/Update body={Id,ShortName,LongName,User_warned:true}  (ProductController.cs:136-252). Internally: Jenkins folder rename via jenkinsService.RenameFolder; reverseProxyService.EvictProductFromCache; provisioningService.LogInfo+UpdateServerStatus('renaming','Configuring'); messageQueue.ReconfigureServerAsync('RENAME') with a freshly-minted service-account token for the product; notificationService.Notify subscribers of 'Product Name Change'
3. POLL: GET /Provisioning/Server until back to 'ready'

_Outputs:_ Renamed product everywhere with reload semantics

### 58. Set up cascading build chain (Build -> QA -> Release)

_Domain:_ Miscellaneous Controllers + Dependent-Chain Composite Tools
_Trigger:_ Wiring up downstream automation after a job exists

_Steps:_
1. GET /JobTriggerConfig/JobTriggerParameterConfigs -> list of available parameter-config strategy names
2. GET /BuildSystemJob/GetBuildSystemJobsByProductId?productId= -> resolve source + target jobs to ids
3. GET /JobTriggerConfig/GetJobParameters?id=<targetJobId>&branch= -> learn target's parameter shape
4. POST /JobTriggerConfig/JobTriggerConfig body={Name,SourceConfigId,TargetJobId,TargetBranch,Parameters[]} -> TriggerDto  (JobTriggerConfigController.cs:128-140). Enforces uniqueness per product (ExistsInProduct).
5. (optional) Repeat for additional Source->Target edges

_Outputs:_ Trigger graph saved

---

## Composite-tool suggestions

These are the agents' suggestions for what the Radar MCP should expose as first-class composite tools (vs raw endpoint wrappers). This drives the MCP design.

### From: BOM (Bill of Materials)

**`radar_bom_get_complete`** - Fetch the full picture of a BOM in one call: root BomDto + table dependencies (Artifactory/Orbit up&down/Ecm/GitCheckouts) + dependency graph + EcmMockMasterRecord ids + symbol transactions, with all links resolved. Today this requires 4 separate REST calls and reasoning about which DTO has what.
- _Inputs:_ buildRecordId, optional graphDepth (default 1, max 10), optional includeGraph (default true)
- _Outputs:_ { bom: BomDto, dependencies: AllBuildDependenciesDto, graph?: DependencyGraph, ecmMockMasterRecordIds: int[] }
- _Internal steps:_
  - GET Bom/Bom?buildRecordId=N
  - GET Bom/BuildDependencyTable?buildRecordId=N
  - GET Bom/EcmMockMasterRecord?buildRecordId=N
  - (optional) GET Bom/BuildDependencyGraph?buildRecordId=N&depth=D

**`radar_bom_write_and_lock`** - Idempotently materialize an entire BOM from a single composite payload (init + N code exports + N orbit deps + N ecm deps + N artifactory deps + symbol txn + ecm mock + av dat ver + lock). Today this is 7+ separate API calls in a brittle pipeline-common groovy chain (bom.groovy 4-203). Encapsulates the strict order (must init before any child, must lock last) and the lock-trap (any child after lock = 400).
- _Inputs:_ { buildRecordId, bomType, buildSystem, buildSystemVersion, codeExports[], orbitDependencies[], ecmDependencies[], artifactoryDependencies[], symbolTransactions[], ecmMockMasterRecordIds[], avDatVersion?, lock: bool }
- _Outputs:_ { bomId, createdCounts: {codeExports, orbitDeps, ecmDeps, artifactoryDeps, symbolTxns, ecmMocks}, locked: bool, errors[] }
- _Internal steps:_
  - If !DoesBomExist: POST Bom/Bom (with BomModel)
  - For each codeExport: POST Bom/CodeExport
  - For each orbitDep: POST Bom/OrbitDependency
  - For each ecmDep: POST Bom/EcmDependency
  - For each artifactoryDep: POST Bom/ArtifactoryDependency
  - For each symTxn: POST Bom/SymbolTransaction
  - For each ecmMockId: POST Bom/EcmMockMasterRecord
  - If avDatVersion: POST Build/AntivirusDatVer (yes, the BuildController -- not BomController despite the groovy URL suggesting otherwise)
  - If lock: POST Bom/LockBom

**`radar_bom_diff`** - Diff two BOMs (e.g., 'what changed between build 12345 and 12346 of the same component'). Radar has NO native BomComparison endpoint -- this fills the gap. QA could use it to validate that a release-candidate build only differs from the prior one in expected dependency upgrades.
- _Inputs:_ buildRecordIdA, buildRecordIdB
- _Outputs:_ { added: {codeExports[], orbitDeps[], ecmDeps[], artifactoryDeps[]}, removed: {...}, changed: [{path, fromCommit, toCommit, fromBuildNumber, toBuildNumber, ...}] }
- _Internal steps:_
  - GET Bom/Bom?buildRecordId=A and =B
  - GET Bom/BuildDependencyTable for each
  - Set-diff CodeExports by (GithubInstance, ScmPath); detect commit/branch drift
  - Set-diff OrbitDependencies by (Product, Component); compute build-number delta
  - Set-diff EcmDependencies by (EcmProjectName, EcmBuildNumber)
  - Set-diff ArtifactoryDependencies by (instance, root)

**`radar_bom_resolve_upstream_chain`** - Recursively expand every Orbit upstream of a build to N levels using the depth-bounded graph endpoint, then for each upstream load its own BOM, returning a flattened ancestry with each node's product+component+milestone+SHA -- exactly the info QA needs when triaging 'where did this binary come from'. The raw graph endpoint returns ids+tooltips only; this enriches.
- _Inputs:_ buildRecordId, depth (1-10)
- _Outputs:_ { root: BomDto, ancestors: [{buildRecordId, productLongName, componentLongName, componentVersion, buildNumber, milestone, codeExports[], parentBuildRecordIds[]}] }
- _Internal steps:_
  - GET Bom/BuildDependencyGraph?buildRecordId=N&depth=D
  - For each positive node id in graph.nodes: GET Bom/Bom?buildRecordId=id (and optionally GET Build/BuildRecord/{id} for milestone/timestamp)
  - Reconstruct adjacency from graph.edges

**`radar_bom_health_check`** - Pre-flight a build's BOM completeness before lock. Returns a checklist (BOM exists, AV DAT version recorded, at least one CodeExport, no missing-LFS-instance issues, no orphan SymbolTransactions, etc.). QA today inspects this manually in the Dependencies tab; automating prevents shipping a locked BOM that's missing data.
- _Inputs:_ buildRecordId
- _Outputs:_ { status: 'ready'|'incomplete'|'locked', checks: [{name, ok, detail}] }
- _Internal steps:_
  - GET Bom/Bom?buildRecordId -- presence + AntiVirusDatVer + BomLocked
  - GET Bom/BuildDependencyTable -- count code exports / orbit deps / ecm deps / artifactory deps
  - Optionally check EcmMockMasterRecordIds for mocked-ECM scenarios
  - Aggregate into checklist

**`radar_bom_tag_git_export`** - BomService.TagGitCodeExport (Services/impl/BomService.cs:256-278) tags a Git ref via the GitHub instance creds, used to mark a commit as 'this is what build N shipped'. There is NO HTTP endpoint for it today (service-only), so QA can't trigger from outside. Expose as MCP: given (buildRecordId, tagName), look up the build's Git code exports, validate tag-vs-commit, and apply.
- _Inputs:_ buildRecordId, tagName, optional bomTypeFilter='SCM'/'Build'
- _Outputs:_ { tagged: [{repo, commit, tag}], skipped: [{repo, reason}], errors: [{repo, message}] }
- _Internal steps:_
  - Service-level: BomService.GetFlatGitCodeExports(buildRecordId)
  - For each: BomService.TagGitCodeExport(codeExport, tagName) (uses GitHub instance basic-auth + apiUtils.GetTag / TagGithubRepository)
  - Note: requires either adding an HTTP wrapper in the backend, or the MCP performing the GitHub tag itself after reading the code-export list -- flagged as a gap

### From: BuildRecord lifecycle (BuildController + BuildService + BuildRepository + entire BuildRecords/* satellite-table family)

**`radar_create_build_record_for_jenkins_job`** - One-shot helper that matches what pipeline-common/vars/radar.groovy does on every Jenkins build — caller passes only what's commonly available from Jenkins env (job path, build number, branch, product, component, version) and the tool fills in Type defaults, BuildMilestone='Queued', BuildResult='IN_PROGRESS' implicit defaults, and returns BuildRecordID+BuildNumber+PackageNumber. Lets QA simulate or replay a pipeline-style creation without re-implementing the env-mapping logic.
- _Inputs:_ { product, component, componentVersion, jenkinsBuildUrl, jenkinsBuildNumber, branch?, type? (Default), guid? (auto-gen if missing), parameters? }
- _Outputs:_ { buildRecordId, buildNumber, packageNumber?, guid }
- _Internal steps:_
  - POST /Build/BuildRecord with BuildMilestone='Queued', BuildSystemNumber=jenkinsBuildNumber, GUID=guid
  - Persist returned buildRecordId in MCP session for later chained calls

**`radar_promote_build_with_diagnostics`** - POST /Build/BuildMilestone then immediately fetch and return the full history + each action's Info/Warning/Error rows so the caller can see what fired. Raw endpoint returns the history but the caller still needs to know how to interpret action types — this packages it.
- _Inputs:_ { buildRecordId, targetMilestone, comment, tagGithub? }
- _Outputs:_ { ok, transitionId, validatorErrors[], actions: [{name, type: 'Info'|'Warning'|'Error', message}], newCurrentMilestone, newPromotionState }
- _Internal steps:_
  - GET /Build/BuildMilestoneProgressions to check it's allowed
  - POST /Build/BuildMilestone
  - Parse response array; surface any Error-typed BuildMilestonesAction rows
  - (Optional) fetch the JobTriggerConfig rows that should have fired for this milestone+component and report 'expected-vs-actual triggered jobs'

**`radar_get_full_build_picture`** - Composite view: BuildRecord + milestone history + steps + logs + parameters + nodes + signing + AV status + artifact location + downstream-triggered builds — what a QA engineer actually needs to debug 'what happened to my build'. Replaces ~10 separate API calls.
- _Inputs:_ { buildRecordId } OR { guid } OR { product, component, version, buildNumber, packageNumber? }
- _Outputs:_ { buildRecord, milestoneHistory[], buildSteps[], buildLogs[], buildParameters[], buildNodes[], buildSignings[], avScan, artifact: {artifactory|fileshare}, downstreamTriggeredBuilds[] (resolved via orbitGUID parameter or by reading BuildMilestonesAction Info messages for 'Successfully triggered downstream job ...') }
- _Internal steps:_
  - GET /Build/BuildRecord
  - GET /Build/BuildMilestoneHistory
  - GET /Build/Logs
  - GET /Build/GetParameters
  - Query downstream builds by GUID via GET /Build/GetBuildByGuid for any chained orbitGUIDs

**`radar_wait_for_build_milestone`** - Poll until a build reaches a given milestone (or terminal failure). Today the caller has to roll their own polling loop against GET /Build/BuildRecord or BuildMilestoneHistory. With known terminal milestones ('BUILD PASSED', 'BUILD FAILED', 'BUILD ABORTED'), this can short-circuit on terminal states.
- _Inputs:_ { buildRecordId, targetMilestone, timeoutSeconds (default 1800), pollIntervalSeconds (default 30) }
- _Outputs:_ { reached: bool, finalMilestone, finalBuildResult, history[] }
- _Internal steps:_
  - Loop: GET /Build/BuildRecord; check BuildMilestone == target OR in terminal set
  - Surface intermediate transitions as progress events
  - Return on terminal or timeout

**`radar_replay_build_with_overrides`** - QA replay tool — given an existing BuildRecord, kick off a NEW Jenkins build via /BuildSystemJob/Trigger using the same params (resolved via GET /Build/GetParameters) but with caller overrides. Captures the orbitGUID linking the new build back to the original via BuildRecord.GUID column.
- _Inputs:_ { sourceBuildRecordId, paramOverrides?: {key:value}, branchOverride? }
- _Outputs:_ { triggeredJobUrl, newOrbitGUID, predictedNewBuildRecordId (resolved by polling /Build/GetBuildByGuid for ~60s) }
- _Internal steps:_
  - GET /Build/BuildRecord (source)
  - GET /Build/GetParameters
  - Resolve BuildSystemJob via product+component+jobName -> /BuildSystemJob/GetBuildSystemJobIdByName
  - POST /BuildSystemJob/Trigger with merged params + new orbitGUID
  - Poll /Build/GetBuildByGuid to resolve the new buildRecordId

**`radar_find_latest_passed_artifact`** - QA's daily task: 'give me the artifactory URL of the latest BUILD PASSED build of component X version Y'. Wraps BuildSearchByType with sensible defaults + extracts ArtifactoryURL+ArtifactoryServer+ArtifactoryServerCredentialId so the caller can immediately download.
- _Inputs:_ { productName, componentName, componentVersion, milestone? ('BUILD PASSED'), type? ('Build'), useExactMilestone? (true) }
- _Outputs:_ { buildRecordId, buildNumber, packageNumber, artifactoryUrl, artifactoryServer, artifactoryServerCredentialId, artifactsRoot, fileshare?: {server,path} }
- _Internal steps:_
  - GET /Build/BuildSearchByType
  - Map BuildRecordDto fields

**`radar_compare_builds`** - Diff two builds: same component different versions OR same version different builds. Highlights diff in BuildSteps results (which steps changed PASS->FAIL), parameter changes, milestone-history differences, scan-count deltas.
- _Inputs:_ { buildRecordIdA, buildRecordIdB }
- _Outputs:_ { stepDiffs: [{name, aResult, bResult}], paramDiffs, milestoneDiffs, scanCountDeltas: {coverity, verdir, qwietai, protex, codeCoverage}, durationDelta }
- _Internal steps:_
  - Fetch BuildRecordDto + GetParameters + BuildMilestoneHistory for both
  - Compute diff client-side

**`radar_list_builds_with_smart_filter`** - Wraps /Build/BuildRecords + /Build/GetLatestPromotedBuilds + /Build/GetBuildsForComponentVersion behind a single 'show me builds matching...' tool that picks the right endpoint based on which filters are supplied. The raw endpoints overlap confusingly.
- _Inputs:_ { product?, component?, version?, branch?, milestone?, promotionState?, sinceMinutes?, type? }
- _Outputs:_ Unified BuildRecordWithComponentAndMilestoneDto[]
- _Internal steps:_
  - If sinceMinutes set -> /Build/GetLatestPromotedBuilds
  - Else if component+version -> /Build/GetBuildsForComponentVersion (paginated)
  - Else if component -> /Build/BuildRecords
  - Normalize response shape

**`radar_full_build_creation_with_artifacts`** - For non-Jenkins importers: create a BuildRecord + BOM + milestone history + artifact location in one call (wraps /Build/Create's many required fields with sensible defaults). Today /Build/Create has 15+ required fields and complex validation; QA importing test data trips on this constantly.
- _Inputs:_ { product, component, version, buildNumber, branch?, milestone (terminal), buildResult, buildUrl, buildSystemName, buildSystemVersion, originalIdentifier, artifactory?: {url, buildUrl, root, server} OR fileshare?: {server, relativePath} }
- _Outputs:_ { buildRecordId, buildNumber, packageNumber }
- _Internal steps:_
  - Validate inputs locally before hitting endpoint
  - POST /Build/Create with computed defaults (Type, BOMLocked=false, single-row BuildMilestoneHistory)

**`radar_milestone_state_machine_dump`** - Return the live milestone configuration: every BuildMilestone row + every MilestoneActionConfig + every JobTriggerConfig — so a caller can answer 'what will happen if I promote build X to milestone Y?' before doing it. Today this requires probing /Build/BuildMilestone (list) + /Build/BuildMilestoneProgressions (per build) + reading code to find the action factory.
- _Inputs:_ { componentId? (filters JobTriggerConfig) }
- _Outputs:_ { milestones: [{id, name, level, promotionState, canRepeatLevel}], actionConfigs: [{name, classInfo, minPromotionState}], triggerConfigs: [{milestoneId, componentId, buildSystemJobId, branch, jobPath, parameters[]}] }
- _Internal steps:_
  - GET /Build/BuildMilestone?minPromotionState=0
  - Combine with milestone-action config + JobTriggerConfig (would need a new read-only endpoint OR scrape from /Build/BuildMilestoneProgressions across known builds)

### From: Jenkins -> Radar callbacks (how Jenkins / pipeline-common talks to Radar)

**`radar_simulate_build`** - End-to-end birth+populate+complete of a synthetic build record so QA can test downstream consumers (CDA, validation, signing) without actually running a Jenkins job. Executes the full canonical order (see flow #1) with sensible defaults.
- _Inputs:_ {productName, componentName, componentVersion, branch?, buildType=Build|Package|BuildAndPackage|Default, includeBom=true, includeArtifactory=false, finalMilestone='BUILD PASSED', finalResult='SUCCESS'}
- _Outputs:_ {buildRecordId, buildNumber, packageNumber, orbitGUID, milestonesAdvancedThrough, callsMade: []}
- _Internal steps:_
  - Generate a fresh GUID
  - POST /Build/BuildRecord with the synthetic values (Url=https://example.com/job/synth/1, BuildSystemJobName=synth-job, BuildMilestone='Queued', BuildSystemNumber=time-based int)
  - POST /Bom/Bom
  - POST /Build/Node (synthetic node)
  - (optional) POST /Bom/CodeExport with a registered Github instance + dummy SHA
  - (optional) POST /Build/ArtifactoryUrl + POST /Artifacts/Artifacts with one fake file
  - POST /Build/BuildStep 'Compile' Pass
  - POST /Bom/LockBom
  - POST /Build/BuildMilestone advancing toward target -- handle validator-chain failures by surfacing the 400 message
  - POST /Build/BuildResult

**`radar_get_full_build_picture`** - One call returns everything anyone might want about a build -- core record, milestone history, BOM, dependencies (graph), artifacts list, test records, coverage, coverity, protex, verdir, qwietai, signings, logs. Instead of QA chaining 10 GETs.
- _Inputs:_ {buildRecordIdOrGuid}
- _Outputs:_ Composite object with all per-build read endpoints rolled up + computed: {core: BuildRecordDto, milestones: [], bom: BomDto, codeExports: [], orbitDeps: [], ecmDeps: [], artifactoryDeps: [], dependencyGraph, artifacts, tests: [], coverage: [], coverity: [], protex: [], verdir: [], qwietai: [], signings: [], logs: []}
- _Internal steps:_
  - GET /Build/BuildRecord or /Build/GetBuildByGuid
  - GET /Build/BuildMilestoneHistory
  - GET /Bom/Bom + /Bom/BuildDependencyGraph + /Bom/BuildDependencyTable + /Bom/ArtifactoryDependencies
  - GET /Artifacts/Artifacts
  - GET /Test/TestResults
  - GET /CodeCoverage/CodeCoverageResults
  - GET /Coverity/CoverityResults
  - GET /Protex/ProtexResults
  - GET /VerDir/VerDirResults
  - GET /QwietAi/Scans
  - GET /Build/Logs

**`radar_trigger_and_wait`** - Trigger an Orbit Jenkins job (via Radar -- not direct Jenkins) and block until the resulting BuildRecord completes, returning the BuildRecord. Wraps the trigger+poll pattern from radar.groovy:523-583.
- _Inputs:_ {productName, componentName, jobName, branch?, parameters={}, timeoutSeconds=3600, pollIntervalSeconds=60}
- _Outputs:_ {triggeredJobUrl, orbitGUID, buildRecordId, finalBuildResult, milestoneHistory}
- _Internal steps:_
  - GET /BuildSystemJob/getBuildSystemJobIdByName -> jobId
  - POST /BuildSystemJob/Trigger -> {JobUrl, orbitGUID}
  - Loop with backoff: GET /Build/GetBuildByGuid?guid=orbitGUID until BuildResult ∉ {null, 'IN_PROGRESS'} or timeout
  - On success: GET /Build/BuildMilestoneHistory + return
  - On failure: include the last log lines via /Build/Logs

**`radar_find_last_good_build`** - QA's #1 question -- 'what's the latest build at milestone X for component Y version Z?'. Hides the BuildSearch quirk that you must supply useExactMilestone correctly.
- _Inputs:_ {productName, componentName, componentVersion, minimumMilestone='BUILD PASSED', type='Build', exactMatch=false}
- _Outputs:_ BuildRecordDto + computed: artifactoryUrl, gitCommit (from CodeExport), buildNumber, age
- _Internal steps:_
  - GET /Build/BuildSearchByType with useExactMilestone=exactMatch
  - GET /Bom/Bom for the SCM commit + CodeExport rows
  - Format the response into a denormalized object

**`radar_promote_build`** - Walk a build through a sequence of milestones with one call -- useful for promoting a hand-built or QA-synthesized record through Queued -> COMPILED -> BUILD PASSED -> READY FOR DELIVERY. Surfaces validator-chain failures clearly.
- _Inputs:_ {buildRecordId, milestonePath: [{name, comment, customTag?, tagGithub?}]}
- _Outputs:_ {startedAt, endedAt, milestonesApplied: [{name, applied:bool, actionResults:[], error?}]}
- _Internal steps:_
  - For each milestone in path: POST /Build/BuildMilestone
  - On 400 (validator failure), stop and return the failure message in the corresponding slot
  - Aggregate all action chain responses (TriggerJob, Notify, SetRetainPermanentlyFlag)

**`radar_register_full_bom`** - Take a unified BOM spec and write all the constituent rows in the right order (init -> deps -> lock).
- _Inputs:_ {buildRecordId, scm: [{type, version, commit, branch, url, credential, lfsRepo?}], ecmDeps: [], orbitDeps: [], artifactoryDeps: [{instanceName, root, files: []}], lockWhenDone=true}
- _Outputs:_ {bomCreated:bool, scmRowsCreated:int, ecmRowsCreated, orbitRowsCreated, artifactoryRowsCreated, locked:bool, sourceCodeIds:[]}
- _Internal steps:_
  - POST /Bom/Bom if not already exists
  - POST /Bom/CodeExport for each SCM entry
  - POST /Bom/EcmDependency for each
  - POST /Bom/OrbitDependency for each
  - POST /Bom/ArtifactoryDependency for each
  - POST /Bom/LockBom if lockWhenDone

**`radar_upload_qa_results`** - Post a full QA result set for a build (test record + suites + cases + coverage + coverity + protex + verdir + qwietai) in one call, in the right order, with progress reporting. Matches what pipeline-common would post over many calls.
- _Inputs:_ {buildRecordId, tests?: TestRecordModel, coverage?: CodeCoverageModel, coverity?: CoverityModel, protex?: ProtexModel, verdir?: VerDirModel, qwietai?: QwietAiScanModel}
- _Outputs:_ Per-section status with returned IDs (testRecordId, scanId, etc.) and any 400 errors surfaced verbatim
- _Internal steps:_
  - POST /Test/TestRecord (returns TestRecordId)
  - POST /CodeCoverage/CodeCoverageResults
  - POST /Coverity/CoverityResults (handle 'already exists' as warning)
  - POST /Protex/ProtexResults
  - POST /VerDir/VerDirResults (handle 'already exists' as warning)
  - POST /QwietAi/Scan

**`radar_webhook_simulate`** - Simulate the unauthenticated webhook trigger -- useful for QA testing the unauth path without setting up a real GitHub webhook.
- _Inputs:_ {jobId, branch, payload: object (arbitrary, will be embedded as parameters.payload)}
- _Outputs:_ {jobUrl, orbitGUID, serverStatus}
- _Internal steps:_
  - POST /BuildSystemJob/WebhookJobTrigger with body = {jobId, branch, ...payload}, NO Authorization header
  - GET /BuildSystemJob/GetBuildSystemJobByJobId to verify the job before triggering

**`radar_node_av_lifecycle`** - Combined node-register + AV-flag flow that today is two calls
- _Inputs:_ {buildRecordId, nodeName, nodeLabel, jobGuid?, guestNodeLabel?, guestImage?, finalAvStatus='Successful'|'Positive'|'Failed'}
- _Outputs:_ {nodeId, avStatusSet}
- _Internal steps:_
  - POST /Build/Node -> nodeId
  - (work happens here in real life)
  - POST /Build/AVScanStatus with the nodeID-level update (radar.updateAvScanFlag) OR /Build/AvScanStatus build-level

**`radar_token_for_user`** - Hidden behind the IssueToken CLI today -- expose as a tool so QA can mint short-lived test tokens without running dotnet locally. Service-account flag controls expiry.
- _Inputs:_ {userId, username, uid, isServiceAccount=false}
- _Outputs:_ {token, expiresAt?}
- _Internal steps:_
  - Either: call IssueToken CLI server-side; OR call /Membership/AuthenticateService with a fixed bootstrap secret -- requires Radar admin to expose this

### From: Promotion / Milestones / Build Lifecycle Stages

**`radar_promote_build_with_preview`** - Safely promote a build with a dry-run preview of validators that will run, actions that will fire, and JobTriggerConfigs that will trigger downstream Jenkins jobs. Solves: 'I want to know what promoting this build to RTQA will actually DO before I commit.'
- _Inputs:_ { build_record_id: int, target_milestone_name: str, comment: str, tag_github?: bool, custom_tag?: str, dry_run?: bool = true }
- _Outputs:_ Dry-run: structured plan. Apply: BuildMilestoneRecordDto[] (full transition history including action outcomes)
- _Internal steps:_
  - GET /api/Build/BuildRecord?buildRecordId=...   — confirm build exists, capture current milestone
  - GET /api/Build/BuildMilestoneProgressions?buildRecordId=...   — confirm target is in allowed-next list, get associated MilestoneActionConfigs
  - GET /api/Build/BuildMilestone   — translate names to IDs and read PromotionState of target
  - GET /api/JobTriggerConfig/Triggers?productId=...   — find which downstream Jenkins jobs are bound to target milestone for this component
  - Compute which validators in Radar.MileStoneChangeValidation will run (priority <= target's PromotionState AND bom.BuildSystem matches tag list)
  - Read MilestoneActionConfigs visible at target PromotionState (each has its ClassInfo)
  - If dry_run: return plan { will_run_validators[], will_run_actions[], jenkins_jobs_to_trigger[{path, parameters_resolved_or_unknown}], retention_will_cascade_to_dependencies[] }
  - If dry_run=false: POST /api/Build/BuildMilestone with the model, return the resulting BuildMilestoneRecordDto[]

**`radar_get_promotion_state`** - Aggregate everything you'd want to know about a build's promotion state in one call: current milestone, full history with action outcomes, allowed next milestones, AV/whitelisting/cleanup gates, retention status, downstream JobTriggerConfigs, and any orbit-dependencies that would be affected by retention. Most callers cobble this together from 5+ endpoints.
- _Inputs:_ { build_record_id: int }
- _Outputs:_ { build: BuildRecordDto, current: {milestone, level, promotion_state}, history: BuildMilestoneRecordDto[], allowed_next: [{milestone, level, promotion_state, will_run_actions: MilestoneActionConfigDto[]}], gates: {av_scan, whitelisting, cleaned_up, retention}, downstream_jenkins_jobs: TriggerDto[], orbit_dependencies_for_retention: [{build_record_id, retain_permanently_already}] }
- _Internal steps:_
  - GET /api/Build/BuildRecord?buildRecordId=...
  - GET /api/Build/BuildMilestoneHistory?buildRecordId=...   — full audit trail
  - GET /api/Build/BuildMilestoneProgressions?buildRecordId=...   — allowed next
  - Inspect BuildRecord.AvScanStatus / WhitelistingStatus / CleanUpComplete / RetainPermanently
  - GET /api/JobTriggerConfig/Triggers?productId=...   — filter to this component
  - GET orbit-dependencies (Bom-side endpoint) for the build to show what would cascade
  - Return aggregated PromotionState DTO

**`radar_find_builds_at_milestone`** - Cross-search builds at or above a named milestone with filters validators commonly need — 'show me all builds for component X that reached BUILD PASSED in the last 24h that haven't crossed RTQA yet'. Currently requires chaining BuildMilestone lookup, BuildRecords filter, and history checks.
- _Inputs:_ { component_name?: str, product_name?: str, at_least_milestone?: str, not_yet_milestone?: str, minutes_since?: int, type?: 'Build'|'Package'|... = 'Build', limit?: int = 100 }
- _Outputs:_ BuildRecordWithComponentAndMilestoneDto[] filtered to query
- _Internal steps:_
  - GET /api/Build/BuildMilestone   — resolve milestone names to IDs and promotion states
  - Choose backend: minutes_since -> GET /api/Build/GetLatestPromotedBuilds OR GET /api/Build/BuildRecords with promotionState filter
  - If not_yet_milestone supplied: for each candidate, GET BuildMilestoneHistory and exclude those that ever crossed not_yet_milestone (or use the milestoneHistory query param on /BuildRecords)
  - Return enriched list

**`radar_audit_chain_config`** - Surface the live promotion-chain configuration as a readable plan: parse Radar.MileStoneChangeValidation + MileStoneChangeAction strings, intersect with MilestoneActionConfig table rows, and produce a 'this is what runs at each PromotionState threshold' table. Critical for QA to understand 'why didn't TriggerJob fire?' or 'why did Notify skip?'.
- _Inputs:_ { for_build_system?: str = 'orbit' }
- _Outputs:_ Structured chain audit. NOTE: this exposes a missing endpoint — MilestoneActionConfig has no CRUD controller; values are edited directly in DB.
- _Internal steps:_
  - Read Radar.MileStoneChangeValidation and MileStoneChangeAction (need a new exposed endpoint OR proxy via config service — currently inaccessible)
  - Parse priority/className/buildSystemTag
  - Query MilestoneActionConfig table (currently no controller — would need a new GET /api/Build/MilestoneActionConfigs endpoint)
  - Produce table: PromotionState threshold | Validators that fire | Actions that fire (from config string AND from MilestoneActionConfig.MinPromotionState gate)

**`radar_setup_downstream_trigger`** - Create a JobTriggerConfig binding a milestone to a Jenkins job, with parameter validation done upfront. Currently requires multiple round-trips and parameter discovery happens via separate endpoint that requires server status='ready'.
- _Inputs:_ { component_id: int, component_config_id: int, milestone_name: str, target_job_id: int, branch?: str, parameters: [{key, type: 'Literal'|'BuildReflection'|'ComponentReflection'|..., value_or_column_name: str}] }
- _Outputs:_ TriggerDto
- _Internal steps:_
  - GET /api/Build/BuildMilestone   — resolve milestone name -> id
  - GET /api/JobTriggerConfig/GetJobBranches?id=... (if multi-branch pipeline; verifies server ready)
  - GET /api/JobTriggerConfig/GetJobParameters?id=...   — validate caller's parameter list matches the job's accepted parameters
  - POST /api/JobTriggerConfig/JobTriggerConfig with assembled CreateTriggerModel

**`radar_replay_promotion_actions`** - Re-run failed/error actions from a previous milestone transition without changing the milestone state itself. **NOT currently supported by the API** — there is no endpoint to re-execute a single action. Surfacing this as a tool would force a new backend endpoint (or be implemented client-side by emulating the action via direct GET/POST equivalents: re-call /RetainBuildPermanently, manually re-trigger jenkins via a separate path, etc.)
- _Inputs:_ { build_milestones_record_id: int, action_names_to_retry: str[] }
- _Outputs:_ { retried: [{action, outcome}], unsupported: [{action, reason}] }
- _Internal steps:_
  - GET /api/Build/BuildMilestoneHistory   — find the record + its actions
  - Map each requested action_name to a workaround: SetRetainPermanentlyFlag -> POST /api/Build/RetainBuildPermanently; TriggerAvScan -> POST /api/Build/RescheduleAvScan; TriggerJob -> manually trigger via Jenkins-job MCP; TagGithub -> NO workaround (would need new endpoint); Notify -> NO direct workaround

### From: Test / Quality / Security results (Radar Backend)

**`radar_get_quality_dossier`** - ONE call that returns every quality/test/security data point Radar knows about for a single build — saves the MCP user from having to chain 8 separate per-controller GETs. This is THE killer composite for QA work: 'show me everything about build N'.
- _Inputs:_ { buildRecordId: int } OR { productName, componentName, componentVersion, buildNumber, branch }
- _Outputs:_ QualityDossier { build: BuildRecordDto, tests: TestRecordDto[], interop: InterOpTestRecordDto[], coverity: CoverityResultDto[] (with defects), coverage: CodeCoverageResultDto[], protex: ProtexResultDto[], qwiet: QwietAiScanDto[], verdir: VerdirResultDto[], avScan: { status, error, jobId, datVersion, artifacts: ScannedArtifactsDto, promotionStateWhenSubmitted }, rollup: HighLevelBuildReportDto }
- _Internal steps:_
  - 1. If named: resolve to buildRecordId via /api/Build/Get?... or GetBuildsForComponent
  - 2. Parallel-fan-out: GET /api/Test/TestResults, /api/InterOp/InterOpTestResults, /api/Coverity/CoverityResults, /api/CodeCoverage/CodeCoverageResults, /api/Protex/ProtexResults, /api/QwietAi/Scans, /api/VerDir/VerDirResults, /api/Artifacts/Artifacts
  - 3. Pull BuildRecord (for AvScanStatus/Error/JobId/DatVersion/OpenProjectDefects/BugTracking* columns)
  - 4. Also call /api/Build/HighLevelBuildReport for the canonical rollup view
  - 5. Merge into a single structured response

**`radar_compare_builds_quality`** - Diff the quality dossier between two builds — typical QA question: 'did our metrics regress between this build and the previous good build?'
- _Inputs:_ { buildRecordIdA: int, buildRecordIdB: int }
- _Outputs:_ QualityDiff with sections per surface, with new/resolved/changed buckets and a single 'regressed: bool' flag
- _Internal steps:_
  - Run radar_get_quality_dossier for each
  - Compute deltas: test pass/fail count delta, new Coverity defects (set diff on Cid), coverage % delta per CoverageType, new Protex license violations, new VerDir failures (by FilePath), AV scan status difference

**`radar_trigger_av_scan_and_wait`** - Orchestrate the full AV scan kickoff including the prereq registrations and poll until terminal state. Calling /RescheduleAvScan directly is a footgun because of preconditions; this tool walks the user through them.
- _Inputs:_ { buildRecordId: int, artifacts?: [{Path, Checksum}], pollIntervalSeconds?: int, timeoutSeconds?: int }
- _Outputs:_ { finalStatus, jobId, datVersion, error?, durationSeconds, scannedArtifactCount }
- _Internal steps:_
  - 1. Get BuildRecord; verify ArtifactoryUrl set (else error with hint: call /api/Build/ArtifactoryUrl first)
  - 2. Verify PromotionState >= 20; if not, fail with hint
  - 3. If artifacts provided AND current AvScanStatus is null, POST /api/Artifacts/Artifacts
  - 4. POST /api/Build/RescheduleAvScan
  - 5. Poll GET /api/Build/Get every N seconds, watching AvScanStatus
  - 6. Return when status in {Successful, Failed} or on timeout

**`radar_post_test_results_bulk`** - Submit a complete JUnit/NUnit/Cobertura test report in ONE call instead of the 3-step TestRecord/TestCaseResult/TestRecordResult dance. Today the MCP user would have to make 1 + N + 1 calls per suite.
- _Inputs:_ { buildRecordId, testType, platform, architecture, url?, suites: [{ name, totalCount, cases: [{ name, result }] }], overallResult }
- _Outputs:_ { testRecordId, suitesCreated, casesCreated }
- _Internal steps:_
  - 1. POST /api/Test/TestRecord with Suites + inline TestCases — single insert
  - 2. POST /api/Test/TestRecordResult for the overall result

**`radar_get_component_quality_trend`** - Pull V_HighLevelBuildReportsForComponent over N recent builds for a component to render a trend (open defects, coverity defects, coverage scans, test pass rate over time)
- _Inputs:_ { productName, componentName, lastN?: int = 50 }
- _Outputs:_ { component, points: [{ buildRecordId, buildNumber, created, milestone, openDefects, coverityDefects, verdirFailures, testResult, interopResult, coverageScans, protexScans, qwietAiScans }] }
- _Internal steps:_
  - 1. POST /api/Build/GetBuildsForComponent with sort=Created desc, page size = lastN
  - 2. The view already returns OpenDefects, CoverityDefects, VerdirFailures, CoverageScans, ProtexScans, TestResult, InteropResult, QwietAiScans per row — no further fan-out needed
  - 3. Return as a time-series array sorted oldest-first

**`radar_get_failed_tests_for_build`** - Drill down to ONLY the failed test cases across all TestRecords + InterOpTestRecords for a build — the 90% case for 'why did the build fail QA'
- _Inputs:_ { buildRecordId }
- _Outputs:_ { failedFunctional: [{testRecordId, suiteName, caseName, platform, architecture, url}], failedInterop: [{testRecordId, suiteName, passed, failed, url}] }
- _Internal steps:_
  - 1. GET /api/Test/TestResults?buildRecordId=N — filter testRecords/suites/cases where Result.ToLower()=='failed'
  - 2. GET /api/InterOp/InterOpTestResults?buildRecordId=N — filter suites where Result=='failed'
  - 3. Merge into a flat list

**`radar_get_security_posture_for_build`** - Combine Coverity + Qwiet + Protex + AV into a single security snapshot. Today these are 4 separate endpoints with very different shapes; QA wants one verdict.
- _Inputs:_ { buildRecordId }
- _Outputs:_ { buildRecordId, coverity: { resultsByTarget, outstandingDefects, severityCounts, newDefects }, qwiet: { scanCount, links[] }, protex: { licenseViolations, pendingReview, totalLicenses, repoScanned }, av: { status, error, datVersion, scanJobId, jobName? } }
- _Internal steps:_
  - 1. /api/Coverity/CoverityResults (outstanding defects + severity histogram from DefectsList)
  - 2. /api/QwietAi/Scans (presence-only — we don't have findings, so just count + link out)
  - 3. /api/Protex/ProtexResults (LicenseViolations + PendingReview)
  - 4. BuildRecord.AvScanStatus + AvScanError

### From: Permissions & Authorization Resolution

**`radar_can_user_perform`** - Single MCP tool that answers 'will user X be allowed to call endpoint Y (optionally on product Z)?' WITHOUT actually making the call. Critical for the MCP to give clean dry-run feedback before triggering expensive operations.
- _Inputs:_ { username (or current via JWT introspect), permission (e.g. 'buildcontroller/buildmilestone' OR controller+action separately), productId? }
- _Outputs:_ { allowed: bool, reason: string, viaPath: 'ROOT' | 'global:<groupName>' | 'product:<groupName>:<productId>' }
- _Internal steps:_
  - GET /Membership/LoggedInUserPermissions (for current user) OR resolve user -> userId then call equivalent for other user (no current API for that — would need backend addition; alternatively read /Membership/Group?name=ROOT and /Membership/Permissions catalog).
  - If isRoot -> allow.
  - If permission in global[] -> allow.
  - Else if productId provided: find any productGroups[i].permissions contains permission AND productGroups[i].productIds contains productId -> allow.
  - Else -> deny + reason 'not in any group with this permission' OR 'not bound to product N via a group holding this permission'.

**`radar_get_endpoint_permission`** - Resolve a HTTP method + URL path to its permission string and any [ProductAction] / [AllowEveryone] metadata. So the MCP can tell the user 'this call needs buildcontroller/create perm; will resolve productId from request.productId via ProductAction(ProductIdInModel)'.
- _Inputs:_ { method, path } e.g. {POST, '/api/Build/BuildRecord'}
- _Outputs:_ { permission: 'buildcontroller/buildrecord', allowsEveryone: false, productActionType: 'ProductIdInModel', productActionVar: 'productId', notes: 'POST only — GETs not gated' }
- _Internal steps:_
  - GET /Membership/Permissions (returns full reflection-discovered catalog).
  - Normalize path -> controller name -> match against catalog.
  - STATIC: bundle a metadata map (built at MCP-server startup by reading the OpenAPI spec at /swagger or the published api.json) that records, per endpoint, whether it has [AllowEveryone] / [ProductAction(type, varName)]. This map can be regenerated at deploy time; not available from the live API as a single call.

**`radar_grant_user_product_access`** - End-to-end onboarding of a user to a product as either PRODUCT ADMIN or PRODUCT WRITE. Today the UI requires 2-3 calls.
- _Inputs:_ { productId, userId (or username), role: 'PRODUCT ADMIN' | 'PRODUCT WRITE' }
- _Outputs:_ { success, userId, productId, group: { id, name }, jenkinsRoleAdded: bool }
- _Internal steps:_
  - GET /Membership/Users -> resolve username to userId if needed.
  - GET /Membership/ProductGroup or /Membership/Groups -> resolve role name to groupId.
  - POST /Membership/AddUsersToProduct { userIds:[N], productId } — REQUIRES product server status='ready' or 400; also calls Jenkins to add 'product_user' role (so jenkins must be reachable).
  - POST /Membership/UpdateProductGroupUser { userId, productId, groupId } — only needed if the default group from AddUsersToProduct isn't the desired role.
  - GET /Membership/UsersInProduct?productId=N -> verify result.

**`radar_audit_user_access`** - 'What can user X do today?' — one tool that aggregates global + per-product permissions.
- _Inputs:_ { username }
- _Outputs:_ { isRoot, globalGroups: [{name, permissions}], productAccess: [{productId, productName, role, permissions}] }
- _Internal steps:_
  - GET /Membership/Users -> find userId.
  - GAP: there is NO endpoint to call /LoggedInUserPermissions for another user. ROOT users would need a new backend endpoint OR the MCP must enumerate via /Group + /ProductGroup membership scan. For now: GET /Membership/Groups, then for each Group GET /Membership/Group?groupId=N and check users[] for the target; same for /ProductGroup. Inefficient but possible.
  - Aggregate into a permission map.

**`radar_audit_product_access`** - 'Who has access to product X and at what level?' — inverse of the above. Already covered by one API call but worth wrapping with name resolution.
- _Inputs:_ { productId | productName }
- _Outputs:_ { productId, productName, users: [{id, name, email, role, source: 'product' | 'ROOT'}], adminCount, writeCount }
- _Internal steps:_
  - Resolve productName -> productId if needed (GET /Product/Get).
  - GET /Membership/UsersInProduct?productId=N.
  - (Optionally) augment with ROOT users by walking GET /Membership/Group?name=ROOT — they implicitly have access to every product.

**`radar_safe_permission_grant`** - Add a new permission string to a Group/ProductGroup AFTER validating it actually exists in the catalog (prevents typos that silently allow nothing).
- _Inputs:_ { groupId, isProductGroup: bool, permissions: string[] }
- _Outputs:_ { added: string[], rejected: { perm, reason, suggestions: string[] }[] }
- _Internal steps:_
  - GET /Membership/Permissions -> validate every requested perm string exists in the reflection catalog.
  - If any unknown: reject with list of invalid + suggest near-matches.
  - POST /Membership/AddPermissionsToGroup (or AddPermissionsToProductGroup).
  - GET /Membership/Group?groupId to confirm.

**`radar_create_role`** - Create a new ProductGroup template with an initial permission set in one shot. Today: POST /ProductGroup then POST /AddPermissionsToProductGroup separately.
- _Inputs:_ { name, permissions: string[] }
- _Outputs:_ { groupId, name, permissions }
- _Internal steps:_
  - Validate perms via /Permissions catalog.
  - POST /Membership/ProductGroup { name } -> get id.
  - POST /Membership/AddPermissionsToProductGroup { groupId, permissions }.
  - Return composite.

**`radar_explain_403`** - When an MCP-driven call returns 403, return WHY in plain English: which permission was needed, did the user have it globally, do they have it via any ProductGroup but not for this product, etc. Differentiate from 400 'product not found' which the ProductAction filter also returns with a distinct shape.
- _Inputs:_ { method, path, body (to extract productId via the same ProductAction logic), responseStatus, responseBody }
- _Outputs:_ { explanation, suggestedFix: { method, path, body } | null }
- _Internal steps:_
  - Resolve permission string from endpoint metadata (composite #2 above).
  - Call radar_can_user_perform with productId from body.
  - Compose human-readable: 'Needed buildcontroller/buildmilestone for product 42. You are not in ROOT. You have this permission via PRODUCT ADMIN group, but not for product 42 — only for products [17, 23]. Either add you to product 42 (POST /Membership/AddUsersToProduct) or grant ROOT (only DBA).'

### From: Server lifecycle (provisioning, configure, reboot, destroy, blue/green standby, script execution)

**`radar_server_safe_provision`** - Wrap /Provisioning/Provision with the precondition checks the UI does silently: pull templates, validate template+version+VMSize, warn the user if an existing Active server will be destroyed (with build-cancellation impact), and either fail fast or proceed. Avoids the easy mistake of triggering Destroy-by-side-effect.
- _Inputs:_ productId, templateName, templateVersion?, vmSize?, active=true, confirmDestroy=false
- _Outputs:_ Final ServerDto with status, the destroyed-builds count if any, and a log tail.
- _Internal steps:_
  - GET /api/Provisioning/Templates -> validate name+version (resolve 'latest' to highest Released[] entry if version omitted)
  - GET /api/Product/{id} -> read MaxVmsize, default vmSize to MaxVmsize if omitted
  - GET /api/Product/Server?productId -> if exists and active=true: count its in-flight builds (Build/RunningForProduct) and surface that count back; refuse unless confirmDestroy=true
  - POST /api/Provisioning/Provision
  - Poll GET /api/Provisioning/Server?serverId every N seconds until Status in (Ready, Error) or timeout

**`radar_server_blue_green_promote`** - Make the implicit promote-standby flow first-class. Single safe operation: 'promote the standby server for product X', with explicit verification that exactly one Standby exists and one Active exists.
- _Inputs:_ productId
- _Outputs:_ Promotion result with both old and new server IDs and timing.
- _Internal steps:_
  - GET /api/Product/Servers (filter to productId locally — there is no productId-scoped /Servers endpoint)
  - Verify shape: exactly one Active=true (status=Ready) and exactly one Active=false (status=Standby). Refuse otherwise.
  - Call POST /api/Provisioning/Reconfigure with the Standby's ServerId — this triggers Activate internally (destroys the old active, flips standby to active, sends configure)
  - Poll GET /api/Provisioning/Server?serverId of the new active until status==Ready
  - Return summary: oldActiveServerId destroyed, newActiveServerId promoted, time-to-ready

**`radar_server_wait_for_status`** - First-class poll utility every other workflow needs. The state machine has 7 statuses and most operations are async via RabbitMQ — knowing how to wait for Ready/Standby/Error is fundamental.
- _Inputs:_ serverId, targetStatuses (default [Ready, Error]), timeoutSec=600, pollSec=10
- _Outputs:_ Final ServerDto + true/false reached-target.
- _Internal steps:_
  - Loop GET /api/Provisioning/Server?serverId until Status in targetStatuses or timeout
  - On each poll, optionally tail ServerLogging (already returned in ServerDto.Logs)

**`radar_server_full_picture`** - One call that returns everything a QA engineer needs to triage a Jenkins-server issue: server, status, recent logs, raw Jenkins URL, active builds count, template+version, the corresponding Product, and a delta vs orbit-provisioner inventory (via GetActiveVMs).
- _Inputs:_ productIdOrShortName
- _Outputs:_ { server, recentLogs, jenkinsUrl, activeBuildCount, inProvisionerActiveSet: bool }
- _Internal steps:_
  - Resolve product via /Product/GetByShortName or /Product/{id}
  - GET /api/Product/Server?productId
  - GET /api/Provisioning/GetActiveVMs -> note if this VmName is in the list
  - GET /api/Build/RunningForProduct (or equivalent) for in-flight build counts
  - ServerDto.Logs already included — sort + tail 20

**`radar_server_safe_destroy`** - Make the destructive Destroy require a two-step confirmation: first dry-run returns 'these N builds will be cancelled, these K NPS leases will be freed, this Jenkins folder will go quiet'. Second call with confirmToken actually destroys.
- _Inputs:_ serverId, confirmToken?
- _Outputs:_ preview-only response OR final destruction summary.
- _Internal steps:_
  - GET /api/Provisioning/Server?serverId
  - If !confirmToken: gather BuildService.CancelAllBuildsForProduct preview (running builds count) + Jenkins build queue depth via /Server/RunScript with a stored 'getQueueDepth' script, return preview + signed confirmToken
  - If confirmToken matches: POST /api/Provisioning/Destroy with ActionByServerId, poll until row is 404 (i.e. deletion landed) or timeout

**`radar_drift_check`** - Fill the missing reconciliation gap. Compare Radar's Servers table (via /Product/Servers) against GET /api/Provisioning/GetActiveVMs (Radar's own list) AND optionally against the provisioner's view (/image/all is templates; would need a new endpoint or out-of-band gcloud query) to surface orphan VMs and ghost rows.
- _Inputs:_ (none)
- _Outputs:_ { orphans, ghosts, stuckTransitions[] }
- _Internal steps:_
  - GET /api/Product/Servers -> set of (ServerId, ProductShortName, VmName, Status, Active)
  - GET /api/Provisioning/GetActiveVMs -> set of VmNames Radar thinks are Active
  - Cross-check: for each Server with Active=true, does VmName appear in GetActiveVMs?
  - Flag servers in non-terminal status older than threshold (Configuring > 30 min, Restarting > 10 min, Terminating > 5 min)

**`radar_script_safe_invoke`** - Wrap /Server/RunScript with validation and a small allow-list. Today, any caller with [Authorize] can run any stored script against any product's Jenkins master — but the script library itself is the policy. Surface the catalog, validate params, and run with structured output parsing.
- _Inputs:_ productId, scriptName, parameters
- _Outputs:_ Typed response or structured error.
- _Internal steps:_
  - GET /api/Server/GetScripts -> validate scriptName + match required params
  - GET /api/Product/Server?productId -> verify status==Ready
  - POST /api/Server/RunScript
  - Parse JenkinsResponse: if .error present, surface as failure

### From: BuildSystem / ComponentConfig catalog (configuration plane)

**`radar_provision_jenkins_job`** - One-shot 'create a fully wired Jenkins job for ComponentConfig X pointing at repo Y' — hides the multi-step orchestration the UI does
- _Inputs:_ product (name or id), component (config name or id), jobName, type ('pipeline'|'mb pipeline'), scmProvider ('git'|'github'), repoOwner, repoName, scmIncludes (default '*'), scmExcludes?, scmDiscovery ('branches'|'tags'|'both', default 'branches'), scmScriptPath (default 'Jenkinsfile'), branchBuildStrategy?, noScmTriggerBranch?, prSettings { buildOriginHead, buildOriginMerge, buildForkHead, buildForkMerge, buildForkTrust? }, githubInstanceName (default 'trellix'), active=true
- _Outputs:_ JenkinsUrlDto + the resolved ids the caller used (so the next call can be 'add a trigger to job Z')
- _Internal steps:_
  - GET /api/GithubInstance/GetAll -> resolve githubInstanceName -> GithubInstanceId
  - GET /api/Product/* + /api/Component/GetComponentConfigsByProductId -> resolve component -> ComponentConfigId
  - GET /api/Server/GetServerByProduct (or implicit GetServerStatus inside Create) — if status != 'ready', wait/error
  - POST /api/BuildSystemJob/Create with the composed CreateJobModel
  - Returns JenkinsUrlDto with the freshly-created jobs Jenkins URL + DB id

**`radar_describe_job_full`** - Single hydrated view a QA engineer needs to triage a job: JobDto + linked GithubInstance + every JobTriggerConfig that has this job as target + every BuildMilestone that fires those triggers, plus a live branches+parameters snapshot
- _Inputs:_ jobId (or product+component+jobName triple)
- _Outputs:_ { job, githubInstance, triggers[], liveBranches[], liveParameters[] }
- _Internal steps:_
  - GET /api/BuildSystemJob/GetBuildSystemJobByJobId -> JobDto (includes GithubInstance)
  - GET /api/JobTriggerConfig/JobTriggerConfig?productId=<JobDto.ProductId> then filter where TargetJobId == jobId — there is no endpoint to query triggers by-target-job, so this filtering happens client-side
  - (if Type=='mb pipeline') GET /api/JobTriggerConfig/GetJobBranches?id=<jobId>
  - GET /api/JobTriggerConfig/GetJobParameters?id=<jobId>&branch=<first|provided>
  - Optionally enrich each trigger with the source milestone name from BuildMilestone catalog

**`radar_list_jobs_for_release`** - For a release-validation run, give me every job under a product (or set of products) with computed Jenkins URLs and links to trigger configs — single call instead of N+1 per component
- _Inputs:_ productIds[] OR productNames[]
- _Outputs:_ [{ product, components: [{ config, jobs: [{ job, triggers[] }] }] }]
- _Internal steps:_
  - Per product: GET /api/BuildSystemJob/GetBuildSystemJobsByProductId -> JobDto[]
  - Per product: GET /api/JobTriggerConfig/JobTriggerConfig?productId -> TriggerDto[]
  - Join in-memory: attach triggers[] to each job by TargetJobId
  - (optional) include only jobs whose ComponentConfigShortName matches a provided glob

**`radar_clone_job`** - Duplicate an existing BuildSystemJob to a new component or new name — common 'copy and tweak' QA pattern that today requires manually re-reading every field
- _Inputs:_ sourceJobId, targetComponentConfigId, newName, fieldOverrides? (partial CreateJobModel)
- _Outputs:_ new JenkinsUrlDto + ids of any cloned triggers
- _Internal steps:_
  - GET /api/BuildSystemJob/GetBuildSystemJobByJobId -> source JobDto
  - Compose CreateJobModel by copying every field then applying overrides + new component/name
  - POST /api/BuildSystemJob/Create
  - (optional) For each JobTriggerConfig whose TargetJobId == sourceJobId, POST /api/JobTriggerConfig/JobTriggerConfig with TargetJobId switched to the new id

**`radar_trigger_with_resolved_params`** - Trigger a build by job id but auto-resolve any parameters the user did not provide by reading the LATEST BuildRecord for the source component (matching the most common 'just run it like last time' use case)
- _Inputs:_ jobId, branch?, overrides? (dict), sourceComponentId? (for reflection defaults)
- _Outputs:_ TriggerBuildDto { JobUrl, orbitGUID } + the final parameter map used
- _Internal steps:_
  - GET /api/BuildSystemJob/GetBuildSystemJobByJobId -> Type, ProductId, ProductShortName
  - GET /api/JobTriggerConfig/GetJobParameters?id&branch -> the canonical parameter list with default values
  - (if sourceComponentId) GET /api/Build/GetLatestBuildRecord for that component -> use its fields to fill BuildReflection-style params
  - Merge overrides on top
  - POST /api/BuildSystemJob/Trigger

**`radar_resolve_external_project`** - Given an external build-system project key (e.g. an EBA project name), return Radar (product, components[], jobs[]) for it — saves callers from chaining BuildSystemMappings + Product + ComponentConfig + BuildSystemJob
- _Inputs:_ externalValue, buildSystemName ('Jenkins' | 'EBA' | ...)
- _Outputs:_ { product, componentConfig, jobs[] }
- _Internal steps:_
  - GET /api/BuildSystemMappings/GetBuildSystemMapping?value&buildSystemName -> { ProductName, ComponentName }
  - GET /api/Product/* + /api/Component/GetComponentConfigsByProductId -> resolve to ids
  - GET /api/BuildSystemJob/GetBuildSystemJobs?product&component -> jobs for that pair

**`radar_search_jobs`** - Cross-product search by repo coordinates (owner+name+branch glob) — the API does not natively support this; the MCP fans out the per-product listings client-side and filters
- _Inputs:_ repoOwner?, repoName?, scmIncludesContains?, githubInstanceName?, activeOnly=true
- _Outputs:_ flat JobDto[] across products
- _Internal steps:_
  - GET /api/Product/* (all visible)
  - For each product: GET /api/BuildSystemJob/GetBuildSystemJobsByProductId
  - Client-side filter on RepoOwner / RepoName / ScmIncludes contains / GithubInstance.Name / Active

**`radar_describe_component_full`** - Aggregate ComponentConfig + its versions (Components) + its jobs + its triggers + its whitelist exclusions in ONE call
- _Inputs:_ productName + componentShortName OR componentConfigId
- _Outputs:_ { config (incl WhitelistingPromotionState, WhitelistingExclusions, Active), versions[], jobs[], triggers[] }
- _Internal steps:_
  - GET /api/Component/GetComponentConfigsByProductId (find config) — or resolve directly by id
  - GET /api/Component/GetComponentsByConfigId (versions)
  - GET /api/BuildSystemJob/GetBuildSystemJobsByConfigId
  - GET /api/JobTriggerConfig/JobTriggerConfig?productId -> filter where SourceConfigId == configId

### From: Notifications, Webhooks, Events

**`radar_subscribe_to_build_events`** - The headline 'long-poll for build status changes' tool. Polls BuildMilestoneHistory + Logs + ConsoleLog for one BuildRecord and emits a stream of typed events until milestone reaches a terminal state (or N minutes elapse). This is the right primitive given Radar has no SignalR/SSE.
- _Inputs:_ buildRecordId (int), poll_interval_seconds (default 10), terminal_milestones (list of milestone names — defaults to {RTW, Failed, Cancelled}), include_console (bool, default false), max_wait_seconds
- _Outputs:_ Stream of {type: 'milestone'|'log'|'console'|'terminal', timestamp, ...payload}
- _Internal steps:_
  - GET /api/Build/BuildRecord (resolve initial milestone)
  - Loop: GET /api/Build/BuildMilestoneHistory?buildRecordId=X — diff against last seen, emit MilestoneChangedEvent { previous, new, username, comment, actions: [{name, type, message}] }
  - Loop: GET /api/Build/Logs?buildRecordId=X — diff against last seen Id, emit BuildLogEvent { type, level, stage, service, message }
  - If include_console: GET /api/Build/ConsoleLog?buildRecordId=X&start=<lastByteOffset> — emit ConsoleLogChunkEvent (text)
  - Exit when newest milestone ∈ terminal_milestones OR max_wait_seconds elapsed

**`radar_subscribe_to_server_provisioning`** - Same pattern as above but for a Server. Polls server status until 'ready'/'Error'. Without this, callers have to roll their own loop after POST /Provisioning/Provision because the provisioner callback path doesn't notify Radar's API consumers — it only updates a DB row.
- _Inputs:_ serverId (int), poll_interval_seconds (default 15), terminal_statuses (default {ready, Error, Destroyed}), max_wait_seconds
- _Outputs:_ Stream of {timestamp, status, vmName, ip?}; final {type:'terminal', status}
- _Internal steps:_
  - GET /api/Provisioning/Server?serverId=X every interval
  - Diff Server.Status; on change emit ProvisioningStatusEvent
  - Exit on terminal status

**`radar_setup_full_notification`** - Today setting up a notification is a 3-call dance with NO list-notifications endpoint. This composite lets a user say 'subscribe DL X to Milestone Change events for product Y' in one shot. It also surfaces what notification names actually exist by introspecting GetSubscriptions output.
- _Inputs:_ product_short_name (string), notification_name (string, e.g. 'Milestone Change'), email (string, validated against trellix.com/mcafee.com)
- _Outputs:_ { subscribed: true, productId, notificationId, notificationName, email } OR { error, available_notifications: [...] }
- _Internal steps:_
  - POST /api/Product/GetIdByShortName -> productId
  - GET /api/Notification/Subscriptions?productId=X -> find row where Name matches notification_name to get notificationId; if no match, return list of valid names
  - POST /api/Notification/Subscription { productId, notificationId, email }
  - Return the resulting SubscriptionDto

**`radar_trigger_job_and_track`** - Combines the 'find the job', 'check server is ready', 'POST trigger', and 'subscribe to the resulting build' steps. This is the QA-engineer happy path. Right now they have to call 3 separate endpoints and then either poll or click into the UI.
- _Inputs:_ product_short_name, component_name, job_name, branch, parameters (dict), wait_for_completion (bool), terminal_milestones
- _Outputs:_ { jenkinsUrl, orbitGuid, buildRecordId?, finalMilestone?, actionResults? }
- _Internal steps:_
  - GET /api/BuildSystemJob/GetBuildSystemJobIdByName?productName=&componentName=&jobName= -> jobId
  - GET /api/Provisioning/Server (via product->serverId) — verify status='ready'
  - POST /api/BuildSystemJob/Trigger { Id: jobId, Branch, Parameters } -> orbitGuid + jenkinsUrl
  - Poll the jenkinsUrl OR poll /api/Build/GetBuildsForComponentVersion until BuildRecord with matching orbitGUID appears
  - If wait_for_completion: hand off to radar_subscribe_to_build_events

**`radar_replay_milestone_actions`** - Given a BuildRecord, show the full execution audit of all milestone-triggered side effects (Notify, TriggerJob, TagGithub, TriggerAvScan, SetRetainPermanentlyFlag) with Info/Warning/Error per action. Useful for 'why didn't the downstream job fire?' debugging — currently buried inside BuildMilestoneHistory's nested Actions array.
- _Inputs:_ buildRecordId (int), filter_types (default {Error, Warning})
- _Outputs:_ [{milestone, actionName, type, message, timestamp, correlatedBuildLogs: [...]}]
- _Internal steps:_
  - GET /api/Build/BuildMilestoneHistory?buildRecordId=X
  - Flatten record.Actions across all milestones, attach milestone context
  - Filter by Type
  - For each Error/Warning row, attempt to correlate with a BuildLog entry within +/- 5s of Timestamp for added context

**`radar_send_webhook_trigger`** - First-class wrapper around the unauthenticated POST /api/BuildSystemJob/WebhookJobTrigger so test scenarios can be replayed without juggling auth. Important: caller must explicitly opt in to 'unauthenticated' mode — surface that as a prominent warning.
- _Inputs:_ jobId (int), branch (string), parameters (dict), payload (raw body string, optional)
- _Outputs:_ { jenkinsUrl, orbitGuid }
- _Internal steps:_
  - Build query string with jobId, branch, parameters
  - POST raw body (or empty) to /api/BuildSystemJob/WebhookJobTrigger with NO Authorization header
  - Return { url, orbitGuid }

**`radar_audit_notification_health`** - Sanity-check notification wiring for a product: lists all Notification rows, shows which are subscribed (with current Email), warns on names referenced in code but missing from DB (e.g. if 'Trigger Job Failure' Notification row is missing the milestone chain silently no-ops on errors). Right now an operator has no way to discover this except by reading source.
- _Inputs:_ product_id (or product_short_name)
- _Outputs:_ { catalog: [{name, subscribed, email}], missing_from_db: [...names], invalid_emails: [...] }
- _Internal steps:_
  - GET /api/Notification/Subscriptions?productId=X — read catalog
  - Cross-reference against the hard-coded list of names emitted by the codebase: ['Milestone Change', 'Trigger Job Failure', 'Component Name Change', 'Product Name Change', 'Docker Config Change', 'Docker Config Deleted', 'Delete job trigger config']
  - Flag any code-referenced name not present in DB
  - Flag any subscribed Email whose domain is not in Smtp.ValidEmailDomains (would currently still send, since validation only runs on subscribe)

### From: Miscellaneous Controllers + Dependent-Chain Composite Tools

**`radar_resolve_build_from_jenkins_url`** - Single MCP call: Jenkins URL -> full BuildRecordDto (+ associated Job, Server, Component, Product). Solves the n+1 lookup that EVERY 'why did this Jenkins build fail?' workflow starts with.
- _Inputs:_ {jenkinsUrl: string}
- _Outputs:_ {Product, Component, BuildSystemJob, Server, BuildRecord, normalized:{productId,componentConfigId,jobId,buildRecordId}}
- _Internal steps:_
  - Parse URL into (root,product,component,job,branch,buildNo)
  - Product/GetProductByShortName
  - BuildSystemJob/GetBuildSystemJobIdByName
  - Build/BuildRecord lookup with fallback to Build/GetBuildByGuid

**`radar_find_builds_containing_commit`** - Given a commit SHA (or PR# resolved externally), enumerate every BuildRecord (direct + transitive via OrbitDependency) that shipped that commit. The 'blame radius' tool.
- _Inputs:_ {commitSha: string, products?: string[], sinceDate?: string, maxTransitiveDepth?: int=3}
- _Outputs:_ [{buildRecordId, product, component, version, buildNumber, milestone, matchType:'direct|transitive', depth}]
- _Internal steps:_
  - Product/GetAllProducts (cached)
  - for each product, GetBuildsForComponent with date filter
  - for each candidate BR, Bom/ExternalBom -> match SourceCode.ScmCommit
  - Bom/BuildDependencyGraph?depth=N to walk OrbitDependencies

**`radar_onboard_product_component_job`** - Idempotent provisioning: create Product (if missing) + provision Server (if missing) + create ComponentConfig (if missing) + create BuildSystemJob (if missing). Waits for server-ready with timeout.
- _Inputs:_ {productShortName, productLongName, componentShortName, componentLongName, jobName, jobType:'pipeline'|'mb pipeline', scmProvider, repoOwner, repoName, scmScriptPath, githubInstanceDomain, vmTemplate?:'OrbitJenkins', vmSize?:'small'}
- _Outputs:_ {productId, serverId, componentConfigId, buildSystemJobId, jenkinsUrl}
- _Internal steps:_
  - Validation/* checks
  - Product/Create or Product/GetProductByShortName
  - Provisioning/Provision if Server missing; poll until 'ready'
  - Component/CreateConfig
  - GithubInstance/GetAll -> match by domain
  - BuildSystemJob/Create

**`radar_trigger_and_wait`** - Trigger a build and BLOCK until it reaches a terminal milestone (or timeout). Returns BuildRecord plus full results bundle (BOM + tests + scans + console tail).
- _Inputs:_ {buildSystemJobId, branch?, parameters?, waitForMilestone?:'BUILD PASSED'|'RTQA'|'BUILD FAILED', timeoutSec?:3600, consoleTailKb?:64}
- _Outputs:_ {buildRecord, milestoneHistory, bom, dependencies, results:{test,interop,coverage,coverity,qwiet,verdir,protex}, consoleTail, status}
- _Internal steps:_
  - BuildSystemJob/Trigger -> orbitGUID
  - poll Build/GetBuildByGuid until BuildRecord appears
  - poll Build/BuildMilestoneHistory until terminal
  - Build/ConsoleLog (tail)
  - Bom/Bom + Bom/BuildDependencyTable
  - Test|InterOp|CodeCoverage|Coverity|QwietAi|VerDir|Protex results in parallel

**`radar_promote_build`** - Promote a build through gated milestones with auto-lock-BOM + tag-github + downstream notifications. Returns the new milestone history.
- _Inputs:_ {buildRecordId, targetMilestone, comment, autoLockBom?:true, tagGithub?:false, customTag?, force?:false}
- _Outputs:_ {previousMilestone, newMilestone, milestoneHistory, actionsTaken[], notificationsFired[]}
- _Internal steps:_
  - Build/BuildMilestoneProgressions verify target is allowed
  - Bom/LockBom if not locked AND autoLockBom
  - Build/BuildMilestone POST
  - Build/BuildMilestoneHistory return

**`radar_get_rtqa_readiness`** - Single-call 'is this build ready for RTQA?' verdict with structured blockers. The killer review tool for QA.
- _Inputs:_ {buildRecordId, requiredCoveragePct?:80, allowOpenCoverity?:false}
- _Outputs:_ {ready:bool, score, blockers:[{check,reason}], warnings:[], details}
- _Internal steps:_
  - Build/BuildRecord
  - Build/HighLevelBuildReport
  - Bom/Bom check exists+locked
  - Test+InterOp results
  - CodeCoverage threshold check
  - Coverity+QwietAi+VerDir+Protex
  - Build/BuildMilestoneProgressions includes 'RTQA'?
  - Artifacts/Artifacts present + AV-clean

**`radar_get_full_build_picture`** - Aggregate every Radar fact about a single BuildRecord in one MCP call. The 'tell me everything' debugger tool.
- _Inputs:_ {buildRecordId}
- _Outputs:_ {buildRecord, parameters, milestones, bom, dependencies, codeExports, artifacts, allScans, allTests}
- _Internal steps:_
  - Build/BuildRecord
  - Build/GetParameters
  - Build/BuildMilestoneHistory
  - Bom/Bom + Bom/BuildDependencyTable + Bom/ExternalBom + Bom/ArtifactoryDependencies
  - Artifacts/Artifacts
  - Test/TestResults + InterOp/InterOpTestResults
  - CodeCoverage|Coverity|QwietAi|VerDir|Protex results

**`radar_fleet_run_script`** - Whitelisted Groovy script across the entire (filtered) Jenkins fleet with per-product success/failure bucketing.
- _Inputs:_ {scriptName, parameters?, productFilter?:'all'|'ready'|productIds[]}
- _Outputs:_ {succeeded:[{productId,output}], failed:[{productId,error}], skipped:[{productId,reason}]}
- _Internal steps:_
  - Server/GetScripts validate
  - Product/Servers list + filter to ready
  - Server/BulkRunScript
  - Aggregate ConcurrentBag<JenkinsResponse> into {succeeded:[], failed:[{productId,error}]}

**`radar_ingest_external_build`** - External CI one-shot: BuildSystemMapping lookup + Build/Create + verify. The single entrypoint for non-Jenkins builders.
- _Inputs:_ {buildSystemName, projectName, buildNumber, componentVersion, type, milestones[], artifacts[], boms[], buildResult}
- _Outputs:_ {buildRecordId, buildNumber, packageNumber, mappedProduct, mappedComponent}
- _Internal steps:_
  - BuildSystemMappings/GetBuildSystemMapping
  - Build/Create with mapped product/component
  - verify Build/BuildRecord by returned id

**`radar_rename_product_safely`** - Coordinated product rename: validates server state, warns user, performs rename, polls until Jenkins reconfigure completes.
- _Inputs:_ {productId, newShortName, newLongName, timeoutSec?:900}
- _Outputs:_ {productId, oldShortName, newShortName, jenkinsFolderRenamed:bool, serverStatus}
- _Internal steps:_
  - Product/Server status check
  - Product/Update with User_warned:true
  - poll Provisioning/Server until back to 'ready'

**`radar_setup_trigger_chain`** - Create a multi-edge cascading trigger graph in one call (Build -> QA -> Release). Validates each edge.
- _Inputs:_ {edges:[{sourceJobId, targetJobId, targetBranch?, parameters?, name}]}
- _Outputs:_ [{triggerConfigId, edge}], any failures
- _Internal steps:_
  - JobTriggerConfig/JobTriggerParameterConfigs
  - for each edge: GetJobParameters validate; JobTriggerConfig POST
  - rollback on failure

**`radar_add_user_to_product`** - LDAP user(s) -> Radar+Jenkins permission sync with admin-preservation guard.
- _Inputs:_ {productId, usernames:[], productGroupName?}
- _Outputs:_ {added:[], skipped:[{username,reason}], jenkinsSynced:bool}
- _Internal steps:_
  - Membership/Users resolve usernames->userIds
  - Provisioning/Server status check
  - Membership/AddUsersToProduct (syncs to Jenkins under the hood)
  - optional Membership/UpdateProductGroupUser to set group

**`radar_whoami_and_capabilities`** - MCP-boot self-check: authenticate, list permissions, list addressable products. Cache for the session.
- _Inputs:_ {token?}  // falls back to env RADAR_TOKEN
- _Outputs:_ {user, isRoot, globalPerms[], productAccess:[{productId,name,perms[]}], tokenExpiry}
- _Internal steps:_
  - Membership/RefreshToken or AuthenticateService
  - User/GetUsername+GetId
  - Membership/LoggedInUserPermissions
  - Membership/Permissions universe
  - Product/GetAllProducts filtered by permissions

**`radar_locate_taxonomy`** - Fuzzy taxonomy resolver: accepts any of (productShortName | productId | productLongName | componentName+version | jenkinsUrl | buildRecordId | guid) and normalizes to the full (product, component, version) 3-tuple. Avoids Claude having to learn which of the 7 Query endpoints to call.
- _Inputs:_ {any: string}  // sniffed
- _Outputs:_ {productId, productShortName, productLongName, componentId?, componentShortName?, componentVersion?, buildRecordId?, source}
- _Internal steps:_
  - sniff input shape (URL? int? string?)
  - fallback chain: Query/ProductID -> Query/ComponentID -> Build/GetBuildByGuid -> Build/BuildRecord -> Product/GetProductByShortName

**`radar_diff_builds`** - Compare BOMs of two builds (e.g. last RTW vs candidate) - what code-exports + orbit deps + artifactory deps changed.
- _Inputs:_ {buildRecordIdA, buildRecordIdB}
- _Outputs:_ {commitDelta:[{repo,from,to}], orbitDepDelta:[], artifactoryDepDelta:[]}
- _Internal steps:_
  - Bom/ExternalBom for both
  - Bom/BuildDependencyTable for both
  - diff CodeExports by SourceCode.ScmCommit
  - diff OrbitDependencies
  - diff ArtifactoryDependencies

---

_End of generated content. To regenerate run: ``powershell -NoProfile -File .claude/scripts/build-radar-flow-doc.ps1``_