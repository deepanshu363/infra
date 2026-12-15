# Ticket 16: Radar — The Data Model (Entities + Core)

> **Prerequisites:** [06 — Radar Backend](06-radar-backend.md) (system overview, 4-layer architecture), [01 — Orbit Overview](01-orbit-overview.md) (product/component concepts), [04 — Two-Agent Dance](04-two-agent-dance.md) (build lifecycle)
>
> **Source code references:** `repos/radar-backend/RadarBackend/Models/Entities/` · `repos/radar-backend/RadarBackend/Data/` · `repos/radar-backend/RadarBackend/Services/impl/BuildService.cs`

---

## Layer 1 — The Foundation (what the data model is and why it's shaped this way)

### The Airport Ledger

A busy international airport keeps a ledger. Not the runways, not the planes, not the passengers — the ledger. It records which airlines are registered (Products), which routes they fly (ComponentConfigs), which planes operate each route (Components + BuildSystemJobs), and the full log of every flight that ever happened (BuildRecords). Without the ledger, nobody knows whether flight 2029073 landed, whether it was inspected (AV scan), whether it was cleared for international travel (milestone RC=420), or whether its cargo manifest was filed (BOM).

**Radar's database IS that ledger.**

Every field, every FK, every audit table exists to answer questions that ops, QA, and product teams ask daily: "Did this build reach RTM?", "What Jenkinsfile path does job X use?", "Which builds are retained permanently?", "Who advanced build 2029073 to RC and when?"

### Six Concern Areas

| Area | Entities | Purpose |
|---|---|---|
| **Catalog** | Product, ComponentConfig, Component, BuildSystemJob, GithubInstance | What exists — the static configuration |
| **Builds** | BuildRecord, BuildStep, Bom, OrbitDependency, BuildArtifactArtifactory, BuildNode | What happened — live and historical runs |
| **Milestones** | BuildMilestone, BuildMilestonesRecord, BuildMilestonesAction, MilestoneActionConfig, JobTriggerConfig | How builds promote through quality gates |
| **Signing** | Certificate, SigningService, SigningType, SigningTypeConfig, BuildSigning | Code-signing metadata and per-file results |
| **Infrastructure** | Server, ServerStatus | Jenkins master VM lifecycle |
| **Auth + Credentials** | User, CredentialConfig, WhitelistingStatus | Identity, access, and secret metadata |

---

## Layer 2 — The Full Entity Map

### Complete Entity Relationship Diagram

```
Product (ProductId PK)
│
├── Server (ProductId FK)
│   UNIQUE (ProductId, Active) — one active Jenkins master per product
│   └── ServerStatus (FK lookup: Id, Status)
│
├── ComponentConfig (ProductId FK)
│   UNIQUE (ShortName, ProductId) — short names unique per product
│   │
│   ├── BuildSystemJob (ComponentConfigId FK) — Jenkins job template
│   │   ├── GithubInstance (GithubInstanceId FK)
│   │   └── JobTriggerConfig (ComponentConfigId + BuildSystemJobId FK)
│   │       └── JobTriggerParameter (JobTriggerConfigId FK)
│   │
│   └── Component (ComponentConfigId FK, ProductId FK) — versioned instance
│       └── BuildRecord (ComponentId FK, ProductId FK) — one build run
│           │
│           ├── BuildStep (BuildRecordId FK) — per-stage result
│           │
│           ├── Bom (BuildRecordId FK) — artifact inventory header
│           │   └── OrbitDependency (BomId FK, DependencyBuildRecordId FK)
│           │
│           ├── BuildArtifactArtifactory [1:1] (BuildRecordId = PK = FK)
│           │
│           ├── BuildNode (BuildRecordId FK) — build agent record
│           │   └── BuildSigning (BuildNode FK, BuildRecordId FK)
│           │
│           ├── BuildMilestone (FK lookup) — current promotion level
│           │
│           ├── BuildMilestonesRecord (BuildRecordId FK) — transition audit
│           │   └── BuildMilestonesAction (BuildMilestonesRecordId FK)
│           │
│           └── WhitelistingStatus (FK lookup: PromotionState)
│
Signing hierarchy (independent):
Certificate (Id PK)
  └── SigningTypeConfig (CertificateId FK, SigningTypeId FK)
        └── SigningType (SigningServiceId FK)
              └── SigningService (Id PK)

Auth:
User (Id PK) — IsServiceAccount bool; Product.ServiceAccountId → User.Id

Credentials:
CredentialConfig (Id STRING PK — up to 255 chars, NOT int)
```

---

## Layer 3 — Every Entity in Detail

### 1. Product

> **C# file:** `Models/Entities/Product.cs`

The top-level organizational unit. Every product team in Orbit has one Product record.

