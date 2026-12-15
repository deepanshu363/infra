# Ticket 17: Radar Backend — Controllers & Business Logic (Deep Dive)

> **Prerequisites:** [06 — Radar Backend](06-radar-backend.md) (architecture overview), [16 — Radar Data Model](16-radar-data-model.md) (entity relationships), [07 — Complete Build Lifecycle](07-build-lifecycle-e2e.md) (when these endpoints are called)

> **Source files:** All paths relative to `repos/radar-backend/RadarBackend/`

---

## Overview

Radar's backend has **36 controllers** organized into 4 responsibility areas. This ticket focuses on the controllers and services that implement the highest-value business logic:

| Controller | What it owns | Complexity |
|---|---|---|
| `BuildController` | Build record lifecycle, milestone state machine | Highest — 17 injected deps, `syncLock`, action/validator dispatch |
| `BomController` | Bill of Materials — create, populate, lock | Medium — lifecycle guards |
| `SigningController` | Signing config lookup + signing data CRUD | Low — mostly thin CRUD |
| `ProvisioningController` / `ProvisioningService` | Jenkins server lifecycle | High — state machine, RabbitMQ dispatch, activate/destroy |
| `SigningService` | Signing config resolution (3-key lookup) | Key business rule |

---

## 1. The Authorization Pipeline — How Every Request Is Gated

### Basic

Every endpoint in Radar goes through a multi-layer authorization check before any business logic runs. There are three layers, each independently enforced.

### Intermediate — Actual Code Chain

**Layer 1: Class-level `[Authorize]` filter (`AuthorizationFilter.cs`)**

Applied via `[ServiceFilter(typeof(AuthorizationFilter))]` at the controller class level. Executes first:

```csharp
// AuthorizationFilter.cs (condensed)
public void OnActionExecuting(ActionExecutingContext context) {
    // 1. Verify JWT token — standard ASP.NET Core [Authorize] ensures token is valid
    // 2. Check if user is ROOT user (bypasses product-level checks)
    if (claimHandler.IsRoot()) return;
    // 3. Check if user is in any global group (ADMIN, VIEWER, etc.)
    var userGroups = claimHandler.GetUserGroups();
    if (!userGroups.Any()) {
        context.Result = new ForbidResult();  // 403 Forbidden
    }
}
```

**Layer 2: Method-level `[ProductAction("ActionName")]` attribute**

Applied to individual endpoints that require per-product RBAC. Uses reflection to extract the `productId` from the request model:

```csharp
// Applied at method level:
[ProductAction("BuildRecord.Create")]

// ProductAction attribute implementation:
public class ProductActionAttribute : ActionFilterAttribute {
    public override void OnActionExecuting(ActionExecutingContext context) {
        // 1. Extract productId from request model via reflection
        var model = context.ActionArguments.Values.FirstOrDefault();
        var productId = (int)model.GetType().GetProperty("ProductId")?.GetValue(model);
        // 2. Check if the authenticated user has this action for this product
        var userId = claimHandler.GetLoggedInUserId();
        if (!authHelper.UserHasAction(userId, productId, Action)) {
            context.Result = new ForbidResult();
        }
    }
}
```

**Layer 3: `[AllowEveryone]` attribute**

Opt-out from the class-level filter. Applied to read-only or public endpoints where product-level RBAC is too restrictive:

```csharp
[AllowEveryone]  // bypass AuthorizationFilter for this method
[HttpGet("GetAll")]
public IActionResult GetAll() { ... }
```

### Advanced — Why Three Layers