| Field | Type | Constraint | Notes |
|---|---|---|---|
| `ProductId` | int | PK | Auto-increment |
| `ProductLongName` | string | 100 chars | Display name |
| `ProductShortName` | string | 15 chars | URL slug, used in routing |
| `MaxVmsize` | string | **6 chars** | Max GCP VM size allowed for this product's builds |
| `CanKeepNodeOnFailure` | bool | — | Whether `KeepFailedNode` is permitted |
| `CostCenter` | string | 50 chars | Finance tracking |
| `BusinessUnit` | string | 50 chars | — |
| `BusinessGroup` | string | 50 chars | — |
| `ServiceAccountId` | int? | FK → User | The service account identity Jenkins masters use for this product |
| `S3promotionState` | int | — | Min milestone level required before S3 promotion |
| `ExcludeFromStats` | bool | — | Hide from aggregate dashboards |

**Nav properties:** `Server` (0..1), `ComponentConfigs` (many), `CredentialConfigs` (many), `Users` (many via junction)

---

### 2. ComponentConfig

> **C# file:** `Models/Entities/ComponentConfig.cs`

The **template** for a buildable unit — defines what it is, not a specific version. A single ComponentConfig can have many versioned `Component` instances and many `BuildSystemJob` entries.

| Field | Type | Constraint | Notes |
|---|---|---|---|
| `Id` | int | PK | — |
| `ShortName` | string | 50 chars | UNIQUE with ProductId |
| `LongName` | string | 150 chars | Display name |
| `ProductId` | int | FK → Product | — |
| `Active` | bool | — | Soft-delete |
| `WhitelistingPromotionState` | int? | — | Min milestone level to be whitelist-eligible |

**Index:** `UNIQUE (ShortName, ProductId)` — no duplicate names within a product.

**Nav properties:** `Product`, `Components` (many), `BuildSystemJobs` (many), `JobTriggerConfigs` (many)

> **Critical design point:** `ComponentConfig` is NOT `Component`. The config is the template; the `Component` is a specific version (e.g., v3.2) of that config. New version → new `Component` row. Job definitions (Jenkins multibranch pipelines) are attached to the config, not to any specific version, because a multibranch pipeline serves all branches/versions from one job definition.

---

### 3. Component

> **C# file:** `Models/Entities/Component.cs`

A **versioned instance** of a ComponentConfig. Created when a new version is first built.

| Field | Type | Constraint | Notes |
|---|---|---|---|
| `ComponentId` | int | PK | — |
| `ComponentVersion` | string | 20 chars | e.g. `"3.2"` |
| `ProductId` | int | FK → Product | Denormalized for query convenience |
| `ComponentConfigId` | int | FK → ComponentConfig | — |
| `NextBuildNumber` | int | — | Auto-incremented by `BuildService.AddNewBuildRecord()` |

**Nav properties:** `ComponentConfig`, `BuildRecords` (many), `JobTriggerConfigs` (many)

> `NextBuildNumber` is incremented inside `AddNewBuildRecord()` on every new build. The build number assigned to a BuildRecord is `component.NextBuildNumber` at the moment of creation. This means **build numbers are scoped to (ComponentConfig, Version)** — not globally unique.

---

### 4. BuildSystemJob

> **C# file:** `Models/Entities/BuildSystemJob.cs`

A Jenkins multibranch pipeline job definition. Radar stores the job shape; Jenkins uses this to create the actual job via `configure.py` at boot.

| Field | Type | Constraint | Notes |
|---|---|---|---|
| `Id` | int | PK | — |
| `Name` | string | 200 chars | Jenkins job display name |
| `Type` | string | 50 chars | e.g. `"MultiBranch"` |
| `ComponentConfigId` | int | FK → ComponentConfig | Job is version-independent — serves all versions |
| `ScmProvider` | string | 40 chars | e.g. `"GitHub"` |
| `ScmScriptPath` | string | 100 chars | **Path to Jenkinsfile** within the repo (e.g. `"ci/Jenkinsfile"`) |
| `ScmIncludes` | string | 255 chars | Branch filter patterns |
| `ScmExcludes` | string | 255 chars | Branch exclusion patterns |
| `RepoName` | string | 100 chars | GitHub repo name |
| `RepoOwner` | string | 100 chars | GitHub org/owner |
| `GithubInstanceId` | int | FK → GithubInstance | Which GHE instance |
| `ScmDiscovery` | string | 100 chars | Branch discovery strategy |
| `BranchBuildStrategy` | string | 50 chars | What triggers a build |
| `BuildOriginPrhead` | bool | — | Build PR head branches on origin |
| `BuildOriginPrmerge` | bool | — | Build merge commits from origin PRs |
| `BuildForkPrhead` | bool | — | Build PRs from forks |
| `BuildForkPrmerge` | bool | — | Build fork PR merge commits |
| `BuildForkTrust` | string | 100 chars | Trust policy for fork PRs |

**Nav properties:** `ComponentConfig`, `GithubInstance`, `JobTriggerConfigs` (many)

> `ScmScriptPath` is the field that `radar_resolve_jenkinsfile` reads. It's the authoritative source — faster and more reliable than crawling Jenkins XML.

---

### 5. GithubInstance

> **C# file:** `Models/Entities/GithubInstance.cs`

A registered GitHub Enterprise server. Multiple GHE instances can be registered (e.g., internal GHE, external, test GHE).

| Field | Type | Constraint | Notes |
|---|---|---|---|
| `Id` | int | PK | — |
| `Name` | string | 10 chars | Short label |
| `Domain` | string | 40 chars | e.g. `"github.trellix.com"` |
| `SshCredentialId` | string | 20 chars | Credential ID for SSH clone |
| `TokenCredentialId` | string | 30 chars | Credential ID for API token |
| `Username` | string | 30 chars | Service account username |
| `Token` | string | 50 chars | **Stored directly here** (not in AWS SM) |
| `Proxy` | string | 100 chars | HTTP proxy for GHE calls |
| `Api` | string | 60 chars | API base URL (column name "API") |
| `Active` | bool | — | — |
| `CloneUrl` | string | 50 chars | Base URL for git clone operations |
| `PollingIntervalMinutes` | int | — | How often Jenkins polls for new branches |

> Note: `Token` is stored in this table directly (not in AWS SM), making GithubInstance a mild exception to the credential separation principle.

---

### 6. BuildRecord

> **C# file:** `Models/Entities/BuildRecord.cs`

The central build tracking entity. Every execution of a BuildSystemJob creates one of these. This is the most-read table in Radar — nearly every dashboard query touches it.

| Field | Type | Constraint | Notes |
|---|---|---|---|
| `BuildRecordId` | int | PK | Globally unique numeric ID (e.g., 2029073) |
| `ProductId` | int | FK → Product | Denormalized for fast product-scoped queries |
| `ComponentId` | int | FK → Component | Links to the versioned component instance |
| `BuildNumber` | int | — | Scoped to (ComponentConfig, Version) — NOT global |
| `PackageNumber` | int | — | Alternative identifier within a package series |
| `Branch` | string | 250 chars | Git branch that triggered this build |
| `BuildUrl` | string | 300 chars | Jenkins console URL |
| `BuildResult` | string | — | **String field**, not enum: `"IN_PROGRESS"`, `"SUCCESS"`, `"FAILURE"`, etc. |
| `BuildMilestone` | int | FK → BuildMilestone | Current promotion level |
| `RetainPermanently` | bool | — | Set at RC (milestone 420) — prevents garbage collection |
| `S3copied` | bool | — | Whether artifacts were copied to S3 |
| `AvScanStatus` | string | — | AV scan result string |
| `AvScanDatVer` | string | — | AV DAT version used for this scan |
| `WhitelistingStatus` | int? | FK → WhitelistingStatus | Promotion eligibility state |
| `Guid` | Guid | — | External correlation ID |
| `Type` | string | — | Build type classification |
| `PackageType` | string | — | Package type (e.g., MSI, RPM) |
| `BuildSystemJobName` | string | — | Denormalized Jenkins job name for querying without joins |
| `BuildSystemNumber` | int | — | Jenkins-assigned build number (distinct from Radar's BuildNumber) |

**Indices:** `BuildMilestone`, `ComponentId`, composite `(BuildNumber, ComponentId, PackageNumber)`

**Nav properties:** `Component`, `Product`, `BuildMilestonesNavigation` (the milestone lookup), `BuildSteps` (many), `Boms` (many), `BuildNodes` (many), `BuildMilestonesRecords` (many), `BuildArtifactArtifactory` (0..1)

> `BuildResult` is a raw string — NOT an enum in C#. Values like `"IN_PROGRESS"` are set directly by `BuildService.AddNewBuildRecord()`. There is no exhaustive compiled list; treat it as a convention string.

---

### 7. BuildStep

> **C# file:** `Models/Entities/BuildStep.cs`

One pipeline stage result — e.g., prebuild, compile, packaging, signing. Created at stage start, updated at stage end.

| Field | Type | Constraint | Notes |
|---|---|---|---|
| `BuildStepId` | int | PK | — |
| `BuildRecordId` | int | FK → BuildRecord | — |
| `StepName` | string | — | Stage name, e.g. `"prebuild"`, `"compile"` |
| `StepResult` | string | — | `"Started"`, `"Passed"`, `"Failed"`, etc. |
| `TimeStamp` | DateTime | — | When this step was recorded |

---

### 8. Bom

> **C# file:** `Models/Entities/Bom.cs`

Bill of Materials header — represents one artifact bundle produced by a build. A single build can produce multiple BOM entries (one per artifact type).

| Field | Type | Constraint | Notes |
|---|---|---|---|
| `BomId` | int | PK | — |
| `BuildRecordId` | int | FK → BuildRecord | — |
| `BomType` | string | **200 chars** | Artifact type, e.g. `"MSI"`, `"RPM"` |
| `BuildSystem` | string | — | Which build system produced this artifact |
| `BuildSystemVersion` | string | — | Version of the build system |
| `AntiVirusDatVer` | string | — | AV DAT version at scan time |
| `BomLocked` | int | — | Lock status (non-zero = locked, changes blocked) |
| `EcmMockMasterRecordId` | int? | — | Reference to ECM mock record (for test builds) |
| `OriginalIdentifier` | string | — | External system identifier |

**Nav properties:** `BuildRecord`, `OrbitDependencies` (many)

---

### 9. OrbitDependency

> **C# file:** `Models/Entities/OrbitDependency.cs`

Cross-build artifact dependency — records that one build depended on the output of another.

| Field | Type | Constraint | Notes |
|---|---|---|---|
| `OrbitDependencyId` | int | PK | — |
| `BomId` | int | FK → Bom | The BOM entry that has this dependency |
| `BuildRecordId` | int | FK → BuildRecord | The dependent build |
| `DependencyBuildRecordId` | int | FK → BuildRecord | The build it depends on |
| `BomType` | string | — | Type of the depended-upon artifact |
| `TimeStamp` | DateTime | — | When dependency was recorded |

---

### 10. BuildArtifactArtifactory

> **C# file:** `Models/Entities/BuildArtifactArtifactory.cs`

One-to-one with BuildRecord (PK = FK = BuildRecordId). Stores Artifactory-specific artifact location data. Only present when a build uploaded artifacts to Artifactory.

| Field | Type | Constraint | Notes |
|---|---|---|---|
| `BuildRecordId` | int | **PK = FK → BuildRecord** | 1:1 relationship, shares PK |
| `ArtifactoryUrl` | string | — | Artifactory base URL |
| `ArtifactoryBuildUrl` | string | — | Direct link to the build in Artifactory |
| `ArtifactsRoot` | string | — | Root path of artifacts in Artifactory |
| `ArtifactoryInstanceId` | int | — | Which Artifactory instance |

> The 1:1 via shared PK pattern avoids a nullable FK column on BuildRecord while still keeping the Artifactory data optional. `AvScanStatusMilestoneValidator` checks `model.BuildRecord.BuildArtifactArtifactory != null` to decide whether AV scan is required — if no Artifactory record exists, the AV scan gate is skipped.

---

### 11. BuildNode

> **C# file:** `Models/Entities/BuildNode.cs`

The build agent (VM or pod) that executed this build. A build can touch multiple nodes across its lifetime (e.g., build node then signing node).

| Field | Type | Constraint | Notes |
|---|---|---|---|
| `Id` | int | PK | — |
| `Name` | string | — | Agent hostname or pod name |
| `BuildRecordId` | int | FK → BuildRecord | — |
| `Seq` | int | — | Sequence number (first node = 1, second = 2, …) |
| `NodeLabel` | string | — | Requested label (e.g. `"linux_rhel8"`) |
| `GuestNodeLabel` | string | — | Inner label when using a nested/guest agent |
| `GuestImage` | string | — | Docker image for containerized nodes |
| `JobGuid` | Guid | — | Correlation with NPS provisioning |
| `AntiVirusDatVer` | string | — | AV DAT version on this node |
| `AvscanStatus` | string | — | Per-node AV scan status |

**Nav properties:** `BuildRecord`, `BuildSignings` (many)

---

### 12. BuildSigning

> **C# file:** `Models/Entities/BuildSigning.cs`

Per-file code signing result. One row per file signed during a build.

| Field | Type | Constraint | Notes |
|---|---|---|---|
| `Id` | int | PK | — |
| `FileName` | string | — | Name of the signed file |
| `BuildRecordId` | int | FK → BuildRecord | — |
| `CertificateIdentity` | string | — | Which certificate was used |
| `Tool` | string | — | Signing tool name |
| `Status` | string | **10 chars** | Result: `"SUCCESS"`, `"FAILED"`, etc. |
| `Message` | string | — | Additional detail or error message |
| `TimestampServer` | string | — | URL of the timestamp authority |
| `BuildNode` | int | FK → BuildNode | Which node performed the signing |
| `Timestamp` | DateTime | — | When signing occurred |

---

### 13. BuildMilestone (lookup table)

> **C# file:** `Models/Entities/BuildMilestone.cs`

This is a **database-driven lookup table, NOT a C# enum.** Every milestone level, name, and behavior is stored in the DB and can be changed without a code deployment.

| Field | Type | Constraint | Notes |
|---|---|---|---|
| `BuildMilestoneId` | int | PK | — |
| `BuildMilestoneName` | string | — | Human-readable name, e.g. `"Ready to QA"` |
| `BuildMilestoneLevel` | int | — | Numeric level — the ordering field for progression |
| `PromotionState` | int | — | Min level required for promotion eligibility |
| `Searchable` | bool | — | Whether this milestone appears in search filters |
| `Active` | bool | — | Soft-delete |
| `CanRepeatMilestoneLevel` | int? | — | **See state machine below** |

**Known level values (from typical deployment):**
| Level | Name |
|---|---|
| 0 | Throw-Away |
| 5 | Build Started |
| 20 | Build Passed |
| 21 | Notify |
| 90 | Tagged |
| 100 | RTQA |
| 200 | BVT |
| 420 | RC |
| 500 | RTS |
| 525 | RTM |

**Nav properties:** `BuildRecords` (many), `BuildMilestonesRecords` (many for previous, many for new), `JobTriggerConfigs` (many)

---

### 14. BuildMilestonesRecord (audit log)

> **C# file:** `Models/Entities/BuildMilestonesRecord.cs`

An append-only audit log of every milestone transition. Never updated, only inserted.

| Field | Type | Constraint | Notes |
|---|---|---|---|
| `BuildMilestonesRecordId` | int | PK | — |
| `BuildRecordId` | int | FK → BuildRecord | — |
| `PreviousBuildMilestoneId` | int | FK → BuildMilestone | State before transition |
| `NewBuildMilestoneId` | int | FK → BuildMilestone | State after transition |
| `Username` | string | — | Who triggered the transition |
| `Comment` | string | — | Optional comment |
| `Timestamp` | DateTime | — | When the transition was recorded |
| `CreatedOn` | DateTime | — | DB insertion time |

**Nav properties:** `BuildMilestonesActions` (many)

---

### 15. BuildMilestonesAction

> **C# file:** `Models/Entities/BuildMilestonesAction.cs`

Actions that fired as a result of a milestone transition. One row per action per transition.

| Field | Type | Constraint | Notes |
|---|---|---|---|
| `Id` | int | PK | — |
| `BuildMilestonesRecordId` | int | FK → BuildMilestonesRecord | — |
| `BuildRecordId` | int | FK → BuildRecord | Denormalized for direct build queries |
| `Name` | string | — | Action name, e.g. `"TriggerJob"`, `"Notify"` |
| `Type` | string | **10 chars** | Short type code |
| `Message` | string | — | Result or error from action execution |
| `Timestamp` | DateTime | — | When action fired |

---

### 16. MilestoneActionConfig

> **C# file:** `Models/Entities/MilestoneActionConfig.cs`

The registry of available milestone actions — which C# class implements each action.

| Field | Type | Constraint | Notes |
|---|---|---|---|
| `Id` | int | PK | — |
| `Name` | string | — | Action name (matches `BuildMilestonesAction.Name`) |
| `Description` | string | — | Human-readable explanation |
| `ClassInfo` | string | **100 chars** | Fully-qualified class name used for reflection |
| `MinPromotionState` | int | — | Minimum product promotion state required |

> `ClassInfo` is the reflection hook. When `"TriggerJob"` fires, the system loads the class named in this field and invokes it. New actions can be registered here without recompiling the binary.

---

### 17. JobTriggerConfig

> **C# file:** `Models/Entities/JobTriggerConfig.cs`

Defines which Jenkins job to trigger automatically when a specific milestone is reached for a specific ComponentConfig (optionally scoped to a specific Component version).

| Field | Type | Constraint | Notes |
|---|---|---|---|
| `Id` | int | PK | — |
| `Name` | string | 100 chars | Human label for this trigger |
| `BuildMilestoneId` | int | FK → BuildMilestone | Fires when this milestone is reached |
| `ComponentId` | int? | FK → Component | Scoped to this version (null = all versions) |
| `BuildSystemJobId` | int | FK → BuildSystemJob | The job to trigger |
| `Branch` | string | 512 chars | Which branch to trigger |
| `ComponentConfigId` | int | FK → ComponentConfig | The config context |

**Nav properties:** `JobTriggerParameters` (many)

---

### 18. WhitelistingStatus (lookup)

> **C# file:** `Models/Entities/WhitelistingStatus.cs`

Lookup table for promotion eligibility states.

| Field | Type | Constraint | Notes |
|---|---|---|---|
| `Id` | int | PK | — |
| `Name` | string | — | Display name |
| `PromotionState` | int | — | Current promotion state level |
| `NextMaxPromotionState` | int | — | Max level this build can reach next |

---

### 19. Server

> **C# file:** `Models/Entities/Server.cs`

A Jenkins master VM record. Radar tracks the state of each product's Jenkins server through its full lifecycle.

| Field | Type | Constraint | Notes |
|---|---|---|---|
| `Id` | int | PK | — |
| `VmName` | string | — | GCP VM name |
| `VmSize` | string | — | GCP machine type |
| `ServerImageType` | string | — | Base image type |
| `ServerImageVersion` | string | — | Image version baked by Packer |
| `Status` | int | FK → ServerStatus | Current lifecycle state |
| `Active` | bool | — | Whether this is the live server for its product |
| `Token` | string | — | Jenkins API token for this master |
| `ProductId` | int | FK → Product | — |
| `Ip` | string | — | Internal IP address |

**Index:** `UNIQUE (ProductId, Active)` — enforces exactly one active Jenkins master per product.

---

### 20. ServerStatus (lookup)

> **C# file:** `Models/Entities/ServerStatus.cs`

| Field | Type | Constraint |
|---|---|---|
| `Id` | int | PK |
| `Status` | string | **45 chars** |

Known values: `Requested`, `Provisioning`, `Ready`, `Promoting`, `Active`, `Destroying`, `Destroyed`

---

### 21. Certificate

> **C# file:** `Models/Entities/Certificate.cs`

Code-signing certificate metadata.

| Field | Type | Constraint | Notes |
|---|---|---|---|
| `Id` | int | PK | — |
| `Name` | string | — | Human-readable name |
| `PublicCert` | string | — | PEM-encoded public certificate |
| `KeyContainer` | string | — | Key container name (for HSM-backed keys) |
| `Hash` | string | — | Certificate thumbprint |
| `Description` | string | — | Usage notes |
| `ExpirationDate` | DateOnly | — | When cert expires |
| `SelfSigned` | bool | — | True for test/development certs |

**Nav properties:** `SigningTypeConfigs` (many)

---

### 22. SigningService

> **C# file:** `Models/Entities/SigningService.cs`

A signing endpoint — either an on-premises signing server or a cloud signing service.

| Field | Type | Constraint | Notes |
|---|---|---|---|
| `Id` | int | PK | — |
| `Name` | string | — | Display name |
| `Url` | string | — | Endpoint URL |
| `Description` | string | — | Usage notes |
| `IsCloud` | bool | — | `true` = cloud signing (e.g., Azure Trusted Signing), `false` = on-prem |

**Nav properties:** `SigningTypes` (many)

---

### 23. SigningType

> **C# file:** `Models/Entities/SigningType.cs`

A signing algorithm / method, hosted by a specific SigningService.

| Field | Type | Constraint | Notes |
|---|---|---|---|
| `Id` | int | PK | — |
| `Name` | string | — | e.g. `"SHA2"`, `"Mac"`, `"Linux Kernel"` |
| `Description` | string | — | — |
| `HostedOn` | string | — | Friendly name of hosting service |
| `FileDifference` | bool | — | Whether file-level diff checking is applied |
| `SigningServiceId` | int | FK → SigningService | — |

**Nav properties:** `SigningTypeConfigs` (many)

---

### 24. SigningTypeConfig

> **C# file:** `Models/Entities/SigningTypeConfig.cs`

A specific combination of Certificate + SigningType. This is what a Jenkinsfile references when it calls `signing()`. The `signing()` step's `customCert` and `type` parameters resolve to a row in this table.

| Field | Type | Constraint | Notes |
|---|---|---|---|
| `Id` | int | PK | — |
| `Name` | string | — | Display name |
| `CustomCert` | string | — | Certificate identifier (e.g. `"fireeye"`) — matches `signing(customCert:'fireeye')` |
| `SigningTypeId` | int | FK → SigningType | — |
| `CertificateId` | int | FK → Certificate | — |

**Index:** `UNIQUE (Name, CustomCert, SigningTypeId)` — a cert+type combo is unique.

**Nav properties:** `SigningType`, `Certificate`

> **Signing hierarchy:** `Certificate` → `SigningTypeConfig` ← `SigningType` → `SigningService`. The `customCert` field in Jenkinsfile `signing()` calls maps directly to `SigningTypeConfig.CustomCert`.

---

### 25. CredentialConfig

> **C# file:** `Models/Entities/CredentialConfig.cs`

Credential metadata only — no secret values here. Secrets live in AWS Secrets Manager, keyed by the `Id` field (via tag `orbit:product:id`).

| Field | Type | Constraint | Notes |
|---|---|---|---|
| `Id` | **string** | **PK, 255 chars** | Human-readable string key, NOT int auto-increment |
| `Type` | string | — | `"UsernamePassword"`, `"SSHKey"`, `"SecretText"`, etc. |
| `Description` | string | — | What this credential is for |
| `Access` | string | — | Access level or scope |
| `Optional` | bool | — | If true, build proceeds even if credential is missing |
| `Active` | bool | — | Soft-delete |

> **String PK** is unusual — it was chosen so credential IDs are human-readable (e.g., `"orbit_radar_cred"`, `"product_ssh_key"`) and can be referenced by name without a join to get the display label.

---

### 26. User

> **C# file:** `Models/Entities/User.cs`

A Radar user account — both human users and service accounts.

| Field | Type | Constraint | Notes |
|---|---|---|---|
| `Id` | int | PK | — |
| `Username` | string | — | Login name |
| `Email` | string | — | — |
| `Password` | string | — | Hashed password |
| `Salt` | string | — | Password salt |
| `Wwid` | string | — | Trellix employee WWID (for SSO correlation) |
| `BuildSystemLogin` | string | — | Jenkins-side login name |
| `CostCenter` | string | — | Finance metadata |
| `BusinessUnit` | string | — | — |
| `BusinessGroup` | string | — | — |
| `IsServiceAccount` | bool | — | `true` for Jenkins masters and pipeline-common |
| `Active` | bool | — | Soft-delete |
| `LastLogin` | DateTime? | — | Last successful authentication |

Service accounts with `IsServiceAccount = true` get **non-expiring tokens** (10-year validity) issued by `Program.cs` JWT configuration. Human users get shorter-lived tokens.

---

## Layer 4 — Advanced Design Detail

### The Milestone State Machine: Level-Based, Not Enum-Based

The most important invariant in the entire data model:

```csharp
// From BuildService.cs
public bool CheckBuildMilestoneProgressionIsValid(int currentId, int newId)
{
    var currentMilestone = GetBuildMilestone(currentId);
    var newMilestone = GetBuildMilestone(newId);

    return newMilestone.BuildMilestoneLevel >= currentMilestone.BuildMilestoneLevel
        || currentMilestone.CanRepeatMilestoneLevel == newMilestone.BuildMilestoneLevel;
}
```

**Two conditions allow a transition:**

1. **Forward:** `newLevel >= currentLevel` — normal promotion (RTQA→BVT→RC→RTS→RTM)
2. **Repeat:** `currentMilestone.CanRepeatMilestoneLevel == newMilestone.BuildMilestoneLevel` — a specific backward jump is permitted

**Example of `CanRepeatMilestoneLevel` in practice:**

If the "Aborted" milestone has `BuildMilestoneLevel = 15` and `CanRepeatMilestoneLevel = 5`, a build that has been aborted CAN transition back to level 5 ("Build Started") — even though that's going backward. This allows a retry scenario: abort the build, restart it, and it re-enters the lifecycle at an early stage rather than being stuck in a terminal state.

Without this field, the state machine would be strictly monotonic and aborted builds could never recover without manual DB intervention.

**The `MilestoneProgressionValidator` wrapper:**
```csharp
// MilestoneProgressionValidator.cs
public string Validate(ValidatorModel model)
{
    if (!buildService.CheckBuildMilestoneProgressionIsValid(
            model.CurrentBuildMilestoneId, model.NewBuildMilestoneId))
    {
        var current = buildService.GetBuildMilestoneName(model.CurrentBuildMilestoneId);
        var next = buildService.GetBuildMilestoneName(model.NewBuildMilestoneId);
        return $"You cannot progress from milestone '{current}' to milestone '{next}'.";
    }
    return string.Empty;
}
```

Returns an empty string on success (validators return empty = OK, non-empty = error message).

### AV Scan Gate

```csharp
// AvScanStatusMilestoneValidator.cs
public string Validate(ValidatorModel model)
{
    if (model.BuildRecord.BuildArtifactArtifactory != null
        && !buildService.IsAvScanSuccessful(model.BuildRecord.BuildRecordId))
    {
        return "The AV scan must complete successfully to proceed.";
    }
    return string.Empty;
}
```

**The two-condition gate:**
1. Build MUST have a `BuildArtifactArtifactory` record (artifacts were uploaded to Artifactory)
2. AV scan MUST be successful

If no Artifactory record exists (e.g., a dry-run build or a build that only runs tests), the AV scan gate is skipped entirely. This allows test-only jobs to promote milestones freely.

### How `AddNewBuildRecord` Creates a Build

```
Input: productShortName, componentShortName, version, branch, jobId, ...

1. Resolve Product by ShortName
2. Resolve ComponentConfig by (shortName + ProductId) [UNIQUE index hit]
3. Find or create Component by (ComponentConfigId + version)
   - If new version: INSERT new Component with NextBuildNumber = 1
4. Increment Component.NextBuildNumber → this is the BuildNumber
5. Calculate PackageNumber (separate sequence)
6. INSERT BuildRecord {
       ProductId = product.ProductId,
       ComponentId = component.ComponentId,
       BuildNumber = incrementedNumber,
       BuildResult = "IN_PROGRESS",
       BuildMilestone = <initial milestone id>,
       ...
   }
7. Return new BuildRecord
```

The resolution chain Product → ComponentConfig → Component is the critical path on every build start. The UNIQUE index on `(ShortName, ProductId)` in ComponentConfig makes step 2 a guaranteed single-row lookup.

### Why ComponentConfig, Not Component, Owns BuildSystemJob

A Jenkins multibranch pipeline job is version-agnostic — it watches a GitHub repo and builds ANY branch. It doesn't care whether you're building v3.1 or v3.2. The job definition belongs to the **configuration template** (ComponentConfig), not to any specific version (Component).

When v3.2 of a component is first built, a new `Component` row is inserted, but NO new `BuildSystemJob` is needed — the existing job already covers the new branch via the multibranch pipeline's branch discovery.

This is why `BuildRecord.BuildSystemJobName` is denormalized — to answer "which job produced this build?" without tracing `BuildRecord → Component → ComponentConfig → BuildSystemJob`.

### Server Uniqueness Enforcement

```sql
UNIQUE INDEX (ProductId, Active)  -- on Server table
```

This index allows a product to have many historical server records (Active=false, one per past Jenkins master) but exactly **one active one** (Active=true). The DB enforces this — no application-layer check needed. When a new server is promoted to active, the old one is flipped to Active=false before the new one is inserted as Active=true (or done in a transaction).

### The `MOCK_DATABASE` Pattern

```csharp
// Program.cs (simplified)
var useMock = Environment.GetEnvironmentVariable("MOCK_DATABASE") == "true";
Dependencies.Register(builder, useMock);

// Dependencies.cs (simplified)
if (useMock)
    services.AddDbContext<MockContext>(...);
else
    services.AddDbContext<RadarContext>(...);
```

`MockContext` is a separate `DbContext` subclass (also inherits `BaseContext`) wired to an in-memory database. Setting `MOCK_DATABASE=true` swaps the entire persistence layer without touching service code. This is used in unit tests and developer laptops without SQL Server access.

### CredentialConfig String PK — Implications for Tooling

The string PK on `CredentialConfig` means:
- Credential IDs look like `"orbit_radar_cred"` not `42`
- They're stable references in config files and scripts
- Radar MCP tool calls that take a credential ID take a string, not an int
- AWS Secrets Manager path construction uses this ID directly (tagged `orbit:product:id`)
- No join needed to display the credential name — the PK IS the name

This is intentional: product teams define their own credential IDs in the Radar UI and reference those same strings in their Jenkinsfiles. Human-readable IDs reduce config errors.

---

## Quick Reference: FK Relationships

| Child | FK Column | Parent | Notes |
|---|---|---|---|
| ComponentConfig | ProductId | Product | Many per product |
| Component | ComponentConfigId | ComponentConfig | Versioned instance |
| Component | ProductId | Product | Denormalized |
| BuildSystemJob | ComponentConfigId | ComponentConfig | Many per config |
| BuildSystemJob | GithubInstanceId | GithubInstance | Which GHE |
| BuildRecord | ComponentId | Component | Many per version |
| BuildRecord | ProductId | Product | Denormalized |
| BuildRecord | BuildMilestone | BuildMilestone | Current level |
| BuildRecord | WhitelistingStatus | WhitelistingStatus | Promo eligibility |
| BuildStep | BuildRecordId | BuildRecord | Many per build |
| Bom | BuildRecordId | BuildRecord | Many per build |
| OrbitDependency | BomId | Bom | Cross-build dep |
| OrbitDependency | BuildRecordId | BuildRecord | Dependent build |
| OrbitDependency | DependencyBuildRecordId | BuildRecord | The dependency |
| BuildArtifactArtifactory | BuildRecordId (=PK) | BuildRecord | 1:1 |
| BuildNode | BuildRecordId | BuildRecord | Many per build |
| BuildSigning | BuildRecordId | BuildRecord | Many per build |
| BuildSigning | BuildNode | BuildNode | Which node signed |
| BuildMilestonesRecord | BuildRecordId | BuildRecord | Audit entry |
| BuildMilestonesRecord | PreviousBuildMilestoneId | BuildMilestone | Before state |
| BuildMilestonesRecord | NewBuildMilestoneId | BuildMilestone | After state |
| BuildMilestonesAction | BuildMilestonesRecordId | BuildMilestonesRecord | Actions fired |
| BuildMilestonesAction | BuildRecordId | BuildRecord | Denormalized |
| JobTriggerConfig | BuildMilestoneId | BuildMilestone | Fire at this level |
| JobTriggerConfig | ComponentConfigId | ComponentConfig | Scoped to config |
| JobTriggerConfig | ComponentId | Component | Optional version scope |
| JobTriggerConfig | BuildSystemJobId | BuildSystemJob | Job to trigger |
| Server | ProductId | Product | Many per product |
| Server | Status | ServerStatus | Current state |
| SigningType | SigningServiceId | SigningService | Hosted by |
| SigningTypeConfig | SigningTypeId | SigningType | Algorithm |
| SigningTypeConfig | CertificateId | Certificate | Which cert |

---

## Glossary (new terms from this ticket)

| Term | Meaning |
|---|---|
| **ComponentConfig** | The template / recipe for a buildable unit — shared across all versions, owns BuildSystemJob definitions |
| **Component** | One versioned instance of a ComponentConfig (e.g., v3.2) — owns BuildRecords |
| **BuildRecord** | A single build execution, identified globally by `BuildRecordId` |
| **BuildMilestone** | A DB-driven promotion level (not a C# enum) with a numeric `BuildMilestoneLevel` |
| **CanRepeatMilestoneLevel** | Nullable field on BuildMilestone that permits a specific backward transition (e.g., Aborted → restarted) |
| **BuildArtifactArtifactory** | 1:1 optional extension of BuildRecord tracking Artifactory upload location |
| **Bom** | Bill of Materials header — one per artifact type per build |
| **OrbitDependency** | Cross-build artifact dependency — records that build A depends on build B's output |
| **BuildSigning** | Per-file signing result record |
| **SigningTypeConfig** | A cert+algorithm combo that Jenkinsfile `signing()` steps resolve to |
| **CredentialConfig** | Credential metadata with a **string PK** (not int); actual secrets live in AWS SM |
| **WhitelistingStatus** | Promotion eligibility state for a build |
| **MilestoneActionConfig** | Registry mapping action names to C# implementation class names (for reflection dispatch) |
| **MOCK_DATABASE** | Env var that swaps RadarContext for an in-memory MockContext (testing) |
| **BuildMilestonesRecord** | Append-only audit log of milestone transitions |
| **BuildMilestonesAction** | Record of one action that fired during a milestone transition |

---

*See also: [06 — Radar Backend](06-radar-backend.md) (architecture, auth, messaging), [17 — Radar Controllers](17-radar-controllers.md) (how entities are exposed via REST)*