The three-layer design reflects three different access patterns:
- **Class-level** (`AuthorizationFilter`): coarse gate — are you even a valid user in any group? Protects every endpoint in the controller from unauthenticated callers.
- **Method-level** (`ProductAction`): fine-grained — do you have the specific action for the specific product? Enforces product team isolation (ProTeTo users can't modify eMAS builds).
- **Opt-out** (`AllowEveryone`): pragmatic escape hatch for endpoints like health checks, version info, or read-only catalogs where team isolation would just create friction.

The `claimHandler` reads claims from the validated JWT. `authHelper.UserHasAction()` performs a database lookup through `AuthorizationRepository` — there is no claim-embedded permission list, so a permission change takes effect on the next request without requiring a new token.

---

## 2. BuildController — The Most Complex Controller

**File:** `Controllers/BuildController.cs` (1,284 lines)  
**Constructor dependencies (17):** `IBuildService`, `IValidatorFactory`, `IActionFactory`, `IBomService`, `IProductService`, `IComponentService`, `IProvisioningService`, `ICredentialService`, `ISigningService`, `IMembershipService`, `ITestResultService`, `IJenkinsService`, `ISystemService`, `IRadarConfiguration`, `IClaimHandler`, `IFillBuildRecordModel`, `IHubContext<RadarHub>`

### 2.1 `POST /api/Build/BuildRecord` — Creating a Build Record

**Basic:** Called by pipeline-common at the start of every build. Returns a globally unique `BuildRecordId` (integer).

**Intermediate — Actual flow:**

```csharp
// BuildController.cs (condensed)
private static readonly object syncLock = new object();

[HttpPost("BuildRecord")]
[ProductAction("BuildRecord.Create")]
public BuildNumberDto<string> AddNewBuildRecord([FromBody] AddNewBuildRecordModel model) {
    lock (syncLock) {   // <-- thread safety: one build number generated at a time
        return buildService.AddNewBuildRecord(model, claimHandler.GetLoggedInUserId());
    }
}
```

```csharp
// Services/impl/BuildService.cs — AddNewBuildRecord (condensed)
public BuildNumberDto<string> AddNewBuildRecord(AddNewBuildRecordModel model, int userId) {
    // 1. Look up product
    var product = productRepository.GetProductById(model.ProductId);

    // 2. Look up the ComponentConfig (build template) and Component (version)
    var componentConfig = componentRepository.GetComponentConfigById(model.ComponentConfigId);
    var component = componentRepository.getComponentByNameAndVersion(
        model.ComponentName, model.ComponentVersion);

    // 3. Auto-create Component if this is a new version
    if (component == null) {
        component = componentRepository.CreateComponent(new Component {
            ComponentConfigId = model.ComponentConfigId,
            ComponentName = model.ComponentName,
            ComponentVersion = model.ComponentVersion,
            NextBuildNumber = 0
        });
    }

    // 4. Determine job type (Default/Build/BuildAndPackage/Package)
    var jobType = GetJobTypeByBuildType(model.BuildType);  // string → DB enum

    // 5. Atomically consume the next build number
    //    (the lock in the controller ensures no two threads race here)
    var buildNumber = buildRepository.GetNextBuildNumber(component.ComponentId);
    // GetNextBuildNumber does: SELECT NextBuildNumber, then UPDATE NextBuildNumber + 1

    // 6. Create the BuildRecord
    var buildRecord = new BuildRecord {
        ComponentId = component.ComponentId,
        BuildNumber = buildNumber,
        BuildVersion = model.BuildVersion,
        BuildMilestone = 5,            // "Build Started" — always milestone 5 at creation
        BuildResult = "IN_PROGRESS",   // string, not enum
        RetainPermanently = 0,
        JobId = model.JobId,
        Branch = model.Branch,
        TriggerType = model.TriggerType,
        CreatedBy = userId,
        CreatedOn = DateTime.UtcNow
    };
    var id = buildRepository.AddNewBuildRecord(buildRecord);

    return BuildNumberDto<string>.Create(id, buildNumber, ...);
}
```

**Key business rules:**
- `syncLock` is `static readonly` — it is shared across all requests, not per-instance. This is the only concurrency guard for build number generation.
- `BuildResult` is stored as a raw string (`"IN_PROGRESS"`, `"SUCCESS"`, `"FAILURE"`) — not a C# enum. Callers must use these exact strings.
- `BuildMilestone` starts at `5` ("Build Started") automatically — the Jenkinsfile never has to call an advance-milestone API for the initial state.
- `NextBuildNumber` is an integer on the `Component` entity, incremented in the same database transaction as the read (via a stored procedure or EF Core pessimistic lock).

**Advanced — The syncLock design:**

Using a `static readonly object` on the controller class is an intentional (if heavy-handed) serialization point. The alternative — a database sequence or `IDENTITY` column — would have been cleaner, but the `BuildNumber` is product/component-scoped (not globally unique), making a simple DB sequence insufficient. The lock ensures that within this process, two concurrent requests for the same component can't get the same build number. The trade-off: any build start that takes longer than expected under the lock blocks all other build starts globally, not just for the same component.

---

### 2.2 `PUT /api/Build/BuildMilestone` — The Milestone State Machine

This is the most complex endpoint in the entire codebase. It enforces the promotion gate system.

**Basic:** Called when a build advances from one quality gate to the next (e.g., from BUILD PASSED to RTQA). Runs validators before the transition and fires actions after.

**Intermediate — Full flow (annotated):**

```csharp
// BuildController.cs — AdvanceBuildMilestone (condensed, ~120 lines)
[HttpPut("BuildMilestone")]
[ProductAction("BuildMilestone.Update")]
public IActionResult AdvanceBuildMilestone([FromBody] BuildMilestoneModel model) {

    // ── Step 1: Resolve milestone name to ID ──────────────────────────────
    int newBuildMilestoneId = buildService.GetBuildMilestoneId(model.BuildMilestone);
    // model.BuildMilestone is a string like "RTQA" or "BUILD PASSED"
    // Throws NotFoundException if name doesn't exist

    // ── Step 2: Load context for validators ───────────────────────────────
    var buildRecord = buildService.GetBuildRecord(model.BuildRecordId);
    var bom = bomService.GetBom(model.BuildRecordId);          // may be null
    var currentMilestoneId = buildRecord.BuildMilestone;       // current FK
    var nextPromotionState = buildService.GetMilestoneLevel(newBuildMilestoneId);
    // GetMilestoneLevel returns the integer level (e.g., 100 for RTQA)

    // ── Step 3: Run config-driven validators ─────────────────────────────
    // Config: "21,MilestoneProgressionValidator,orbit~nps:100,AvScanStatusMilestoneValidator,orbit~nps"
    // Format: "{promotionState},{className},{buildSystem1~buildSystem2}"
    var validationConfigs = radarConfiguration.MileStoneChangeValidation.Split(':');
    foreach (var validationConfig in validationConfigs) {
        var parts = validationConfig.Split(',');
        var validationMilestone = int.Parse(parts[0]);   // when to apply
        var validationClassName = parts[1];              // which validator class
        var buildSystems = parts[2].Split('~').ToList(); // which build systems it applies to

        // Only run this validator if:
        //   a) the build's BOM build system is in the allowed list AND
        //   b) the new milestone level is >= the validator's threshold
        if (bom != null && buildSystems.Contains(bom.BuildSystem.ToLower())) {
            if (nextPromotionState >= validationMilestone) {
                var validator = validatorFactory.CreateValidator(validationClassName);
                // validatorFactory uses string → Type.GetType() reflection
                var validatorModel = new ValidatorModel {
                    CurrentBuildMilestoneId = currentMilestoneId,
                    NewBuildMilestoneId = newBuildMilestoneId,
                    BuildRecord = buildRecord
                };
                var error = validator.Validate(validatorModel);
                if (!string.IsNullOrEmpty(error)) {
                    throw new BadRequestException(error);  // 400 with the validator's message
                }
            }
        }
    }

    // ── Step 4: Create the BuildMilestonesRecord ──────────────────────────
    var bmRecord = new BuildMilestonesRecord {
        BuildRecordId = model.BuildRecordId,
        BuildMilestoneId = newBuildMilestoneId,
        CreatedBy = claimHandler.GetLoggedInUserId(),
        CreatedOn = DateTime.UtcNow
    };
    var milestonesRecordId = buildService.CreateBuildMilestone(bmRecord, claimHandler.GetLoggedInUserId());
    // This also updates BuildRecord.BuildMilestone = newBuildMilestoneId

    // ── Step 5: Update ECM mock master record IDs (if applicable) ─────────
    // Omitted here — only relevant for products using ECM integration

    // ── Step 6: Execute action chain for this promotion state ─────────────
    var actionConfigs = buildService.GetMilestoneActionConfigs(nextPromotionState);
    // Returns all MilestoneActionConfig rows where PromotionState == nextPromotionState
    // Config example: "420:SetRetainPermanentlyFlag,90:TriggerJob,21:Notify"
    // But GetMilestoneActionConfigs returns only those matching the current promotionState

    var actionModel = new ActionModel {
        BuildRecord = buildRecord,
        NewBuildMilestoneId = newBuildMilestoneId,
        BuildMilestoneId = newBuildMilestoneId,
    };

    foreach (var actionConfig in actionConfigs) {
        var action = actionFactory.CreateAction(actionConfig.ClassInfo);
        // actionFactory: "RadarBackend.Actions.impl." + classInfo → Type.GetType() → GetService()
        var responses = action.Execute(actionModel);
        buildService.AddActionsToBuildMilestone(milestonesRecordId, responses);
        // Each action's return value is stored as a BuildMilestonesAction record
    }

    return Ok();
}
```

**Advanced — State machine gate (the actual algorithm):**

```csharp
// Services/impl/BuildService.cs — CheckBuildMilestoneProgressionIsValid
public bool CheckBuildMilestoneProgressionIsValid(int currentId, int newId) {
    var currentMilestone = buildRepository.GetBuildMilestoneById(currentId);
    var newMilestone = buildRepository.GetBuildMilestoneById(newId);

    // CASE 1: Forward progression — new level >= current level
    if (newMilestone.BuildMilestoneLevel >= currentMilestone.BuildMilestoneLevel)
        return true;

    // CASE 2: Backward to the "repeat" level — abort/retry recovery
    if (currentMilestone.CanRepeatMilestoneLevel == newMilestone.BuildMilestoneLevel)
        return true;

    return false;
}
```

The `CanRepeatMilestoneLevel` field allows one specific backward transition per milestone. This is the abort/retry mechanism: if a build is at RTQA (100) but needs to be re-kicked because of a test flap, the RTQA milestone config has `CanRepeatMilestoneLevel = 20` (BUILD PASSED), allowing it to step back one level and re-advance. Without this, a build would be permanently stuck at RTQA.

The `GetAllowedBuildMilestoneProgressions` query uses the same predicate:
```csharp
// Used by the "what can I advance to?" endpoint
buildRepository.GetAllowedBuildMilestoneProgressions(m =>
    (m.BuildMilestone.BuildMilestoneLevel >= currentMilestone.BuildMilestoneLevel
     || currentMilestone.CanRepeatMilestoneLevel == m.BuildMilestone.BuildMilestoneLevel)
    && m.BuildMilestone.Active == 1
)
```

---

### 2.3 Other BuildController Endpoints

| Method | Endpoint | Business rule |
|---|---|---|
| GET | `/api/Build/BuildRecord/{id}` | Enriches response with `serverProvisioningTime` (from provisioning table) |
| GET | `/api/Build/SearchLatestBuild` | `useExactMilestone=false` → returns highest promotion state build; `true` → returns latest build at that exact milestone |
| GET | `/api/Build/GetHighLevelBuildReport` | Aggregates 10 data sources: Coverity, VerDir, QwietAI, tests, CodeCoverage, InterOpTests, Protex, BOM upstream/downstream counts, AV scan |
| GET | `/api/Build/GetBuildRecords` | `milestoneHistory=true` requires `milestoneId != 0` (enforced) |
| GET | `/api/Build/GetLatestPromotedBuilds` | `promotionState` (integer) + `minutes` window; returns builds promoted in the last N minutes |
| POST | `/api/Build/BuildLog` | Free-form log lines associated with a BuildRecord |

**`SearchLatestBuild` detail:**

```csharp
// BuildService.cs — SearchLatestBuild
public BuildRecordDto? SearchLatestBuild(string componentName, string componentVersion,
    string type, string branch, int? buildNumber, int? milestoneId, bool useExactMilestone) {

    if (useExactMilestone) {
        // Return the most recently created build at exactly this milestone
        build = buildRepository.GetLatestBuildRecordByComponentProduct(..., milestoneId);
    } else {
        // Return the build with the HIGHEST promotion state
        // (i.e., the furthest-along build for this component/version)
        build = buildRepository.GetHighestPromotionStateBuild(...);
    }
}
```

This distinction matters for pipeline-common: when triggering a downstream job, it searches for `useExactMilestone=false` to find the most promoted build (not just the latest). When checking if a specific quality gate passed, it uses `useExactMilestone=true`.

---

## 3. BomController — Bill of Materials Lifecycle

**File:** `Controllers/BomController.cs`  
**Service:** `Services/impl/BomService.cs` (17.5 KB)

### 3.1 Lifecycle — Three Irreversible Phases

The BOM has three phases. Each is irreversible.

```
  Phase 1: CREATE (once)
  ─────────────────────
  POST /api/Bom
  Guard: DoesBomExist(buildRecordId) → 400 if already created
  Creates BomRecord with BuildSystem, BuildType, and empty artifact list

  Phase 2: POPULATE (many times)
  ─────────────────────────────
  POST /api/Bom/Artifact         ← add one artifact (file, sha256, size)
  POST /api/Bom/OrbitDependency  ← add cross-build dependency
  POST /api/Bom/Export           ← add export artifact
  POST /api/Bom/Symbol           ← add debug symbol file
  Guard: IsBomLocked(bomId) → 400 on each write endpoint

  Phase 3: LOCK (once, irreversible)
  ───────────────────────────────────
  PUT /api/Bom/Lock/{bomId}
  After lock: all write endpoints return 400 "BOM is locked"
  No unlock exists
```

**Actual controller guard code:**
```csharp
// BomController.cs
[HttpPost]
public IActionResult CreateBom([FromBody] CreateBomModel model) {
    if (bomService.DoesBomExist(model.BuildRecordId)) {
        throw new BadRequestException("A BOM record already exists for this build.");
    }
    return Ok(bomService.CreateBom(model));
}

[HttpPost("Artifact")]
public IActionResult AddArtifact([FromBody] AddBomArtifactModel model) {
    if (bomService.IsBomLocked(model.BomId)) {
        throw new BadRequestException("Cannot add artifacts to a locked BOM.");
    }
    return Ok(bomService.AddArtifact(model));
}
```

### 3.2 `GET /api/Bom` — The Full BOM Assembly

```csharp
// BomService.cs — GetBom (assembles 6 data sources)
public BomDto? GetBom(int buildRecordId) {
    var bom = bomRepository.GetBom(buildRecordId);
    if (bom == null) return null;

    return BomDto.Create(
        bom,
        ecmRepository.GetEcmData(buildRecordId),          // ECM artifact info (if ECM-integrated)
        orbitRepository.GetOrbitData(buildRecordId),       // orbit-specific packaging metadata
        bomRepository.GetExports(buildRecordId),           // export artifacts (shipping to customers)
        bomRepository.GetSymbols(buildRecordId),           // debug symbol files
        bomRepository.GetWhitelistExclusions(buildRecordId) // files excluded from BOM policy
    );
}
```

### 3.3 `GET /api/Bom/Dependencies/{buildRecordId}` — Cross-Build Dependency Graph

```csharp
// BomService.cs — GetBuildDependencies
public BuildDependenciesDto GetBuildDependencies(int buildRecordId) {
    return BuildDependenciesDto.Create(
        bomRepository.GetArtifactoryDependencies(buildRecordId),  // pulled from Artifactory
        bomRepository.GetOrbitDependencies(buildRecordId),        // consumed Orbit build outputs
        bomRepository.GetUpstreamOrbitDependencies(buildRecordId),// builds this one depends on
        ecmRepository.GetEcmDependencies(buildRecordId),          // ECM-sourced deps
        bomRepository.GetGitCheckouts(buildRecordId)              // git repos checked out during build
    );
}
```

**Why this matters for QA:** When a build fails and you need to know which component version it used, `GetBuildDependencies` gives you the exact upstream build IDs. This enables reproducibility analysis.

---

## 4. SigningController & SigningService — Signing Config Resolution

**File:** `Controllers/SigningController.cs`, `Services/impl/SigningService.cs` (251 lines)

### 4.1 The Three-Key Config Lookup

The signing step in pipeline-common calls `GET /api/Signing/Config` with three parameters: `type`, `config`, and `customCert`. The service performs an exact three-key match:

```csharp
// SigningService.cs — GetConfig (the critical lookup)
public SigningConfigDto? GetConfig(string type, string config, string? customCert) {
    customCert = customCert ?? string.Empty;  // null → "" for the lookup
    return signingRepository
        .GetTypeConfigs(c =>
            c.Type.Name == type &&
            c.Config.Name == config &&
            c.Config.CustomCert == customCert)  // exact match, "" if omitted
        .Select(c => SigningConfigDto.Create(c.Config, c.Certificate, c.Type, c.Service))
        .SingleOrDefault();  // null if not found — caller handles the miss
}
```

**What each key means:**
- `type` → the signing platform type (e.g., `"sha2"`, `"mac"`, `"linux_kernel"`)
- `config` → the specific configuration name within that type (e.g., `"CURRENT"`, `"LEGACY"`)
- `customCert` → an override certificate name (e.g., `"fireeye"`, `"trellix"`). If omitted or null, the lookup uses `""` — meaning "default cert for this type+config"

**Real-world example (from signing.groovy usage):**
```groovy
// pipeline-common/vars/signing.groovy calls:
GET /api/Signing/Config?type=sha2&config=CURRENT&customCert=      // Windows SHA2, default cert
GET /api/Signing/Config?type=mac&config=CURRENT&customCert=fireeye // Mac, fireeye cert
GET /api/Signing/Config?type=linux_kernel&config=CURRENT           // Linux kernel modules
```

### 4.2 `GET /api/Signing/All` — Full Signing Data in One Call

The Radar UI uses this instead of individual lookups:
```csharp
// SigningService.cs — GetAll
public AllSigningDataDto GetAll() =>
    AllSigningDataDto.Create(
        signingRepository.GetCertificates().Select(CertificateDto.Create),
        signingRepository.GetTypeConfigs(c => true)
            .Select(c => FlatSigningConfigDto.Create(c.Config, c.Certificate, c.Type)).ToList(),
        signingRepository.GetServices().Select(s => SigningServiceDto.Create(s)).ToList(),
        signingRepository.GetTypes().Select(t => SigningTypeDto.Create(t.Type, t.Service)).ToList()
    );
```

Returns all 4 signing tables in one API call: certificates, type configs (the resolved combos), signing services (remote signing endpoints), and signing types.

### 4.3 `IsHostedOnValid` — The "hostedOn" Whitelist

```csharp
// SigningService.cs
public bool IsHostedOnValid(string hostedOn) {
    return new List<string> { "windows", "osx", "linux" }.Contains(hostedOn);
}
```

This is a hardcoded whitelist. If your signing config references an OS not in this list, it will be rejected. The allowed values are exactly `windows`, `osx`, `linux` (all lowercase). This is called by the controller before persisting a new signing service.

### 4.4 CRUD Endpoints

All CRUD endpoints follow an identical pattern — thin controller → thin service → repository. No business logic beyond the `IsHostedOnValid` check:

| Resource | Create | Update | Delete |
|---|---|---|---|
| Certificate | `POST /api/Signing/Certificate` | `PUT /api/Signing/Certificate/{id}` | `DELETE /api/Signing/Certificate/{id}` |
| SigningType | `POST /api/Signing/Type` | `PUT /api/Signing/Type/{id}` | `DELETE /api/Signing/Type/{id}` |
| SigningService | `POST /api/Signing/Service` | `PUT /api/Signing/Service/{id}` | `DELETE /api/Signing/Service/{id}` |
| SigningTypeConfig | `POST /api/Signing/Config` | `PUT /api/Signing/Config/{id}` | `DELETE /api/Signing/Config/{id}` |

---

## 5. ProvisioningService — Jenkins Server Lifecycle

**File:** `Services/impl/ProvisioningService.cs`

### 5.1 `ProvisionServer` — Full Flow

```csharp
// ProvisioningService.cs — ProvisionServer (condensed, ~90 lines)
public async Task<ServerDto> ProvisionServer(ProvisionProductModel model, string username) {

    // 1. Validate template name + version against live template list
    var templates = apiUtils.GetVmTemplates();
    if (!templates.Any(t => t.Name == model.TemplateName && t.Snapshots.Contains(model.TemplateVersion)))
        throw new BadRequestException("Requested template is not valid.");

    // 2. Validate VM size against product's MaxVmsize ceiling
    //    Uses "promote state" as a proxy for size ordering — the enumerate with higher
    //    PromotionState is a larger VM
    var maxVmSize = vmSizes.Single(v => v.Text == product.MaxVmsize);
    var selectedVmSize = vmSizes.Single(v => v.Text == model.VMSize);
    if (maxVmSize.PromotionState < selectedVmSize.PromotionState)
        throw new BadRequestException($"The maximum VM size allowed is '{product.MaxVmsize}'.");

    // 3. If product already has a server and we're activating the new one:
    //    auto-destroy the existing server first
    var existingServer = productService.TryGetServer(product.ProductId);
    if (existingServer != null && model.Active) {
        var status = provisioningRepository.GetServerStatus(existingServer.ServerId);
        if (!new[] { "ready", "error" }.Contains(status))
            throw new InvalidServerStatusException(status);  // can't destroy mid-provision
        await DestroyServer(existingServer.ServerId, username);
    }

    // 4. Generate VM name: "orbit-jenkins-{productShortName}-{yyyyMMddHHmmss}"
    var vmName = "orbit-jenkins-"
        + product.ProductShortName.Replace(" ", "").Replace("_", "-").ToLowerInvariant()
        + "-" + timeProvider.GetUtcNow().ToString("yyyyMMddHHmmss");

    // 5. Create server record in DB (status starts as "Requested")
    var id = provisioningRepository.CreateServer(new Server {
        VmName = vmName, VmSize = selectedVmSize.Text, ServerImageType = model.TemplateName,
        ServerImageVersion = model.TemplateVersion, CreatedBy = user.Id,
        CreatedOn = timeProvider.GetUtcNow(), ProductId = product.ProductId,
        Active = model.Active
    });

    // 6. Get a Radar JWT token for the product's service account
    //    (this token is embedded in the Jenkins master's config so it can call Radar back)
    var serviceAccount = membershipService.GetServiceAccountForProduct(product);
    var token = tokenService.GetToken(serviceAccount.Id, serviceAccount.Username, true);

    // 7. Publish PROVISION message to RabbitMQ (fire-and-forget)
    await messageQueue.ProvisionServerAsync(
        trace.GetTraceId(), id, vmName, product.ProductShortName, product.ProductId,
        selectedVmSize.Text, token.Token, "PROVISION",
        model.TemplateName, model.TemplateVersion, model.Active);

    return productService.GetServerByProduct(product.ProductId);
}
```

**Advanced — Design notes:**
- `timeProvider.GetUtcNow()` is used instead of `DateTime.UtcNow` to support unit testing (injected clock).
- The VM name is deterministic from the timestamp — if two provision requests come in within the same second, the second will fail at GCP with a duplicate name conflict. In practice this is rare (product teams don't provision in parallel).
- The Radar token embedded in the Jenkins master config has a **10-year expiry** — this is the service account JWT duration. It is stored in the Jenkins master's credential store via configure.py during the provisioning flow.

### 5.2 `DestroyServer` — Full Teardown

```csharp
// ProvisioningService.cs — DestroyServer
public async Task DestroyServer(int id, string username) {
    var server = provisioningRepository.GetServer(id);
    if (string.IsNullOrEmpty(server.VmName))
        throw new BadRequestException("Cannot destroy — VM name not known yet.");

    // 1. Set status to "Terminating"
    UpdateServerStatus(new ProvisioningStatusModel { Id = id, Status = "Terminating" });

    // 2. Put Jenkins into maintenance mode (groovy script via Jenkins REST API)
    var script = fileUtils.ReadFile("Scripts/TerminateInstance.groovy");
    jenkinsService.Execute(product.ProductShortName, script);

    // 3. Cancel all in-progress builds for this product
    var cancelledBuilds = buildService.CancelAllBuildsForProduct(product);

    // 4. Free NPS leases for all cancelled builds (prevent orphaned build nodes)
    cancelledBuilds?.ToList().ForEach(b => apiUtils.NpsFreeLease(b.BuildRecordId));

    // 5. Evict product from reverse-proxy cache (stop routing traffic to this server)
    reverseProxyService.EvictProductFromCache(product.ProductShortName);

    // 6. Delete server record from DB
    provisioningRepository.DeleteServer(id);

    // 7. Publish DESTROY message to RabbitMQ (orbit-provisioner terminates the GCP VM)
    await messageQueue.DestroyServerAsync(trace.GetTraceId(), id, server.VmName);
}
```

**Critical:** Step 4 (NPS lease freeing) happens before step 7 (GCP VM destroy). If NpsFreeLease fails (network error), the lease remains until NPS's own timeout mechanism reclaims it. This is a known leak path.

### 5.3 `Activate` — Standby to Active

The `Activate` method is called when a product has multiple servers (e.g., standby + active) and needs to switch the active one:

```csharp
// ProvisioningService.cs — Activate
public async Task Activate(int serverId, int productId, string username) {
    // 1. Destroy all OTHER servers for this product (hard policy: one active server)
    var allServers = provisioningRepository.GetServersByProductId(productId);
    foreach (var otherServer in allServers.Where(s => s.Id != serverId)) {
        await DestroyServer(otherServer.Id, username);
    }
    // 2. Mark this server as active
    provisioningRepository.ActivateServer(serverId);
}
```

**`UpdateServerStatus` — Status update guard:**
```csharp
// Only updates if something actually changed (prevents spurious DB writes from orbit-provisioner callbacks)
public void UpdateServerStatus(ProvisioningStatusModel model) {
    var server = provisioningRepository.GetServer(model.Id);
    if (server == null) throw new NotFoundException("server", model.Id);
    if (server.Status != model.Status
        || server.Ip != model.IpAddress
        || server.VmName != model.VmName) {
        provisioningRepository.UpdateServer(model);
    }
}
```

---

## 6. The Validator System — Config-Driven Input Validation

### 6.1 `MilestoneProgressionValidator`

```csharp
// Validators/impl/MilestoneProgressionValidator.cs
public class MilestoneProgressionValidator(IBuildService buildService) : IValidator {
    public string Validate(ValidatorModel model) {
        if (!buildService.CheckBuildMilestoneProgressionIsValid(
            model.CurrentBuildMilestoneId, model.NewBuildMilestoneId)) {
            var current = buildService.GetBuildMilestoneName(model.CurrentBuildMilestoneId);
            var next = buildService.GetBuildMilestoneName(model.NewBuildMilestoneId);
            return $"You cannot progress from milestone '{current}' to milestone '{next}'.";
        }
        return string.Empty;  // empty string = validation passed
    }
}
```

**Returns a string.** Empty string means pass. Non-empty string is the error message sent to the caller as a 400 response body. Every validator follows this contract.

### 6.2 `AvScanStatusMilestoneValidator`

```csharp
// Validators/impl/AvScanStatusMilestoneValidator.cs
public class AvScanStatusMilestoneValidator(IBuildService buildService) : IValidator {
    public string Validate(ValidatorModel model) {
        // Only gate if Artifactory artifacts exist
        // Builds that don't upload to Artifactory skip the AV scan gate
        if (model.BuildRecord.BuildArtifactArtifactory != null
            && !buildService.IsAvScanSuccessful(model.BuildRecord.BuildRecordId)) {
            return "The AV scan must complete successfully to proceed.";
        }
        return string.Empty;
    }
}
```

**The `BuildArtifactArtifactory != null` guard is critical.** Builds that produce no Artifactory artifacts (unit-test-only builds, doc builds, etc.) are not required to pass AV scanning. Only builds that upload artifacts get gated.

### 6.3 `ValidatorFactory` — Reflection-Based Instantiation

The factory resolves validator classes by name using reflection:
```csharp
// simplified
public IValidator CreateValidator(string className) {
    var type = Type.GetType("RadarBackend.Validators.impl." + className);
    return (IValidator)serviceProvider.GetService(type);
}
```

This means validator class names must exactly match files in `Validators/impl/`. Adding a new validator requires: (1) create the class file, (2) register in DI in `Program.cs`, (3) add the class name to `MileStoneChangeValidation` in `appsettings.json`. Zero code changes to BuildController.

---

## 7. The TriggerJob Action — Reflection-Based Parameter Assembly

**File:** `Actions/impl/TriggerJob.cs` (8.7 KB)

This is the action that fires downstream Jenkins jobs after milestone 20 (BUILD PASSED). It's the most sophisticated action in the system.

### 7.1 Full Execution Flow

```csharp
// TriggerJob.cs — Execute
public IEnumerable<ActionResponse> Execute(ActionModel model) {
    // Get all JobTriggerConfig rows for this component
    var configs = buildService.GetJobTriggerConfigs(
        model.BuildRecord.ComponentId,
        model.BuildRecord.ComponentConfigId);

    var responses = new List<ActionResponse>();
    foreach (var config in configs) {
        var response = TriggerSingleJob(config, model);
        responses.Add(response);
    }
    return responses;
}
```

### 7.2 `TriggerSingleJob` — The Full Job Trigger

```csharp
// TriggerJob.cs — TriggerSingleJob (condensed)
private ActionResponse TriggerSingleJob(JobTriggerConfig config, ActionModel model) {

    // 1. Skip if this config is for a different milestone
    if (config.BuildMilestoneId != model.BuildMilestoneId) return SkipResponse();

    // 2. Skip if the triggered job is not in "ready" state
    var jobStatus = buildService.GetBuildSystemJobStatus(config.BuildSystemJobId);
    if (jobStatus != "ready") return SkipResponse(jobStatus);

    // 3. Build the Jenkins job path: [productShortName, componentShortName, jobName, branch]
    var product = productService.GetProductById(model.BuildRecord.ProductId);
    var componentConfig = componentService.GetComponentConfigById(model.BuildRecord.ComponentConfigId);
    var job = buildService.GetBuildSystemJob(config.BuildSystemJobId);
    var jobPath = string.Join("/", product.ProductShortName, componentConfig.ShortName, job.Name, model.BuildRecord.Branch);

    // 4. Assemble job parameters using reflection dispatch
    var parameters = new Dictionary<string, string>();
    foreach (var paramValue in config.JobParameterValues) {
        var valueAsString = paramValue.JobParameterConfig.Type switch {
            "Literal" =>
                paramValue.Value,                               // hard-coded string value

            "BuildReflection" => {
                var br = buildService.GetBuildRecordByBuildRecordId(model.BuildRecord.BuildRecordId);
                GetValueFromObject(br, paramValue.JobParameterConfig.PropertyName)
            },

            "ComponentReflection" => {
                var c = componentService.getComponentById(model.BuildRecord.ComponentId);
                GetValueFromObject(c, paramValue.JobParameterConfig.PropertyName)
            },

            "ComponentConfigReflection" => {
                var cc = componentService.GetConfigByComponentId(model.BuildRecord.ComponentConfigId);
                GetValueFromObject(cc, paramValue.JobParameterConfig.PropertyName)
            },

            "ProductReflection" => {
                var p = productService.GetProductById(model.BuildRecord.ProductId);
                GetValueFromObject(p, paramValue.JobParameterConfig.PropertyName)
            },

            _ => string.Empty
        };
        parameters[paramValue.JobParameterConfig.Name] = valueAsString;
    }

    // 5. Trigger the job via Jenkins API
    jenkinsService.TriggerJob(product.ProductShortName, jobPath, parameters);

    return SuccessResponse(jobPath, parameters);
}

// Reflection helper
private string GetValueFromObject(object model, string propertyName) {
    return model.GetType().GetProperty(propertyName)?.GetValue(model)?.ToString() ?? string.Empty;
}
```

### 7.3 Parameter Types — Design Rationale

| Type | Example use | How it resolves |
|---|---|---|
| `Literal` | `ENVIRONMENT=staging` | Hard-coded string in `JobParameterConfig.Value` |
| `BuildReflection` | `BUILD_NUMBER=<BuildNumber>` | Reads property from `BuildRecord` by name |
| `ComponentReflection` | `COMPONENT_VERSION=<ComponentVersion>` | Reads property from `Component` |
| `ComponentConfigReflection` | `NODE_LABEL=<NodeLabel>` | Reads property from `ComponentConfig` |
| `ProductReflection` | `PRODUCT_SHORT=<ProductShortName>` | Reads property from `Product` |

**Why reflection?** Without it, every new parameter type would require a code change to `TriggerJob.cs`. With reflection, a product team can wire up any property of any entity as a Jenkins parameter by configuring `JobParameterConfig.PropertyName` in the database. The trade-off: runtime failure if the property name is misspelled (no compile-time check).

---

## 8. Service Layer — Common Patterns

### 8.1 Repository → Service Boundary

All services follow the same dependency injection pattern:
```csharp
public class BuildService(
    IBuildRepository buildRepository,
    IComponentRepository componentRepository,
    IProductRepository productRepository,
    IRadarConfiguration radarConfiguration,
    // ... more repositories
) : IBuildService { ... }
```

No service directly owns an `IServiceCollection` or creates objects. All cross-service calls go through injected interfaces — this is what allows the action system to call `componentService.getComponentById()` from within `TriggerJob` without circular dependencies.

### 8.2 Exception Types

Radar uses custom exceptions that map to HTTP status codes:

| Exception | HTTP Status | When |
|---|---|---|
| `BadRequestException` | 400 | Invalid input, business rule violation |
| `NotFoundException` | 404 | Entity not found by ID |
| `BuildNotFoundException` | 404 | Specific "build #{id} not found" message |
| `InvalidServerStatusException` | 409 | Server in wrong state for requested operation |
| `ForbidException` | 403 | Authorization check failed |

`ExceptionHandlingMiddleware` catches all of these and returns structured JSON error responses. Unhandled exceptions become 500.

### 8.3 `IRadarConfiguration` — Config Access Pattern

Configuration values from `appsettings.json` are accessed through a typed interface:
```csharp
// IRadarConfiguration.cs (key properties)
public interface IRadarConfiguration {
    string MileStoneChangeValidation { get; }  // validator config string
    string MileStoneChangeAction { get; }      // action config string
    string ValidVmSizeValuesDomain { get; }   // ID of the VM sizes lookup domain
    string Environment { get; }               // "prod" / "qa" / "dev"
    int RootUserId { get; }                  // the super-admin user ID
}
```

Configuration is read-once at startup and injected as a singleton. Changing `appsettings.json` requires a restart.

### 8.4 Logging Pattern

All services use `ILogger<T>` via Serilog. The custom `LogEnrichmentFilter` automatically enriches every log entry with:
- `RequestId` (from HttpContext)
- `UserId` (from JWT claim)
- `TraceId` (from `ITrace.GetTraceId()`)

The `GcpLogFormatter` serializes these as structured JSON for GCP Cloud Logging. Log query: filter by `TraceId` to see all operations from a single API call chain.

---

## 9. `GetHighLevelBuildReport` — The Build Summary API

This single endpoint powers the build summary page in the Radar UI. It aggregates 10 data sources:

```csharp
// BuildService.cs — GetHighLevelBuildReport
public HighLevelBuildReportDto GetHighLevelBuildReport(int buildRecordId) {
    var build = buildRepository.GetBuildRecord(buildRecordId);

    return HighLevelBuildReportDto.Create(
        build,
        coverityRepository.GetLatestScan(buildRecordId),         // Coverity static analysis
        verDirRepository.GetLatestScan(buildRecordId),            // VerDir results
        qwietRepository.GetLatestScan(buildRecordId),             // QwietAI SAST scan
        testResultRepository.GetSummary(buildRecordId),           // test counts (pass/fail/skip)
        codeCoverageRepository.GetSummary(buildRecordId),         // line/branch coverage %
        interOpTestRepository.GetSummary(buildRecordId),          // inter-op test results
        protexRepository.GetLatestScan(buildRecordId),            // Protex OSS license scan
        bomRepository.GetUpstreamCount(buildRecordId),            // # upstream dependencies
        bomRepository.GetDownstreamCount(buildRecordId)           // # downstream consumers
    );
}
```

The Radar UI calls this endpoint once when rendering the Build detail page. All 10 queries run sequentially (no parallelism). With a cold EF Core query cache, this can be slow for builds with large BOM dependency graphs.

---

## Quick Reference

### Error Conditions by Endpoint

| Endpoint | 400 Conditions | 404 Conditions |
|---|---|---|
| `POST /api/Build/BuildRecord` | Invalid build type, missing product | Product not found |
| `PUT /api/Build/BuildMilestone` | Validator blocked, invalid milestone name | Build not found |
| `POST /api/Bom` | BOM already exists | Build not found |
| `POST /api/Bom/Artifact` | BOM is locked | BOM not found |
| `PUT /api/Bom/Lock` | Already locked | BOM not found |
| `GET /api/Signing/Config` | — | Returns null (not 404) |
| `POST /api/Provisioning/Provision` | Invalid template, VM size too large, server mid-provision | Product not found |
| `DELETE /api/Provisioning/{id}` | VmName not yet assigned | Server not found |

### Config Format Reference

**Validator config** (`MileStoneChangeValidation` in appsettings):
```
"{promotionState},{ClassName},{buildSystem1~buildSystem2}"
// Example: "21,MilestoneProgressionValidator,orbit~nps:100,AvScanStatusMilestoneValidator,orbit~nps"
// Split by ':' to get per-validator triplets, then by ',' for the 3 fields, then by '~' for build systems
```

**Action config** (`MileStoneChangeAction` in appsettings):
```
"{priority}:{ClassName},{priority}:{ClassName}"
// Example: "420:SetRetainPermanentlyFlag,90:TriggerJob,21:Notify"
// GetMilestoneActionConfigs(promotionState) returns only the entries matching that state
```

### Key Method Signatures

```csharp
// Build lifecycle
BuildNumberDto<string> AddNewBuildRecord(AddNewBuildRecordModel model, int userId)
bool CheckBuildMilestoneProgressionIsValid(int currentMilestoneId, int newMilestoneId)
BuildRecordDto? SearchLatestBuild(string componentName, string componentVersion,
    string type, string branch, int? buildNumber, int? milestoneId, bool useExactMilestone)

// BOM lifecycle
bool DoesBomExist(int buildRecordId)
bool IsBomLocked(int bomId)
void LockBom(int bomId)   // irreversible

// Signing config
SigningConfigDto? GetConfig(string type, string config, string? customCert)  // null→"" for customCert

// Provisioning
Task<ServerDto> ProvisionServer(ProvisionProductModel model, string username)
Task DestroyServer(int id, string username)
Task Activate(int serverId, int productId, string username)
```

---

*Next: [18 — Radar UI](18-radar-ui.md) — How engineers interact with Radar: Redux state management, epic patterns, UI → API mapping.*
