# Radar — REST API Surface & UI Map

> **Corrections from radar-backend origin/development 4bc65e1 and radar-client origin/master (2026-12-14).** These override the details below and in radar-flow.md.
> - **Controller provisioning** runs in-process: `ProvisioningService` hands work to `IProvisioner`/`GcpProvisioner` as `IBackgroundWorker` jobs (PDSBUIL-3653, merged Jul 2026). The RabbitMQ to orbit-provisioner flow described below is the previous implementation.
> - **Milestone validators** live in the DB table `MilestoneValidatorConfig`. Actions come from `MilestoneActionConfig`. The appsettings config strings are gone.
> - **Data model:** `ComponentConfig` is the unversioned parent of both jobs and `Component` (one row per version). radar-flow.md shows this the other way round.
> - **Build recording:** pipeline-common `node()` posts the BOM inline at "Build started", and its finally block posts BUILD passed/failed. RTQA and higher milestones are manual.
> - **`BUILD ABORTED`:** `CanRepeatMilestoneLevel` is NULL.
> - **Controllers:** there are 35 controllers plus BaseController (`ReportController` is new).
> - **radar-client routing** uses wouter, not React Router.
> - **Vault secrets** are named `{env}/{productId}/{credentialId}`.


**Source of truth**: derived from reading `repos/radar-backend/RadarBackend/Controllers/*.cs` (36 controllers) and `repos/radar-client/src/` directly. When this file conflicts with the official docs at `docs.orbit.corp.entsec.com/radar/prod/`, the C# code wins — but flag the drift.

**How to update**: When an endpoint moves, gets added, or a field's meaning changes, edit the relevant section and bump the cross-reference. Don't try to enumerate every leaf endpoint variant — record what's load-bearing.

Cross-refs: [[orbit-architecture]] for the bigger picture, [[orbit-lifecycle]] for how builds call these endpoints in sequence.

---

## What Radar is

- **Backend**: ASP.NET Core 8 Web API, MSSQL via EF Core, lives at `radar.orbit.corp.entsec.com:8080/v1/api/`. Source: `repos/radar-backend/` ([CLAUDE.md](../../repos/radar-backend/CLAUDE.md)).
- **UI**: React 18 + TypeScript + Vite 7 + Yarn 3 PnP + Redux Observable, lives at `radar.orbit.corp.entsec.com`. Source: `repos/radar-client/`.
- **Role in Orbit**: the system of record for every build — its components, BOM, milestones, test/scan/signing results, the credentials Jenkins uses, and the topology of products/servers/jobs themselves. CDA reads Radar to know what to deploy. Validation reads Radar to know what's RTQA.

Universal identifier: **`BuildRecordID`** (integer). Almost every controller takes or returns this. Treat it as the join key across every Radar concern.

---

## Auth

Two issuance paths (both → JWT bearer token):
- `POST /v1/api/Membership/Authenticate` — interactive (LDAP user). Auto-creates user on first login.
- `POST /v1/api/Membership/AuthenticateService` — service accounts (e.g. `svcacct-orbit-build`); hashed password stored in DB; `IsServiceAccount=true`.
- `GET /v1/api/Membership/RefreshToken` — refresh, no logout needed (JWT is self-contained).
- SSO: `GET /Membership/SSOLogin` → SAML → `POST /Membership/SSOCallback` with cert verification.

**Long-lived service tokens**: the `IssueToken/` console app in radar-backend mints non-expiring JWTs for Jenkins/uploader/etc. — these are the ones in Vault as `orbit_radar_cred`.

Authorization model:
- Global groups + product-scoped groups.
- `[ProductAction]` attribute validates per-product access.
- `ROOT` group bypasses everything.
- Adding a user to a product **syncs to Jenkins** (`product_user` role).

---

## Controllers — organized by responsibility

Rather than alphabetical, this is the mental model that survives reading the code.

### Identity / Credentials

| Controller | Path | What it owns |
|---|---|---|
| `Membership` | `/v1/api/Membership/*` | Auth, JWT, users, groups, permissions, SSO. The fattest controller (~30 endpoints). |
| `Credential` | `/v1/api/Credential/*` | The **Vault** — `/All`, `/Create`, `/Update`, `/Delete`. Backed by AWS Secrets Manager. Holds `ghe_trellix_ssh`, `git_trellix_cred`, `artifactory_trellix_cred`, `shiftleft_token`, etc. |
| `User` | `/v1/api/User/*` | `/GetUsername`, `/GetId` — current-user lookups. |

### Catalog / Taxonomy

| Controller | Path | What it owns |
|---|---|---|
| `Product` | `/v1/api/Product/*` | Products: `/Create`, `/GetAllProducts`, `/GetProductByShortName`, `/Update`, `/Disable`, `/Favorite`. Server provisioning triggers Jenkins folder creation + queues orbit-provisioner. |
| `Component` | `/v1/api/Component/*` | Component configs (templates) + versions. `/ManageComponentVersion` sets the next build number. |
| `CostCenter` | `/v1/api/CostCenter/Get` | `?productShortName=X[&login=Y]` — single GET returning `CostCenterDto` (Cost_Center, Business_Group, Business_Unit). **Called by pypeline on every provision** — see the `Cost_Center: 53939` fallback in the failure-modes file. |
| `Query` | `/v1/api/Query/*` | ID ↔ short-name lookup utilities. `/ProductID`, `/ComponentID`, `/ProductLongName`, etc. |
| `Validation` | `/v1/api/Validation/*` | Existence checks: `/ProductNameValidation`, `/ComponentNameValidation`, `/ComponentVersionValidation`. |
| `Navigation` | `/v1/api/Navigation/Navigation` | Product → component → version tree for the UI sidebar. |

### Build records — the heart of Radar

`BuildController` (`/v1/api/Build/*`) is by far the busiest controller. Group its endpoints by lifecycle phase:

| Phase | Endpoints | Notes |
|---|---|---|
| **Create / lookup** | `POST /BuildRecord`, `GET /BuildRecord`, `GET /GetBuildByGuid`, `GET /BuildSearch`, `GET /BuildSearchByType`, `GET /BuildRecords`, `GET /GetBuildsByComponentForAllVersion`, `POST /GetBuildsForComponent`, `POST /GetBuildsForComponentVersion` | `POST /BuildRecord` returns `BuildRecordID`, `BuildNumber`, `PackageNumber`. The whole pipeline keys off the integer that comes back. |
| **Milestone progression** | `POST /BuildMilestone`, `GET /BuildMilestone`, `GET /BuildMilestoneHistory`, `GET /BuildMilestoneProgressions`, `GET /GetBuildMilestones`, `GET /GetLatestPromotedBuilds`, `GET /GetLatestBuildMilestones` | The promotion-state lifecycle from `Queued` (1) → `Build started` (5) → `BUILD PASSED` (20) → ... → `RTQA` (100) → `RTS` (500). See [[orbit-architecture]] for the full numeric scale. |
| **Step / log** | `POST /BuildStep`, `POST /BuildLog`, `GET /Logs`, `GET /ConsoleLog` | `ConsoleLog` **proxies to Jenkins** — Radar fetches the actual Jenkins console output. `BuildStep` is the per-stage IN_PROGRESS/SUCCESS/FAILED tracking (called by pipeline-common's `stage.groovy`). |
| **Result / Artifactory** | `POST /BuildResult`, `POST /ArtifactoryUrl`, `POST /SetS3Copied`, `POST /RetainBuildPermanently`, `POST /Note` | Final disposition + artifact link. |
| **AV / whitelist** | `POST /AvScanStatus`, `POST /RescheduleAvScan`, `POST /AntivirusDatVer`, `POST /UpdateWhitelistStatus` | AV is async — status posts back when the scan finishes. |
| **Node attachment** | `POST /Node` | Records the actual VM/container where the build ran (called from `node()` after NPS provisioning). |
| **Reports** | `GET /HighLevelBuildReport`, `GET /GetBugTrackingBuildInfo`, `GET /GetParameters`, `GET /GetBuildsWithIDsByComponentForAllVersions` | Consumed by the UI's Build Detail page. |
| **Bulk** | `POST /Create`, `POST /CleanUp` | `/Create` is the everything-at-once entrypoint that **external (non-Jenkins) build systems** use to POST a complete build record + artifacts + BOM + milestone history in one shot (the Confluence diagrams page documents this). |

### BOM — what went into the build

| Controller | Endpoints | What it owns |
|---|---|---|
| `Bom` | `/v1/api/Bom/*` | The full BOM model. `POST /Bom` (one-time creation), `POST /CodeExport` (SCM repo + commit), `POST /OrbitDependency`, `POST /EcmDependency`, `POST /ArtifactoryDependency`, `POST /SymbolTransaction`, `POST /LockBom` (lock before promotion), `POST /EcmMockMasterRecord` (CMDB linkage), `GET /BuildDependencyGraph?depth=N`, `GET /BuildDependencyTable`. |
| `Artifacts` | `/v1/api/Artifacts/Artifacts` | Pre-AV-scan artifact list (`POST` to record, `GET` after scan). Cannot update once AV scan has started. |
| `ArtifactoryInstance` | `/v1/api/ArtifactoryInstance/*` | `/GetAll`, `/GetByName` — the registry of Artifactory hosts (Trellix prod, Skyhigh, etc.). |

BOM types observed in real builds (from `bom.groovy`): `"BuildSystem Environment"` (seeded at node provision), `"Build"` (SCM info after checkout), `eCMBOM`, `protexBOM`. BOM must be locked before promoting — `POST /LockBom`.

### Test / Quality / Security results

| Controller | Path | What it owns |
|---|---|---|
| `Test` | `/v1/api/Test/*` | Unit/integration tests. `TestRecord` → `TestSuite` → `TestCaseResult` hierarchy. Results: Passed/Failed/Pending. |
| `InterOp` | `/v1/api/InterOp/*` | Interoperability / validation tests (PDS Validation territory). Same hierarchy. |
| `CodeCoverage` | `/v1/api/CodeCoverage/CodeCoverageResults` | Line/branch %, JaCoCo/Cobertura/Bullseye output. |
| `Coverity` | `/v1/api/Coverity/CoverityResults` | **Synopsys Coverity** static analysis. Per-target (Windows/Linux/etc.); one-shot insert per build target. |
| `QwietAi` | `/v1/api/QwietAi/*` | **ShiftLeft Qwiet AI** — SAST/SCA. Replaced Coverity for new scans. |
| `VerDir` | `/v1/api/VerDir/VerDirResults` | **Micro Focus Fortify VerDir** — file-integrity / digest verification. |
| `Protex` | `/v1/api/Protex/*` (Black Duck) | Open-source component scanning. |

### Build-system orchestration (Jenkins-facing)

| Controller | Path | What it owns |
|---|---|---|
| `BuildSystemJob` | `/v1/api/BuildSystemJob/*` | The CRUD for Jenkins jobs (freestyle, pipeline, mb pipeline) — Radar manages the job XML and pushes to Jenkins. `/Trigger` and `/WebhookJobTrigger` actually start builds. `/Trigger` adds an `orbitGUID` parameter for correlation. **`/WebhookJobTrigger` is `[AllowEveryone]`** — no auth, accepts job ID + branch in body. |
| `BuildSystemMappings` | `/v1/api/BuildSystemMappings/GetBuildSystemMapping` | Map external build-system project names → Radar product/component. Used by `/Build/Create` for external integrations. |
| `BuildSigning` | `/v1/api/BuildSigning/Create` | Records a single signed-file event (cert, tool, timestamp server, status). Keyed by `BuildNode`, not `BuildRecord`. **Custom `[AuthorizationFilter]`** instead of `[Authorize]`. |
| `JobTriggerConfig` | `/v1/api/JobTriggerConfig/*` | Cascading job triggers (Build → QA → Release chains). Includes `GetJobBranches` and `GetJobParameters` (proxy to Jenkins). |
| `Server` | `/v1/api/Server/*` | `/RunScript` and `/BulkRunScript` execute Groovy on the Jenkins server. `/GetScripts` lists available management scripts. Bulk runs spin up to 16 parallel threads, each with its own EF Core context. |

### Infrastructure config

| Controller | Path | What it owns |
|---|---|---|
| `Provisioning` | `/v1/api/Provisioning/*` | Jenkins **server** provisioning (not build nodes). `/Provision`, `/Destroy`, `/Reboot`, `/Reconfigure` (and `/Bulk*` variants) — all async via `IMessageQueue` to **orbit-provisioner**. `/Success` and `/Error` are the **callbacks orbit-provisioner posts back**. States: none → provisioning → configuring → ready → error → destroying. `/Templates` lists VM templates (e.g. `OrbitJenkins`). |
| `DockerImage` | `/v1/api/DockerImage/*` | Per-product Docker image catalog. `/Images`, `/Nodes`, `/Create`, `/Update`, `/Delete`. |
| `GithubInstance` | `/v1/api/GithubInstance/GetAll` | List of GHE hosts (`github.trellix.com`, etc.) with creds + proxy config. **Called on every pipeline start** to enumerate SCM servers. |
| `Proxy` | `/v1/api/Proxy/Settings` | Returns proxy host/port + bypass list (computed from `GithubInstance.UseProxy=false` and ArtifactoryInstances). |
| `BuildConfiguration` | `/v1/api/BuildConfiguration/*` | Key-value config grouped by topic. `/GetValuesForGroup?group=ORBIT_PYPELINE` is what pypeline fetches at startup. CRUD on groups + values. |
| `Signing` | `/v1/api/Signing/*` | Cert/type/service/config metadata for code signing. `/All` returns the full catalog. Configs bind type + cert + optional custom cert. |
| `Notification` | `/v1/api/Notification/*` | Per-product subscriptions to build/server/config events. |
| `Index` | `/`, `/api` | Unauthenticated info page + API-doc link. |
| `Version` | `/v1/api/Version/*` | `/Version` = Radar assembly version; `/PipelineCommon` = deployed Groovy library version (extracted from latest Jenkins template build). |

---

## High-traffic endpoint cheat sheet (observed in live builds)

The endpoints below appear in nearly every Orbit build's console log. Memorize them.

| Endpoint | Caller | When |
|---|---|---|
| `GET /BuildConfiguration/GetValues` | Jenkins controller (Groovy via `pypeline.executeOnJenkinsServer`) | Once at pipeline start |
| `GET /BuildConfiguration/GetValuesForGroup?group=ORBIT_PYPELINE` | pypeline on the build node | At pypeline init |
| `GET /GithubInstance/GetAll` | Jenkins controller | Once at pipeline start |
| `GET /CostCenter/Get?productShortName=X` | pypeline during node provision | Before each `createPod` to ePortal |
| `POST /Build/BuildRecord` | pipeline-common `radar.call()` on the build node | After node provisioning, returns `BuildRecordID` |
| `POST /Bom/Bom` (`BomType: "BuildSystem Environment"`) | `bom.initBOM()` | Immediately after build-record creation |
| `POST /Build/BuildMilestone` (`Build started`) | `radar.call()` | Marks state 5 |
| `POST /Build/Node` | `radar.createNodeRecord()` | After Jenkins SSH-connects to the provisioned node |
| `POST /Bom/CodeExport` | `git.gitMain()` → `bom.scmBOM()` | After SCM checkout, with commit SHA + branch + URL |
| `POST /Build/BuildStep` | `stage.groovy` | At every `stage(...)` boundary (IN_PROGRESS → SUCCESS/FAILED) |
| `POST /Build/BuildMilestone` (`RTQA`) | **Manually by the user pipeline** | When build passes all stages — pipeline-common does NOT auto-advance |

---

## UI → backend mapping (what fires when a user clicks)

UI lives at `radar.orbit.corp.entsec.com`. Routes are React Router v6 (top-level) + custom hash-routing for sub-tabs.

### Top-level navigation

| URL | Page | Primary API |
|---|---|---|
| `/` | Home | none (static) |
| `/Auth/SignIn` | Sign In | `POST /Membership/Authenticate` (LDAP) or SSO redirect |
| `/Admin/Users` | Users | `GET /Membership/All?productId=0` |
| `/Admin/Products` | Products | `GET /Product/GetAllProducts` |
| `/Admin/Servers` | Servers | `GET /Provisioning/Server`, `GET /Provisioning/GetActiveVMs` (UI agent guessed `/servers/all` — backend uses `Provisioning/*`; trust the backend) |
| `/Admin/Configuration` | Build config | `GET /BuildConfiguration/GetValues`, `/GetGroups` |
| `/Admin/Docker` | Docker images (global) | `GET /DockerImage/Images` |
| `/Admin/Signing` | Signing config | `GET /Signing/All` |
| `/Launchpad/...` | Product/component/version/jobs management | `GET /Product/GetAllProducts`, `GET /Build/BuildMilestone?minPromotionState=20` |
| `/Product/:p/Builds` | Builds list (per component/version) | `POST /Build/GetBuildsForComponent` or `/GetBuildsForComponentVersion` (with filter/sort/page) |
| `/Product/:p/Builds/.../Details` | Build report | `GET /Build/HighLevelBuildReport`, `GET /Build/GetParameters`, `GET /Build/BuildMilestoneProgressions` |
| `/Product/:p/Builds/.../Dependencies` | BOM viewer | `GET /Bom/BuildDependencyTable`, `GET /Bom/BuildDependencyGraph?depth=N` |
| `/Product/:p/Builds/.../Coverity` / `QwietAi` / `Coverage` / `InterOp` / `VerDir` / `Protex` | Per-tool result tabs | `GET /{Tool}/{Tool}Results?BuildRecordId=X` |
| `/Product/:p/Server` | Provision/manage product's Jenkins | `Provisioning/*` CRUD |
| `/Product/:p/Vault` | Credential manager | `GET /Credential/All`, `POST /Credential/Create/Update/Delete` |
| `/Product/:p/Triggers` | Build triggers | `JobTriggerConfig/*` CRUD |
| `/Product/:p/Jobs` | Jenkins jobs | `BuildSystemJob/*` CRUD |
| `/Product/:p/Permissions` | Product-scoped users | `GET /Membership/All?productId=X` |
| `/Product/:p/Notifications` | Subscriptions | `Notification/*` |

### UI architecture quick facts

- **Redux Observable** (not thunks) — every HTTP call goes through `ajaxGetEpicFactory` / `ajaxPostEpicFactory`. The `requestFactory` prepends `VITE_API_SERVER` and injects `Authorization: Bearer <token>` from the `AuthToken` cookie (`Domain=.orbit.corp.entsec.com`).
- **Yarn 3 PnP**: `node_modules` does not exist — `.pnp.cjs` resolves modules. `npm install` will break the build. CI uses `yarn install --immutable --immutable-cache`.
- **Vite build**: `yarn create-build` → splits into `highcharts`, `vendor`, and app chunks → served by nginx in a Docker container.
- **Hash routing for sub-tabs**: the Build Details page's tab strip (Details / Milestones / Dependencies / …) is `#hash` based, not URL-path based. Don't try to deep-link to a tab via React Router.
- **Re-render hygiene**: components pull narrow Redux slices (e.g. `state.builds.fetching` separate from `state.builds.data`) so a table refresh doesn't re-render the page chrome.

---

## Cross-cutting patterns

- **Async via message queue**: Provisioning (`/Provision`, `/Destroy`, `/Reboot`, `/Reconfigure` + `/Bulk*`) → `IMessageQueue` → **orbit-provisioner** (C#). Provisioner calls back to `POST /Provisioning/Success` or `/Error` with status + IP.
- **External-service proxies**: `Build/ConsoleLog` → Jenkins; `Server/*` → Jenkins script console; Coverity/QwietAi/VerDir push results in (Radar stores; doesn't pull). `Credential/*` → AWS Secrets Manager (Radar stores key names; AWS holds the actual secret).
- **No CD**: deployments to DEV/QA/Prod are manual by the Radar team after PR approval (per `radar-backend/CLAUDE.md`).
- **EF migrations required** for any `BaseContext` model change (CI runs `dotnet ef migrations bundle`).
- **Two DBs**: `Radar` and `RadarTaxonomy`.

## Drift / gaps to verify

- `radar-client` agent referenced `/v1/api/User/Login` and `/servers/all`/`/notifications` — these don't match the C# controllers (`Membership/Authenticate`, `Provisioning/*`, `Notification/*`). Either the UI uses a thin client-side facade with different names, or the agent inferred from stale code. **Trust the backend until verified**; spot-check the UI's `epics/` directory if you need to fix a UI bug.
- `Protex` controller exists but I haven't seen it called in real logs — confirm whether it's still active.
- `/v1/api/Build/RescheduleAvScan` and `/RetainBuildPermanently` are admin/ops endpoints — they don't appear in the standard build flow.

<!-- BEGIN-GENERATED-DEEPDIVES -->

---

# Deep dives (auth, data model, Jenkins linkage, job creation)

_Generated: 2026-06-10T06:17:47Z by `build-radar-api-deep-dives.ps1` from `state/radar-api-research.json`. Source: `learn-radar-api-deep` workflow (4 parallel research agents over `repos/radar-backend`). Idempotent - re-running this script replaces the block between the BEGIN/END markers._

## Headline: Radar API vs Jenkins for Jenkinsfile-path discovery

**Use Radar.** Radar is the source of truth for every job's Jenkinsfile path - `BuildSystemJobController.Create` writes `ScmScriptPath` to the DB before pushing the XML to Jenkins, so the DB value drives Jenkins, not the reverse.

### The fast path (recommended)

```
1. Auth once: POST /v1/api/Membership/AuthenticateService
   -> returns { Token, Expiry }. Better: use the 10-year service-account token already in Vault as orbit_radar_cred.

2. List products: GET /v1/api/Product/GetAllProducts
   -> returns [{ ProductId, ProductShortName, ... }, ...]

3. Per product: GET /v1/api/BuildSystemJob/GetBuildSystemJobsByProductId?productId=N
   -> returns [{ ProductShortName, ComponentConfigShortName, Name, Type (pipeline|mb pipeline),
              ScmProvider, RepoOwner, RepoName, ScmScriptPath, ScmIncludes, ScmExcludes,
              GithubInstance (CloneUrl+Domain), Url (full Jenkins folder URL), Active }, ...]

   Construct repo URL: string.Format(githubInstance.CloneUrl, githubInstance.Domain, RepoOwner, RepoName)
   Construct GHE blob URL: https://<domain>/<owner>/<repo>/blob/<branch>/<ScmScriptPath>
```

All header: `Authorization: Bearer <jwt>`. The Authorization header beats the `AuthToken` cookie - `UseAuthentication` reads the header.

### Comparison

| Approach | Calls per product (avg) | Latency | Source of truth? | Returns SCM info? | Auth |
|---|---:|---|---|---|---|
| Crawl Jenkins (current `jenkins-job -Action config`) | N folders x M components x K jobs (XML parse each) | multi-second per product | derived (XML written by Radar) | yes (in config.xml) | per-instance API token |
| Radar API | 1 + ProductCount (cache products) | sub-second per call | yes - DB write happens BEFORE Jenkins XML push | yes (one JSON field per job) | one Bearer token, all products |

For our 15-job catalog earlier: Jenkins crawl took ~29 min / 1.4M tokens (workflow). Radar would take ~2 HTTPS calls + a filter, sub-second total.

### Caveats - when Jenkins is still the right call

- Live build status, console logs, failed steps - Radar does not own these; always go to Jenkins.
- Live discovered branches on a multibranch job - `ScmScriptPath` is per-job (constant), but the active branch list is discovered at Jenkins runtime. Use `GET /v1/api/JobTriggerConfig/GetJobBranches?id=...` (which itself proxies to Jenkins) if you need the live list.
- Jobs created out-of-band in Jenkins (not via Radar API) - will not appear in Radar at all. For our 15-job catalog the `Orb_Func_Tests/linux,windows` (orbit-test-jobs repo) and `DockerImageUploadARM` (anurag-pattanayak/orbit-docker personal fork) are suspect - verify before relying purely on Radar.
- `BuildSystemJobRepository.GetJobs` filters by `GithubInstance.Active && Product.Active==1 && ComponentConfig.Active==true` - disabled records are silently hidden. Fine for active QA surface, wrong for forensics on disabled jobs.
- No single "all jobs everywhere" endpoint - must enumerate per product. If this becomes hot-path, lobby for `GET /api/BuildSystemJob/GetAll`.

## Auth and Token Flow (deep)

### Summary

Radar's authentication is JWT bearer end-to-end. Three issuance paths exist and all converge on `TokenService.GetToken(...)` which mints an HS256-signed `JwtSecurityToken` with issuer `radar`, signed by the base64 `JWT_SECRET` env var. The JWT carries exactly three claims — `ClaimTypes.NameIdentifier` (user id, integer-as-string), `ClaimTypes.Name` (username), and `ClaimTypes.Sid` (a random "uid" per token, used to identify/revoke individual tokens). There are no role/permission/product claims inside the JWT — authorization is resolved at request time by joining the user id against `Groups`, `GroupPermissions`, `ProductGroup*` tables (see `AuthorizationFilter` and `ProductAction`).

The three issuance paths: (1) `POST api/Membership/Authenticate` — interactive LDAP login. Body `{ "username": "...", "password": "..." }` → `AuthService.AuthenticateUserLDAP` iterates configured `LdapConfig` rows and `Bind`s; on success the user is upserted via `MembershipService.EnsureUser` then a 1440-minute (24h) JWT is returned. (2) `POST api/Membership/AuthenticateService` — service accounts whose hashed password lives in the `Users` table (`User.Password`, `User.Salt`; SHA1(password+salt) hex-lower). Same body, same response shape; service-account tokens still get a 24h expiry by this path because `IsServiceAccount` is `false` only in the user record (see TokenService:20-27 — `nonExpiring` is the `IsServiceAccount` flag from the user, so service-account users actually get a 10-year token). (3) SAML/SSO via `GET api/Membership/SSOLogin?returnUrl=<base64>` → Okta → `POST api/Membership/SSOCallback` — SAML response validated against `Saml/cert.cer`, user upserted, JWT issued AND set as cookies `AuthToken` + `ExpiryDate` on `.radar-dev.orbit.corp.entsec.com` (CookieOptions: HttpOnly=false, Secure=false, SameSite=Lax), then redirects to RelayState.

Refresh is `GET api/Membership/RefreshToken` (requires `[Authorize]` — current valid JWT) and just re-issues a new token for the same user. Logout (`POST api/Membership/LogOut`) is a literal no-op — JWTs are self-contained, the server can't invalidate them. Long-lived (10-year) service-account tokens for Jenkins/uploader are minted offline by the `IssueToken` console app — these are what live in Vault as `orbit_radar_cred`. There is no built-in anti-forgery / CSRF token; CORS is wide-open `AllowAll` in dev and locked to `https://docs.orbit.corp.entsec.com` in prod (Program.cs:103-121, 152-171), but `Authorization: Bearer` from a script is not subject to CORS preflight in the way cookies would be.

### Endpoints

| Method | Path | Purpose | Auth | Request | Response |
|---|---|---|---|---|---|
| POST | `/v1/api/Membership/Authenticate` | Interactive LDAP login. Body must be JSON. | none (`[AllowEveryone]` + no `[Authorize]`) | { "username": "<ldap-user>", "password": "<ldap-pass>" }  (case-sensitive lowercase keys — see LogInModel.cs:9,12) | 200 { "Token": "<jwt>", "Expiry": "<iso datetime UTC>" }  \| 401 { "Error": "..." } |
| POST | `/v1/api/Membership/AuthenticateService` | Service account login — password validated against SHA1(password+Salt) in the Users table. | none (`[AllowEveryone]`) | { "username": "<svc-acct>", "password": "<clear-pass>" } | Same JsonWebToken shape; 401 on user-not-found OR bad hash. |
| GET | `/v1/api/Membership/RefreshToken` | Swap a valid JWT for a fresh one (new expiry, new Sid claim). Re-uses identity from the incoming bearer. | JWT bearer (`[Authorize]`) | No body; bearer header required. | JsonWebToken (200) or 401. |
| POST | `/v1/api/Membership/LogOut` | No-op — JWTs are self-contained and cannot be server-side invalidated. Returns 204. | JWT bearer (`[Authorize]`) | Empty. | 204 No Content. |
| GET | `/v1/api/Membership/SSOLogin?returnUrl=<base64-url>` | Start SAML flow — 302 redirects to Okta with relay state. | none | Query param `returnUrl` (base64). Required. | 302 Redirect to Okta SSOLoginUrl. |
| POST | `/v1/api/Membership/SSOCallback` | Okta posts back here as form-data. Validates SAML against `Saml/cert.cer`, upserts user, mints JWT, sets `AuthToken` and `ExpiryDate` cookies on the CookieDomain, then redirects to RelayState (base64-decoded) or RadarConfiguration.RadarClientUrl. | none (validated by SAML signature) | form fields: SAMLResponse=<b64>, RelayState=<b64 url> | 302 Redirect; cookies set Set-Cookie: AuthToken=<jwt>; Domain=.radar-dev.orbit.corp.entsec.com; SameSite=Lax |
| GET | `/v1/api/Membership/LoggedInUserPermissions` | Returns `{ isRoot, global:[perm-strings], productGroups:[{name, permissions, productIds}] }`. Useful for a script to discover what it's allowed to do. | JWT bearer (`[Authorize]`) | No body. | UserPermissionsDto with global + product-scoped permissions. |
| GET | `/v1/api/Membership/Permissions` | Reflects over the assembly and lists every controller/method that has `[HttpPost]` — the universe of permission strings. Format `controllername/methodname` lowercase. | JWT bearer (`[Authorize]`) | No body. | ["membership/authenticate", "membership/group", ...] |

### Data model

**User (`Users (RadarBackend/Models/Entities/User.cs:9-54)`)**
- Fields: `Id (int, PK)`, `Username (nvarchar(50), unique)`, `Password (nvarchar(150), nullable — SHA1 hex of password+Salt for service accounts; null for LDAP-only users)`, `Salt (nvarchar(30), nullable)`, `Email, Wwid, CostCenter, BusinessUnit, BusinessGroup`, `IsServiceAccount (bool — drives 10-year vs 24h token expiry in TokenService.cs:22-24)`, `Active (bool)`, `LastLogin (datetime)`
- GroupUserUsers → GroupUser → Group → GroupPermissions (global permissions)
- ProductGroupUserUsers → ProductGroupUser → ProductGroup → ProductGroupPermissions (per-product)
- ProductServiceAccounts → Product (when this user is the product's service-account)

**LogInModel (`RadarBackend/Models/Local/Security/LogInModel.cs`)**
- Fields: `username (string, required, non-empty)`, `password (string, required, non-empty, [MaskValueInLogs])`
- Used by both Authenticate and AuthenticateService

**JsonWebToken (`RadarBackend/Models/Local/Security/JsonWebToken.cs`)**
- Fields: `Token (string)`, `Expiry (DateTime UTC)`
- Returned by all three auth endpoints

**JWT claims (`RadarBackend/Services/impl/TokenService.cs:51-57`)**
- Fields: `iss = "radar"`, `ClaimTypes.NameIdentifier = user id (int, stringified) — read back by ClaimHandler.GetLoggedInUserId()`, `ClaimTypes.Name = username — read by ClaimHandler.GetLoggedInUsername()`, `ClaimTypes.Sid = random per-token uid (a 'unique token identifier' for tracking, see IssueToken/Program.cs:51) — read by ClaimHandler.GetTokenId()`, `exp = UtcNow + 1440 min (interactive) OR UtcNow + 10 years (IsServiceAccount=true)`, `NO 'aud' validation, NO roles/product claims`
- Signed HS256 with base64(env JWT_SECRET) via SymmetricSecurityKey

**Group / GroupUser / GroupPermission (`RadarBackend/Models/Entities/Group.cs + linked join tables`)**
- Fields: `Group.Name (the magic value 'ROOT' is the all-bypass group — checked at AuthorizationFilter.cs:28)`, `GroupPermission.Permission (string like 'membership/authenticate', set by AddPermissionsToGroup endpoint)`
- User —1:N→ GroupUser —N:1→ Group —1:N→ GroupPermission

**ProductGroup / ProductGroupUser / ProductGroupPermission (`RadarBackend/Models/Entities/ProductGroup*.cs`)**
- Fields: `ProductGroupUser binds (user, product, productGroup) — the per-product membership`, `ProductGroupPermission.Permission — same string format as global permissions but scoped`
- Used by ProductAction.cs:46-49 to authorize per-product mutating endpoints

**LdapConfig (`RadarBackend/Repositories/ILdapConfigRepository.cs + entity`)**
- Fields: `LDAP server URL/bind creds and a mapping table LdappropertiesMappings used to project LDAP attrs → UserModel`
- Iterated in order by AuthService.cs:31-48 — first successful bind wins

**AuthenticationConfiguration (`RadarBackend/Configuration/AuthenticationConfiguration.cs (bound from appsettings.json:12-22 'Authentication' section)`)**
- Fields: `CookieDomain (.radar-dev.orbit.corp.entsec.com)`, `SSOLoginUrl (trellix.okta.com)`, `SSORadarCallback (radar-dev.orbit.corp.entsec.com)`, `IsSignupEnabled, OrbitServiceAccountName/Password`, `EntsecLdapCredential, OktaLdapCredential — used by LDAP bind`
- Injected into MembershipController + BackendHelper

**RadarConfiguration (`RadarBackend/Configuration/RadarConfiguration.cs (Radar section)`)**
- Fields: `TokenExpirationTime (minutes; default 1440 in appsettings.json:61)`, `Environment (drives the dev-token-print + AllowAll CORS in Program.cs:152-171)`
- Used by TokenService for interactive expiry

### Flow (ordered)

- 1. Client POSTs `{username, password}` JSON to `https://radar.orbit.corp.entsec.com:8080/v1/api/Membership/Authenticate` (`MembershipController.Authenticate`, MembershipController.cs:48-70). `[AllowEveryone]` skips the `AuthorizationFilter` POST gate (BaseController.cs:7, AllowEveryone.cs).
- 2. `ValidateModelFilter` ensures both fields non-empty (LogInModel.cs:6-14; password also tagged `[MaskValueInLogs]`).
- 3. `AuthService.AuthenticateUserLDAP(username, password)` fetches all `LdapConfig` rows via `ILdapConfigRepository.GetLdapConfigs()` and iterates them (AuthService.cs:28-50). For each, `LdapConnectionWrapper.Authenticate(...)` does an LDAP bind; first success wins, returning a `UserModel` projected from the LDAP attribute mapping.
- 4. If no LDAP succeeded, controller throws `UnauthorizedException(username)` → 401 `{Error: ...}` via `ExceptionHandlingMiddleware`. Otherwise…
- 5. `MembershipService.EnsureUser(username, email, wwid, costCenter, businessGroup, businessUnit)` upserts the `Users` row — first-time logins auto-create.
- 6. `TokenService.GetToken(user.Id, user.Username, user.IsServiceAccount)` (MembershipController.cs:69) builds the JWT: reads `JWT_SECRET` env var, base64-decodes it into a `SymmetricSecurityKey`, signs HS256, sets `expires` to `UtcNow + RadarConfiguration.TokenExpirationTime` minutes (default 1440 = 24h) — UNLESS the user's `IsServiceAccount=true`, in which case the token is non-expiring (10 years; TokenService.cs:20-27).
- 7. Claims emitted: `NameIdentifier=<userId>`, `Name=<username>`, `Sid=<randomString>` (TokenService.cs:51-57). NO roles, NO product list — authorization is computed per-request against the DB.
- 8. Response body: `{ "Token": "<jwt>", "Expiry": "2026-06-11T...Z" }` (JsonWebToken.cs).
- 9. Client stores the token (the Radar UI stores it as cookie `AuthToken` with the SAML callback flow, MembershipController.cs:783; scripts hold it in memory).
- 10. For every subsequent call, client sends `Authorization: Bearer <jwt>` header. `app.UseAuthentication()` (Program.cs:175) runs the JWT-bearer handler configured in Program.cs:78-100 — validates signing key, issuer (`radar`), lifetime; clock skew 0; audience NOT validated.
- 11. `app.UseAuthorization()` (Program.cs:176) applies `[Authorize]`/`[AllowAnonymous]` policy gates. Membership controller actions without `[AllowEveryone]` carry `[Authorize]` directly.
- 12. For POSTs, `BaseController`'s class-level `[AuthorizationFilter]` (BaseController.cs:7, AuthorizationFilter.cs:14-62) runs: computes permission = `<ControllerName>/<MethodName>`, checks if the calling user is in `ROOT` group (free pass), else checks `GroupPermissions` table for any matching group the user is in. Marks `HttpContext.Items["Authorized"]=true` on success; `ForbidResult()` (403) on miss.
- 13. If the action also has `[ProductAction]` (ProductAction.cs), an additional per-product check runs: extracts `productId` from body/query/route via the `AuthorizationArgumentsType` enum, then checks `ProductGroupUser` join — fails 403 if not in any matching product group.
- 14. `ClaimHandler.GetLoggedInUserId()` (ClaimHandler.cs:23-26) reads `NameIdentifier` from `HttpContext.User` and `int.Parse` — what controllers use to attribute writes.
- 15. To refresh: `GET /v1/api/Membership/RefreshToken` with the existing valid bearer (MembershipController.cs:108-126). Reads username from `ClaimHandler.GetLoggedInUsername()`, calls `UpdateLastLogin`, re-issues a brand-new JWT (new `uid` claim too). No refresh-token body — the access token itself IS the refresh credential.

### Key files

- `RadarBackend/Controllers/MembershipController.cs` - All auth endpoints: Authenticate, AuthenticateService, RefreshToken, LogOut, SSOLogin, SSOCallback, LoggedInUserPermissions. (`MembershipController.cs:25 (route), 48-70 (Authenticate), 77-103 (AuthenticateService), 108-126 (RefreshToken), 131-138 (LogOut no-op), 741-786 (SSOLogin/SSOCallback + cookie set), 694-734 (LoggedInUserPermissions)`)
- `RadarBackend/Program.cs` - Wires JwtBearer (issuer `radar`, HS256, base64 key from `JWT_SECRET`), authn/authz middleware order, dev-only Swagger + CORS AllowAll. (`Program.cs:72-100 (JWT validation), 175-178 (middleware order), 158-161 (startup dev-token print)`)
- `RadarBackend/Services/impl/TokenService.cs` - Mints the JWT. Single source of truth for claim shape and expiry policy. (`TokenService.cs:20-27 (expiry decision), 42-59 (token build, claims)`)
- `RadarBackend/Services/impl/AuthService.cs` - LDAP bind via `ILdapConnectionWrapper` + SHA1(password+salt) hex for service accounts. (`AuthService.cs:16-26 (HashAndSaltPassword), 28-50 (AuthenticateUserLDAP)`)
- `RadarBackend/Models/Local/Security/LogInModel.cs` - Wire format for both Authenticate and AuthenticateService — JSON `{username, password}` (lowercase, case-sensitive — `required` modifier). (`LogInModel.cs:6-14`)
- `RadarBackend/Models/Local/Security/JsonWebToken.cs` - Response DTO `{Token, Expiry}`. (`JsonWebToken.cs:3-7`)
- `RadarBackend/Controllers/BaseController.cs` - Class-level `[AuthorizationFilter]` and `[LogEnrichmentFilter]` applied to EVERY controller via inheritance. (`BaseController.cs:6-9`)
- `RadarBackend/Filters/AuthorizationFilter.cs` - Post-JWT, per-POST coarse permission check by group membership. ROOT bypass. (`AuthorizationFilter.cs:14-62`)
- `RadarBackend/Attributes/ProductAction.cs` - Per-product fine-grained check — used on endpoints that mutate product-scoped data. Reads `productId` from request via `AuthorizationArgumentsType`. (`ProductAction.cs:16-60`)
- `RadarBackend/Attributes/AllowEveryone.cs` - Marker attribute that exempts an action from the AuthorizationFilter POST gate (still subject to JWT `[Authorize]` if applied). (`AllowEveryone.cs:3-8`)
- `RadarBackend/Security/impl/ClaimHandler.cs` - Reads NameIdentifier/Name/Sid claims out of `HttpContext.User` for downstream code. (`ClaimHandler.cs:23-44`)
- `RadarBackend/Libraries/impl/BackendHelper.cs` - `SetCookie` used by SSOCallback to drop the AuthToken cookie on the configured `CookieDomain` (.radar-dev.orbit.corp.entsec.com). (`BackendHelper.cs:324-340`)
- `RadarBackend/Models/Entities/User.cs` - User entity — fields: Id, Username (unique), Email, Password (SHA1 hash), Salt, Wwid, IsServiceAccount, Active. NO roles column — roles live in Groups join tables. (`User.cs:9-54`)
- `IssueToken/Program.cs` - CLI to mint non-expiring (10y) JWTs for service accounts. `dotnet run --project IssueToken -- --user <id> --name <name> --uid <unique-id>`. Output token gets stored in Vault as `orbit_radar_cred`. (`Program.cs:22-64`)
- `RadarBackend/appsettings.json` - `Radar.TokenExpirationTime=1440` (minutes), `Authentication.CookieDomain`, `Authentication.SSOLoginUrl=trellix.okta.com`, `Authentication.SSORadarCallback`. (`appsettings.json:12-22, 61`)

### Speed implications

For Jenkinsfile-path discovery, Radar provides several major shortcuts over scraping Jenkins directly: (1) Auth is one-shot and stateless — `POST /v1/api/Membership/AuthenticateService` with a service-account credential returns a JWT you reuse for hours/days; no per-call Jenkins crumb dance, no Basic-auth-vs-token-auth nuance. (2) The same JWT (or, better, the long-lived 10-year service token already in Vault as `orbit_radar_cred`, minted via the `IssueToken` console app) gives access to every Radar endpoint — including `BuildSystemJob/*` (which is exactly Radar's catalog of Jenkins jobs — see knowledge/radar-api.md:103) — so you can query Radar's *database* of Jenkins jobs without ever round-tripping to a Jenkins instance. (3) `LoggedInUserPermissions` lets a script self-describe what it's allowed to do before triggering, avoiding 403 surprises. (4) Because tokens carry no roles/product claims, you don't have to renew a token to gain product access — the DB join is re-evaluated on every request, so an admin adding you to a product takes effect on the next call. (5) For automation, hardest-coded knobs to bake into the script: scheme is `Bearer <jwt>` in `Authorization` header (Authorization header beats the AuthToken cookie — UseAuthentication's JwtBearer handler reads the header), and prefer the `IssueToken`-issued 10-year token from Vault so you never have to refresh. Practical sample (PowerShell):

  $body = @{username='svc-pdsval-test'; password=$env:RADAR_SVC_PASS} | ConvertTo-Json
  $resp = Invoke-RestMethod -Uri 'https://radar.orbit.corp.entsec.com:8080/v1/api/Membership/AuthenticateService' -Method POST -ContentType 'application/json' -Body $body
  $jwt = $resp.Token
  $jobs = Invoke-RestMethod -Uri 'https://radar.orbit.corp.entsec.com:8080/v1/api/BuildSystemJob/...' -Headers @{Authorization=\"Bearer $jwt\"}

Downside: Radar's `BuildSystemJob` records may lag the actual Jenkins state if a job was created out-of-band on Jenkins (Radar is the source of truth only for the jobs IT created). If Jenkinsfile *paths* on disk are the target, `BuildSystemJob` gives you the Radar-known path; you still need a Jenkins script-console call (`/v1/api/Server/RunScript`, also auth'd by the same JWT — radar-api.md:107) to get on-disk reality. So Radar shortens the discovery to one auth + one HTTP call per query, regardless of which Jenkins instance owns the job.

### Open questions / things to verify

- Are routes really served at `/v1/api/...` from the C# app or only after the reverse proxy adds `/v1`? Code uses `[Route("api/[controller]")]` (no `v1`) — only proxy config (not in this repo) would explain the live URL. A script hitting the app directly at `:8080` may need to omit `/v1`.
- What is the source of `JWT_SECRET` in prod? Program.cs:72-76 only reads the env var and throws if missing — appsettings.json doesn't carry it. Almost certainly injected via K8s secret / GCP Secret Manager, but not visible in this repo.
- Does the `Sid` (token uid) actually get persisted/revoked anywhere? IssueToken/Program.cs:21 calls it a 'unique identifier ... so that we can ... have the ability to revoke the tokens', but I found no revoke endpoint or stored list. The LogOut endpoint is explicitly a no-op (MembershipController.cs:135-138). Revocation appears to be aspirational only.
- The SSO cookie is `HttpOnly=false, Secure=false` (BackendHelper.cs:329-330). Whether that is overridden by a wrapper in prod is unclear from the code.
- How are LDAP creds for the bind itself supplied? `LdapConnectionWrapper.Authenticate(ldapConfig, username, password)` is called per-config but the wrapper implementation wasn't read; the `EntsecLdapCredential` / `OktaLdapCredential` `USERNAME|PASSWORD` pattern in appsettings.json:15,17 is probably consumed there.
- There is no anti-forgery / CSRF token registered in Program.cs. For Bearer-header scripts this is fine; for cookie-based UI calls this means a Same-Origin policy is the only protection — which combined with SameSite=Lax is probably the intended posture, but a `script POSTing` cross-site to a logged-in user's browser is not prevented in the code.


## Product / Component / Job data model (deep)

### Summary

Radar's "job" world is a 3-level taxonomy: **Product** (the team/app — e.g. ePO, MA, ENS) → **ComponentConfig** (the buildable unit's identity — e.g. "ePO Core") → **BuildSystemJob** (a concrete Jenkins pipeline that builds the component). Versioning hangs off ComponentConfig as separate `Component` rows (one per ComponentVersion), and every `BuildRecord` (the runtime record of an actual build) belongs to exactly one Product + one Component. Jobs are tied to **ComponentConfig** (the un-versioned identity), NOT to specific component versions — so a single Jenkins job builds all versions of that component. Naming is **deterministic and computed, not stored**: the Jenkins folder path is always `<productShortName>/<componentConfigShortName>/<jobName>`, spaces replaced with underscores, assembled on the fly in `JobDto.Create()` / `JobDto.GetDetails()` and in `JenkinsService.GetServerUrl()`. There is no `JenkinsPath` column on `BuildSystemJob`; the URL is rebuilt every read from `productShortName` + `componentConfigShortName` + `Name`.

What is "Jenkinsfile path" in Radar? It is **`BuildSystemJob.ScmScriptPath`** (nvarchar(1024)) — the in-repo path to the Jenkinsfile (e.g. `.orbit/ci.groovy`). The repo itself is `RepoOwner`/`RepoName` (on the job row) joined to a `GithubInstance` row (`GithubInstanceId` FK) which carries the GHE host. So Radar **does store everything you need to drive Jenkinsfile-path discovery** — repo URL pieces, script path, SCM provider, branch indexing rules — all on the `BuildSystemJob` table, with no need to hit Jenkins. The `BranchBuildStrategy` + `NoScmTriggerBranch` + `BuildOriginPR*`/`BuildForkPR*` flags fully describe how multibranch jobs scan branches.

Reads: `GET /BuildSystemJob/GetBuildSystemJobsByProductId?productId=N` returns every job under a product — flat, with embedded product/component identity + computed Jenkins URL — exactly the shape you want for a Jenkinsfile-path lookup. Writes: `POST /BuildSystemJob/Create` takes a `CreateJobModel` (componentConfigId, name, type, scmProvider, scmScriptPath, repoOwner/repoName, branchBuildStrategy, githubInstanceId), persists to the `BuildSystemJob` table, AND simultaneously calls Jenkins to create the matching folder + multibranch job XML — the two are kept in sync at write time. Schema for this area is stable: most recent touch was `20260107152201_AddComponentFilesToExclude` (added the file-exclusion whitelist on ComponentConfig); no in-flight migrations on Product/Component/BuildSystemJob.

### Endpoints

| Method | Path | Purpose | Auth | Request | Response |
|---|---|---|---|---|---|
| GET | `/v1/api/BuildSystemJob/GetBuildSystemJobsByProductId?productId=N` | Return every job under a product — the most useful endpoint for Jenkinsfile-path discovery across an entire product. One round-trip, flat result with computed Jenkins URL. | JWT [Authorize]; no [ProductAction] gate | query: productId (int) | IEnumerable<JobDto> — each row contains Id, Name, Type, ScmProvider, ScmScriptPath (Jenkinsfile path), ScmIncludes/Excludes, RepoName, RepoOwner, GithubInstance{}, ProductShortName, ComponentConfigShortName, Url (full Jenkins URL), BranchBuildStrategy, NoScmTriggerBranch |
| GET | `/v1/api/BuildSystemJob/GetBuildSystemJobs?product=X&component=Y` | Jobs for one component by string name (looks up ComponentConfig internally then defers to GetBuildSystemJobsByConfigId) | JWT [Authorize] | query: product (string), component (string) | IEnumerable<JobDto>; 404 if component not found |
| GET | `/v1/api/BuildSystemJob/GetBuildSystemJobsByConfigId?configId=N` | Jobs for one ComponentConfig by id | JWT [Authorize] | query: configId (int) | IEnumerable<JobDto> |
| GET | `/v1/api/BuildSystemJob/GetBuildSystemJobByJobId?id=N` | Single job lookup by id | JWT [Authorize] | query: id (int) | JobDto (single) |
| GET | `/v1/api/BuildSystemJob/GetBuildSystemJobIdByName?productName=X&componentName=Y&jobName=Z` | Resolve (product short, component short, job name) → BuildSystemJob.Id | JWT [Authorize] | query: productName, componentName, jobName | JobIdDto { BuildSystemJobId: int } |
| POST | `/v1/api/BuildSystemJob/Create` | Create a new Radar job AND simultaneously create the matching Jenkins folder + multibranch job XML. Will fail if the product's Jenkins server is not 'ready'. | JWT [Authorize] + [ProductAction(ComponentConfigIdInModel)] — must have permission on the product owning the ComponentConfig | CreateJobModel { ComponentConfigId, Name, Type ('pipeline'\|'mb pipeline'), ScmProvider ('git'\|'github'), ScmScriptPath, ScmDiscovery, ScmIncludes, ScmExcludes?, RepoName, RepoOwner, BuildForkTrust?, BuildOriginPRHead/Merge, BuildForkPRHead/Merge, Active, BranchBuildStrategy ('Default'\|'SkipInitialBuildOnFirstBranchIndexing'\|'SkipInitialBuildWhenGithubChecksAreSuccessful'), NoScmTriggerBranch?, GithubInstanceId } | JenkinsUrlDto { JenkinsUrl: string, Id: int } |
| POST | `/v1/api/BuildSystemJob/Update` | Update job; if Name changed, also renames the Jenkins folder; if Type changed (e.g. pipeline→mb pipeline), deletes and recreates the Jenkins job | [Authorize] + [ProductAction(BuildSystemJobIdInModel)] | UpdateJobModel (same shape as CreateJobModel + Id) | JenkinsUrlDto |
| POST | `/v1/api/BuildSystemJob/Delete` | Delete job in Jenkins AND Radar; cascade-deletes any JobTriggerConfig rows that reference it | [Authorize] + [ProductAction(BuildSystemJobIdInModel)] | DeleteByIdModel { Id } | SuccessResponse |
| POST | `/v1/api/BuildSystemJob/Trigger` | Trigger a build via Jenkins. Auto-injects an orbitGUID parameter for correlation back to the eventual BuildRecord. | [Authorize] + [AllowEveryone] — counterintuitively, this is open to any authenticated user (no product-scoped check) | TriggerBuildModel { Id, Branch?, Parameters: Dictionary<string,object> } | TriggerBuildDto { JobUrl, orbitGUID } |
| POST | `/v1/api/BuildSystemJob/WebhookJobTrigger` | Same as Trigger but parses jobId+branch out of the POST body — for external webhooks | [AllowEveryone] — UNAUTHENTICATED. Read body for jobId and branch. | form/body with jobId, branch, plus arbitrary parameters | TriggerBuildDto |
| GET | `/v1/api/Component/GetComponentConfigsByProductId?productId=N` | List every ComponentConfig (un-versioned identity) under a product — get this before drilling to jobs by config id | [Authorize] | query: productId | IEnumerable<ComponentConfigDto> |
| GET | `/v1/api/Component/GetComponentsByProductId?productId=N` | List every Component (per-version) under a product | [Authorize] | query: productId | IEnumerable<ComponentDto> |
| GET | `/v1/api/Product/GetAllProducts` | Top-level product list — entry point for tree traversal | [Authorize] | (none) | IEnumerable<ProductDto> |
| GET | `/v1/api/Product/GetProductByShortName?shortName=X` | Resolve product short-name → ProductDto (id, longName, etc.) | [Authorize] | query: shortName | ProductDto |
| POST | `/v1/api/Product/CreateJobsForProduct` | Bulk-recreate Jenkins jobs from all BuildSystemJob rows for a product (e.g. after re-provisioning the Jenkins server) | [Authorize] + product gate | ActionByProductIdModel { ProductId } | void |

### Data model

**Product (`Models/Entities/Product.cs (table: Products)`)**
- Fields: `ProductId (PK, int, column ProductID)`, `ProductLongName (nvarchar(500))`, `ProductShortName (nvarchar(500)) — the slug used in Jenkins folder paths`, `Active (int? — 1/0/NULL)`, `MaxVmsize (nvarchar(6), column MaxVMSize)`, `S3promotionState (int?)`, `ServiceAccountId (FK User.Id)`, `CanKeepNodeOnFailure (bool)`, `CostCenter / BusinessUnit / BusinessGroup (nvarchar(256))`, `ExcludeFromStats (bool)`, `Created/Updated audit fields (By/On)`
- 1:N Component (Components collection, FK Component.ProductId)
- 1:N ComponentConfig (ComponentConfigs collection, FK ComponentConfig.ProductId)
- 1:N BuildRecord (FK BuildRecord.ProductId)
- 1:N Server (FK Server.ProductId — the Jenkins server VMs)
- 1:N DockerImage, ProductGroupUser, Subscription, Favorite

**ComponentConfig (`Models/Entities/ComponentConfig.cs (table: ComponentConfig)`)**
- Fields: `Id (PK, int)`, `ShortName (nvarchar(255)) — the slug used in Jenkins folder paths between product and job`, `LongName (nvarchar(255))`, `ProductId (FK Product.ProductId)`, `Active (bool)`, `WhitelistingPromotionState (int?)`, `WhitelistingExclusions (collection of ComponentConfigWhitelistingExclusions — not persisted on this row but loaded alongside)`, `Created/Updated audit fields`
- N:1 Product (FK ProductId)
- 1:N Component (per-version rows; FK Component.ComponentConfigId)
- 1:N BuildSystemJob (FK BuildSystemJob.ComponentConfigId) — THE PARENT OF JOBS
- 1:N JobTriggerConfig
- Unique index on (ShortName, ProductId) — one ComponentConfig short-name per product

**Component (`Models/Entities/Component.cs (table: Components)`)**
- Fields: `ComponentId (PK, int, column ComponentID)`, `ComponentVersion (nvarchar(100)) — THIS is the per-version row`, `ProductId (FK Product.ProductId, column ProductID)`, `ComponentConfigId (FK ComponentConfig.Id) — links a version back to its un-versioned identity`, `NextBuildNumber (int?) — managed via /Component/ManageComponentVersion`, `Active (int?)`, `Created/Updated audit fields`
- N:1 Product, N:1 ComponentConfig
- 1:N BuildRecord (each BuildRecord points at one specific component-version)
- Note: Component does NOT own BuildSystemJobs — jobs hang off ComponentConfig so they apply across all versions

**BuildSystemJob (`Models/Entities/BuildSystemJob.cs (table: BuildSystemJob — singular)`)**
- Fields: `Id (PK, int)`, `Name (nvarchar(255)) — Jenkins job leaf name; spaces forbidden (validated)`, `Type (nvarchar(20)) — only 'pipeline' or 'mb pipeline' allowed (BuildSystemJobService.Validate, line 172)`, `ComponentConfigId (int?, FK ComponentConfig.Id) — nullable but effectively required`, `ScmProvider (nvarchar(6), nullable) — 'git' or 'github' only (Validate line 176)`, `ScmScriptPath (nvarchar(1024), nullable) — *** THE JENKINSFILE PATH IN-REPO *** (e.g. '.orbit/ci.groovy')`, `ScmIncludes (nvarchar(512)) — branch include pattern for multibranch`, `ScmExcludes (nvarchar(512), nullable) — branch exclude pattern`, `ScmDiscovery (varchar(8)) — discovery mode`, `RepoName (nvarchar(100), required)`, `RepoOwner (nvarchar(40), required)`, `GithubInstanceId (int, FK GithubInstance.Id, required) — which GHE host`, `RemoteAuthToken (nvarchar(20), nullable) — random token generated for git+pipeline jobs (line 195)`, `NoScmTriggerBranch (nvarchar(1024), nullable) — branch to use when no SCM trigger`, `BranchBuildStrategy (nvarchar(50)) — 'Default' | 'SkipInitialBuildOnFirstBranchIndexing' | 'SkipInitialBuildWhenGithubChecksAreSuccessful'`, `BuildOriginPrhead / BuildOriginPrmerge / BuildForkPrhead / BuildForkPrmerge (bool) — PR build flags`, `BuildForkTrust (nvarchar(12), nullable) — 'everyone'|'nobody'|'permission'|'contributors'`, `Active (int?, 1/0)`, `Created/Updated audit fields`, `No column for Jenkins folder path — it is COMPUTED, not stored`
- N:1 ComponentConfig (FK ComponentConfigId) — jobs live under a ComponentConfig, not under a versioned Component
- N:1 GithubInstance (FK GithubInstanceId) — provides the GHE host/credentials
- 1:N JobTriggerConfig (cascading-trigger chains)
- Unique index IX_BuildSystemJob_ShortNameProduct on (ComponentConfigId, Name) — job name unique per ComponentConfig
- No FK directly to Product — product is reached via ComponentConfig.ProductId

**BuildSystem (`Models/Entities/BuildSystem.cs (table: BuildSystems)`)**
- Fields: `Id (PK, int)`, `Name (nvarchar(50), unique — index UQ_BuildSystem_Name)`, `Description (nvarchar(100))`, `CreatedBy/At, UpdatedBy/At`
- 1:N BuildSystemsMapping
- This is a *registry* of external build systems (e.g. for non-Jenkins integrations). Not the same thing as BuildSystemJob — confusingly named. BuildSystemJob is the Jenkins-job table; BuildSystem is a small lookup of build-system types.

**BuildSystemsMapping (`Models/Entities/BuildSystemsMapping.cs (table: BuildSystemsMappings)`)**
- Fields: `Id (PK), Value, ProductName (nvarchar(50)), ComponentName (nvarchar(50)), Description`, `BuildSystemId (FK BuildSystem.Id, column BuildSystemID)`
- Maps external build-system project keys → Radar product/component names. Used by /Build/Create for external (non-Jenkins) integrations posting build records. Strings, not FKs — denormalized on purpose.

**GithubInstance (`Models/Entities/GithubInstance.cs`)**
- Fields: `Id (PK), hostname/URL, credential refs, UseProxy`
- 1:N BuildSystemJob (a job picks which GHE host). Enumerated via GET /GithubInstance/GetAll at every pipeline start.

**BuildRecord (`Models/Entities/BuildRecord.cs (table: BuildRecords)`)**
- Fields: `BuildRecordID (PK) — the universal identifier`, `ProductId (FK), ComponentId (FK) — joins to Product + Component (version)`, `BuildSystemJobName (nvarchar) — STORED as a string snapshot, not an FK; preserves the job name even if the job is renamed later (see Migrations snapshot lines 874-878)`, `BuildSystemNumber (int?) — the Jenkins build number for this record`, `BuildSystem (string), BuildSystemVersion (string) — snapshot fields`
- N:1 Product, N:1 Component, 1:N BuildMilestone, 1:N BuildStep, 1:N Bom
- BuildRecord links to the job by NAME (snapshot), not by BuildSystemJob.Id — important if you want to backtrack from a historical build to its job-definition row

**ComponentFilesToExcludeWhitelist (`Models/Entities/ComponentFilesToExcludeWhitelist.cs`)**
- Fields: `Per-component whitelist of files excluded from whitelisting/AV`
- N:1 ComponentConfig. Added in migration 20260107152201_AddComponentFilesToExclude (most recent schema change in this area).

### Flow (ordered)

- Caller wants 'every Jenkinsfile path for product X' — calls `GET /v1/api/Product/GetProductByShortName?shortName=X` first to get the productId (or already knows it).
- Caller calls `GET /v1/api/BuildSystemJob/GetBuildSystemJobsByProductId?productId={id}`.
- Controller `BuildSystemJobController.GetBuildSystemJobsByProductId` (line 79) delegates to `IBuildSystemJobService.GetJobsForProduct(productId)`.
- Service `BuildSystemJobService.GetJobsForProduct` (line 112) calls `buildSystemJobRepository.GetJobs(j => j.Job.ComponentConfig.ProductId == productId)` — a single EF query joining BuildSystemJob → ComponentConfig and filtering.
- Repository returns `IEnumerable<FlatJob>` — each FlatJob carries the BuildSystemJob row plus its Product, ComponentConfig, and GithubInstance navigation objects (FlatJob.cs).
- For each FlatJob, the service calls `JobDto.Create(job, jenkinsService.GetServerUrl(productShortName))`.
- `JenkinsService.GetServerUrl` (JenkinsService.cs:30) returns `https://<JenkinsReverseProxy>/product/<productShortName-lowercased-spaces-to-underscores>` — note the URL is derived from product name, not stored.
- `JobDto.Create` (JobDto.cs:39) copies the entity fields into the DTO (including ScmScriptPath = the Jenkinsfile path inside the repo, plus RepoOwner/RepoName/GithubInstance).
- `JobDto.Create` then builds the full Jenkins URL: `serverUrl + '/job/' + join('/job/', GetDetails(jobDto).Select(UrlEncode)) + '/'` (line 70).
- `JobDto.GetDetails` (line 87) returns the segments `[productShortName, componentConfigShortName, jobName, optional branch]` with spaces → underscores and any empty parts filtered out — this is the canonical Jenkins folder path.
- Response: a JSON array where each row contains everything you need: `ScmScriptPath` (the Jenkinsfile-in-repo path), `RepoName`+`RepoOwner`+`GithubInstance` (the repo URL pieces), `Url` (the full Jenkins job URL), and `BranchBuildStrategy`+`NoScmTriggerBranch` (which branches that job will actually scan/build).
- Total cost: one Radar HTTP call (+1 if you didn't have the productId) → no Jenkins traffic, no folder-walking. Compare to direct Jenkins, where you'd have to traverse `/api/json?tree=jobs[...]` recursively per product/component folder.

### Key files

- `RadarBackend/Models/Entities/Product.cs` - Product EF entity — PK ProductID, ProductShortName drives Jenkins folder paths and the per-product Jenkins URL (`Product.cs:11-55 (key columns) and :56-63 (Components, ComponentConfigs collections)`)
- `RadarBackend/Models/Entities/ComponentConfig.cs` - Un-versioned component identity. Owns BuildSystemJobs collection. Unique (ShortName, ProductId). (`ComponentConfig.cs:9-13 (table + indexes), :17-25 (Id/ShortName/LongName/ProductId), :43-47 (BuildSystemJobs + Components inverse-props)`)
- `RadarBackend/Models/Entities/Component.cs` - Per-version row. Carries ComponentVersion + NextBuildNumber, joins to ComponentConfig. (`Component.cs:11-35 (columns + FKs to Product and ComponentConfig)`)
- `RadarBackend/Models/Entities/BuildSystemJob.cs` - THE JOB TABLE. All SCM/repo/Jenkinsfile-path/branch-strategy data lives here. Computed Jenkins path = product/component/job, not stored. (`BuildSystemJob.cs:9-14 (table + uniqueness on ComponentConfigId+Name), :17-83 (every column including ScmScriptPath at :32, RepoName/RepoOwner at :65-68, GithubInstanceId at :76), :85-95 (FK navs)`)
- `RadarBackend/Controllers/BuildSystemJobController.cs` - Read/write API for jobs. Endpoints for list-by-product, list-by-config, create, update (with Jenkins folder rename), delete (cascades to JobTriggerConfig), trigger. (`BuildSystemJobController.cs:50-82 (GET endpoints), :89-210 (Create — line 167 builds JenkinsPath, line 200-204 calls Jenkins to create folder+job), :217-377 (Update with rename/recreate logic at 338-353), :452-475 (resolve by triplet name)`)
- `RadarBackend/Models/Output/Job/JobDto.cs` - Response shape for all read endpoints. Computes Jenkins URL from product/component/job names on every read (line 70). GetDetails() at line 87-94 is the canonical path-segment builder. (`JobDto.cs:9-35 (DTO fields), :39-72 (Create factory), :87-94 (path = [productShortName, componentConfigShortName, name, optional branch], spaces→underscores)`)
- `RadarBackend/Services/impl/BuildSystemJobService.cs` - Job service. GetJobsForProduct filters by ComponentConfig.ProductId (line 115). Validate enforces type∈{pipeline, mb pipeline} and provider∈{git, github}. (`BuildSystemJobService.cs:102-117 (GetJobsForConfig / GetJobsForProduct), :161-195 (Validate — type and SCM-provider allowlist, name must not contain spaces)`)
- `RadarBackend/Services/impl/JenkinsService.cs` - Builds the Jenkins URL. GetServerUrl = `https://<reverseProxy>/product/<productShortName-lower-with-underscores>`. Folder structure: <productShortName>/<componentShortName>/<jobName>. (`JenkinsService.cs:28-31 (URL pattern from IntegrationConfiguration.JenkinsReverseProxy), :51-72 (folder creation), :112+ (CreatePath builds multibranch XML)`)
- `RadarBackend/Models/Local/Jenkins/JenkinsPath.cs` - In-memory struct that bundles all the fields needed to render the Jenkins multibranch job XML. Constructed fresh on Create/Update — never persisted. (`JenkinsPath.cs:1-30 (full shape: ProductName, ComponentName, JobName, SCM fields, PR/Fork flags, BranchBuildStrategy)`)
- `RadarBackend/Models/Local/Job/CreateJobModel.cs` - POST body for /BuildSystemJob/Create. Declares which fields callers must supply. (`CreateJobModel.cs:5-44 (whole model — note BranchBuildStrategy is restricted to 3 values via [AllowedValues] at :40)`)
- `RadarBackend/Models/Local/Job/FlatJob.cs` - Internal struct: BuildSystemJob + Product + ComponentConfig + GithubInstance loaded together. The shape repositories return so JobDto.Create has everything it needs without a second query. (`FlatJob.cs:5-11 (4 required navigation objects)`)
- `RadarBackend/Models/Entities/BuildSystem.cs` - Lookup of external build-system *types* (not jobs). Unique on Name. Watch the naming — BuildSystem ≠ BuildSystemJob. (`BuildSystem.cs:9-41 (table + uniqueness)`)
- `RadarBackend/Migrations/RadarContextModelSnapshot.cs` - Authoritative schema snapshot. Confirms BuildSystemJob has no folder-path column and BuildRecords carry BuildSystemJobName as a snapshot string. (`RadarContextModelSnapshot.cs:874-878 (BuildSystemJobName + BuildSystemNumber on BuildRecord), :1118-1236 (BuildSystemJob full property list)`)

### Speed implications

Going through Radar is dramatically faster than crawling Jenkins for Jenkinsfile-path discovery, AND it has data Jenkins doesn't expose easily. One call to `GET /BuildSystemJob/GetBuildSystemJobsByProductId?productId=N` returns every job's `ScmScriptPath` (the in-repo Jenkinsfile path), `RepoOwner`/`RepoName` (the repo identity), `GithubInstanceId` (which GHE host — joined to `GET /GithubInstance/GetAll` for URL/credentials), and `BranchBuildStrategy` + `NoScmTriggerBranch` (the actual branches the job builds) — all from a single MSSQL query. The equivalent in Jenkins requires walking `/job/<prod>/api/json` → for each component folder `/job/<prod>/job/<comp>/api/json` → for each multibranch job `/job/<prod>/job/<comp>/job/<job>/config.xml` (XML parse) to extract the script path. Multi-second per product vs. tens-of-ms via Radar. The data is **also more authoritative**: Radar is the source of truth (Jenkins jobs are *generated from* the Radar row via `JenkinsService.CreatePath` on Create/Update) — so for any job that's been created through normal Orbit flow, the Radar value matches Jenkins. One caveat: jobs created manually via the Jenkins UI or out-of-band would not appear in Radar. For typical Orbit-managed jobs (every PDSBUIL release candidate), Radar is complete. Practical pattern for release validation: hit `GET /Product/GetAllProducts` → for each interesting product `GET /BuildSystemJob/GetBuildSystemJobsByProductId?productId=N` → filter by `ComponentConfigShortName` to find the component → read `ScmScriptPath` to know exactly which Jenkinsfile each PR-target job runs.

### Open questions / things to verify

- Confirm whether the Radar UI page `/Product/:p/Jobs` is the only consumer of `GetBuildSystemJobsByProductId` today, or whether other automation also hits it (would inform whether changing its shape is safe).
- BuildRecord stores `BuildSystemJobName` as a SNAPSHOT string (not an FK to BuildSystemJob.Id) — backtracking from a historical BuildRecord to the current job row requires `WHERE Name = ? AND ComponentConfigId = ?` lookup, and is brittle if the job was renamed. Verify whether any code currently does this join.
- Are there orphaned BuildSystemJob rows (ComponentConfigId IS NULL is permitted by the schema — `int?` on line 23)? If so, they would not appear in any product-scoped query. Worth a one-time `SELECT COUNT(*) FROM BuildSystemJob WHERE ComponentConfigId IS NULL` check before relying on the product-scoped read.
- BuildSystem (singular) + BuildSystemsMapping tables — confirmed registry-style for external (non-Jenkins) integrations via `/Build/Create`. Not used by /BuildSystemJob/* endpoints. Worth checking if any active product still routes through them, or if they're vestigial.
- JenkinsService.CreatePath (line 112+) wasn't read in full — confirm it doesn't store any Jenkins-side state that Radar would later need to read back (looks like it only POSTs XML to Jenkins and returns the resulting URL, but verify).


## Product to Jenkins Server linkage (deep)

### Summary

Radar models the Product → Jenkins-server relationship as **1:N (one Product, many Server rows)** but with the constraint that **at most one Server per Product can be Active=true at any time** (enforced by the unique composite index `IX_Servers_Active_Products` on `(ProductId, Active)`). Inactive Servers exist as standbys / decommissioned remnants. The `Server` table (`Models/Entities/Server.cs:10`) holds only the per-VM metadata — `VmName`, `Ip`, `VmSize`, `ServerImageType`/`ServerImageVersion` (the template), an integer `Status` FK to a small lookup table `ServerStatus`, an `Active` bool, a `Token`, and `ProductId`. **There is no `Url` column.** The Jenkins URL is computed at runtime in `ServerDto.Create` (`Models/Output/Servers/ServerDto.cs:39-43`) by concatenating `"https://" + IIntegrationConfiguration.JenkinsReverseProxy + "/product/" + ProductShortName.ToLower().Replace(' ', '_')`. The same logic lives in `JenkinsService.GetServerUrl` (`Services/impl/JenkinsService.cs:28-31`). The hostname is a single shared reverse proxy (`jenkins-dev.orbit.corp.entsec.com` in `appsettings.json:39`), and the path segment `/product/<slug>` is what multiplexes different products onto the right Jenkins controller — exactly matching the Orbit Jenkins topology memory.

Server rows are **not created by `Product/Create`**. `ProductController.Create` (`Controllers/ProductController.cs:55-95`) only INSERTs into Products. Servers are created lazily via `POST /api/Provisioning/Provision` (`Controllers/ProvisioningController.cs:128-131` → `ProvisioningService.ProvisionServer`, `Services/impl/ProvisioningService.cs:187-282`), which validates template/VM size, computes `VmName = "orbit-jenkins-<slug>-<utcStamp>"`, INSERTs the Server with status seeded to `"None"` by `ProvisioningRepository.CreateServer` (`Repositories/impl/ProvisioningRepository.cs:87-103`), and then publishes a `ProvisionMessage` to the RabbitMQ `provision` queue. The **orbit-provisioner** service consumes that, builds the GCP VM, and posts back to `POST /api/Provisioning/Success` (status updates) or `/Error`. The state machine progresses through statuses seeded in the `ServerStatus` table (one row per state, joined via `Server.Status` FK). A `Terminating` status was added by migration `20260413110138_AddTerminatingServerStatus.cs`. The codepaths I read explicitly check for the strings `"none"`, `"ready"`, `"error"`, `"configuring"`, `"standby"`, `"restarting"` (lower-cased compare).

For mapping a `productId` to its Jenkins URL, the canonical read endpoint is **`GET /api/Product/Server?productId={id}`** (`Controllers/ProductController.cs:287-288`) → returns `ServerDto` whose `Url` field is the computed `https://jenkins-dev.orbit.corp.entsec.com/product/<slug>`. `GET /api/Product/Servers` returns the whole fleet. `GET /api/Provisioning/Server?serverId={id}` is the by-server-id variant. Downstream, radar-backend itself uses that same URL through `JenkinsService` — it proxies console logs (`BuildController.ConsoleLog` → `JenkinsService.GetConsoleLogResponse`), triggers builds (`JenkinsService.TriggerBuild`), runs Groovy management scripts (`ServerService.RunScript` and `BulkRunScript` parallelized across products in `Controllers/ServerController.cs:60-83`), and creates/deletes folders + jobs (`JenkinsService.CreateRootFolder/CreateFolder/CreatePath/DeleteFolder/DeleteJob`). All of those call `GetServerUrl(productShortName)` per request — there is no cache of "product N is on URL X" anywhere in the backend; the URL is always reconstructed from `JenkinsReverseProxy + productShortName`.

### Endpoints

| Method | Path | Purpose | Auth | Request | Response |
|---|---|---|---|---|---|
| POST | `/api/Product/Create` | Create a Product row only. Does NOT create a Server. ServerStatus for the new product is 'none' until a Provision call is made. | [AllowEveryone] (no [Authorize] gate — caller still needs JWT via global [Authorize] policy on controller, but no product permission check) | CreateProductModel{ShortName, LongName} | IdDto{Id} |
| GET | `/api/Product/Server?productId={id}` | **This is the endpoint for productId -> Jenkins URL.** Returns the single active server for the product. Throws NotFoundException('server for product', productId) if none exists. | [Authorize] (JWT bearer) | Query: productId (int) | ServerDto{Id, ServerId, ProductId, ProductShortName, ProductLongName, TemplateName, TemplateVersion, VMSize, IP, VMName, Status (string), **Url** ('https://<JenkinsReverseProxy>/product/<slug>'), Active, CreatedOn, Logs[]} |
| GET | `/api/Product/Servers` | Get all active-product servers (no filter). Used by the /Admin/Servers UI page. | [Authorize] | (none) | IEnumerable<ServerDto> |
| GET | `/api/Provisioning/Server?serverId={id}` | Get a server by its server id (NOT product id). Returns ServerDto. Useful when you already have a serverId from a previous list call. | [Authorize] | Query: serverId (int) | ServerDto |
| POST | `/api/Provisioning/Provision` | **Creates the Server row** in MSSQL (status='None'), then publishes ProvisionMessage to RabbitMQ for orbit-provisioner. If an active server already exists and model.Active=true, destroys it first. Returns the new ServerDto. | [Authorize] + [ProductAction(ProductIdInModel,'ProductId')] — caller must be a member of an authorized product group | ProvisionProductModel{ProductId, TemplateName, TemplateVersion, VMSize, Active} | ServerDto |
| POST | `/api/Provisioning/BulkProvision` | Queues Provision for many products in a background worker. Returns 204 immediately. | [Authorize] | ProvisionProductsModel{ProductIds[], TemplateName, TemplateVersion, VMSize, Active} | 204 No Content |
| POST | `/api/Provisioning/Success` | **Callback from orbit-provisioner.** Updates Server.Status / Ip / VmName. Called multiple times across the lifecycle as the VM moves Provisioning -> Configuring -> Ready (or Standby). | [Authorize] — service-account JWT used by orbit-provisioner (no [ProductAction] gate) | ProvisioningStatusModel{Id (serverId), Status, VmName?, Ip?, Operation} | 204 |
| POST | `/api/Provisioning/Error` | **Callback from orbit-provisioner** on failure. Logs an Error row in ServerLogging and forces status='Error'. | [Authorize] | ProvisioningLogModel{Id, Operation, Message} | 204 |
| POST | `/api/Provisioning/Destroy` | Marks server 'Terminating', runs Scripts/TerminateInstance.groovy on the Jenkins server, cancels in-flight builds, frees NPS leases, evicts reverse-proxy cache, deletes Server row, queues DESTROY on RabbitMQ. | [Authorize] + [ProductAction(ServerIdInModel,'ServerId')] | ActionByServerId{ServerId} | 204 |
| POST | `/api/Provisioning/Reboot` | Validates server status=='ready', publishes restart-queue message, sets status='Restarting'. | [Authorize] + [ProductAction] | ActionByServerId{ServerId} | 204 |
| POST | `/api/Provisioning/Reconfigure` | Re-runs configure on an existing server (Standby -> CONFIGURE, Ready -> RECONFIGURE). Sets status='Configuring'. | [Authorize] + [ProductAction] | ActionByServerId{ServerId} | 204 |
| GET | `/api/Provisioning/GetActiveVMs` | Returns a list of VM names currently marked Active=true with non-null VmName. Used to reconcile against GCP. | [Authorize] | (none) | IEnumerable<string> (vmName values) |
| GET | `/api/Provisioning/Templates` | Returns the catalog of VM templates (e.g. OrbitJenkins) with their Snapshots[] and Released[] versions — input data for valid TemplateName/TemplateVersion in Provision. | [Authorize] | (none) | IEnumerable<VMTemplate> |
| POST | `/api/Server/RunScript` | Executes a named Groovy management script on the product's Jenkins (uses JenkinsService.GetServerUrl(productShortName) under the hood). Demonstrates the downstream use of the computed URL. | [Authorize] | ServerScriptModel{ScriptName, Parameters, ProductId} | JenkinsResponse |
| POST | `/api/Server/BulkRunScript` | Same as above but parallelized (MaxDegreeOfParallelism=16) across multiple ProductIds — each thread gets its own DI scope because EF Core context is not thread-safe. | [Authorize] | ServersScriptModel{ScriptName, Parameters, ProductIds[]} | IEnumerable<JenkinsResponse> |

### Data model

**Server (`RadarBackend/Models/Entities/Server.cs (table Servers)`)**
- Fields: `Id (PK int)`, `Ip (string?, 45)`, `VmName (string, 100, not null per ServerVmNameIsNotNull migration)`, `VmSize (string, 6)`, `ServerImageType (string?, 100) — VM template name`, `ServerImageVersion (string?, 50) — template snapshot/release version`, `Status (int FK -> ServerStatus.Id)`, `Active (bool) — only one per ProductId can be true`, `Token (string?, 40) — cached Jenkins API token for the service account on this server`, `ProductId (int FK -> Products)`, `CreatedBy/On, UpdatedBy/On`
- Server.ProductId -> Product.ProductId (many Server rows can exist per Product, but only one with Active=true)
- Server.Status -> ServerStatus.Id (many-to-one)
- Server.Id -> ServerLogging.Id (one-to-many log entries per server)
- Server.Id -> JenkinsScriptRecord.ServerId (script execution history)
- Unique composite index IX_Servers_Active_Products on (ProductId, Active)

**ServerStatus (`RadarBackend/Models/Entities/ServerStatus.cs (table ServerStatus)`)**
- Fields: `Id (PK int)`, `Status (string, 45) — values observed in code: None, Provisioning, Configuring, Standby, Ready, Restarting, Error, Terminating`
- 1:N to Server via Server.Status

**Product (`RadarBackend/Models/Entities/Product.cs (table Products)`)**
- Fields: `ProductId (PK)`, `ProductShortName (used as the URL slug — lower-cased, spaces -> underscores)`, `ProductLongName`, `Active (int, 1/0)`, `MaxVmsize (cap on what Provision can request)`, `ServiceAccountId (FK to User — the service account whose JWT is sent in ProvisionMessage.Token)`, `CostCenter/BusinessUnit/BusinessGroup`, `CanKeepNodeOnFailure`
- Product 1:N Servers (via inverse property Servers)
- Product 1 ServiceAccount User -> token issued by TokenService

**ServerLogging (`RadarBackend/Models/Entities/ServerLogging.cs`)**
- Fields: `Id (FK to Server.Id, NOT a surrogate PK)`, `CreatedOn`, `Type (Info/Warn/Error)`, `Operation (create/provision/configure/reboot/destroy/reconfigure/renaming/terminating)`, `Message`
- Many ServerLogging rows per Server; exposed as ServerDto.Logs

**ProvisionMessage (`RadarBackend/Models/Local/Provision/Messages/ProvisionMessage.cs (RabbitMQ payload, NOT a DB entity)`)**
- Fields: `RequestId (trace id)`, `Id (server id)`, `VMName`, `ProductName (short name)`, `ProductId`, `VMSize`, `Token (radar JWT for the product's service account)`, `Action ('PROVISION'|'CONFIGURE'|'RECONFIGURE'|'RENAME')`, `Name (template name)`, `Version (template version)`, `Active (whether this becomes the active server)`
- Published to RabbitMQ queue 'provision' by MessageQueue.ProvisionServerAsync

### Flow (ordered)

- 1. User calls POST /api/Product/Create with {ShortName, LongName}. ProductController.Create (Controllers/ProductController.cs:55) validates uniqueness + taxonomy regex, then productService.CreateProduct INSERTs into Products with Active=1. **No Server row exists yet.** GetServerStatus(productId) returns the string 'none'.
- 2. User (or the radar-client /Product/:p/Server page) calls POST /api/Provisioning/Provision with {ProductId, TemplateName, TemplateVersion, VMSize, Active=true}. The [ProductAction(ProductIdInModel,'ProductId')] filter verifies the caller is in an authorized group for this product.
- 3. ProvisioningService.ProvisionServer (Services/impl/ProvisioningService.cs:187) validates the template+version exists in apiUtils.GetVmTemplates() and that the requested VMSize is <= product.MaxVmsize. If a current active server exists, ProductService.TryGetServer returns it, status is checked against {'ready','error'}, the reverse-proxy cache is evicted, and the old server is destroyed first.
- 4. ProvisioningService builds vmName = 'orbit-jenkins-' + slug + '-' + utcTimestamp(yyyyMMddHHmmss), then ProvisioningRepository.CreateServer (Repositories/impl/ProvisioningRepository.cs:87) INSERTs into Servers with StatusNavigation = ServerStatuses['None']. It also INSERTs a ServerLogging row 'create / Info / Initialized server.'.
- 5. ProvisioningService mints a JWT via tokenService.GetToken using the product's ServiceAccount user, then MessageQueue.ProvisionServerAsync (Queue/impl/MessageQueue.cs:62) publishes a ProvisionMessage{RequestId, Id (=new serverId), VMName, ProductName, ProductId, VMSize, Token, Action='PROVISION', Name, Version, Active} to the RabbitMQ 'provision' queue. Fire-and-forget; no confirms.
- 6. **orbit-provisioner** (external repo) consumes the queue, runs Terraform/GCP API to build the GCP VM, allocates an IP, runs configure.py on the new VM (which sets up Jenkins controller as path-multiplexed under /product/<slug> on the shared reverse proxy), and calls back to radar-backend.
- 7. Provisioner calls POST /api/Provisioning/Success at multiple lifecycle points with {Id, Status, VmName?, Ip?, Operation}. ProvisioningService.UpdateServerStatus (Services/impl/ProvisioningService.cs:78) calls ProvisioningRepository.UpdateServerStatus which UPDATEs the Server row: sets Ip, VmName, and looks up the new ServerStatus row by Status string. Typical sequence: None -> Provisioning -> Configuring -> Ready.
- 8. On any failure, provisioner calls POST /api/Provisioning/Error with {Id, Operation, Message}. ProvisioningController.Error (Controllers/ProvisioningController.cs:67) logs to ServerLogging then forces status='Error'.
- 9. Once status is 'Ready', the Server is queryable via GET /api/Product/Server?productId=N. ProductService.GetServerByProduct -> TryGetServer (Services/impl/ProductService.cs:276) queries FlatServer WHERE Product.Active=1 AND Server.Active=true, then projects via ServerDto.Create.
- 10. ServerDto.Create (Models/Output/Servers/ServerDto.cs:25) constructs Url at runtime: 'https://' + IIntegrationConfiguration.JenkinsReverseProxy + '/product/' + ProductShortName.ToLower().Replace(' ', '_'). Returns the full DTO including IP, VMName, Status (string from ServerStatus), Logs[] (ordered descending by Timestamp).
- 11. Downstream usage inside radar-backend: every Jenkins call goes through JenkinsService which recomputes the URL via GetServerUrl(productShortName) (Services/impl/JenkinsService.cs:28). This includes folder/job CRUD, TriggerBuild, GetConsoleLogResponse (proxies BuildController.ConsoleLog), and Execute (Jenkins script console). No URL is cached anywhere.
- 12. Rename: POST /api/Product/Update with a new ShortName re-publishes a 'RENAME' ReconfigureMessage so the provisioner re-runs configure.py to update the Jenkins controller's URL prefix; the Url returned by ServerDto.Create then resolves to the new slug.
- 13. Decommission: POST /api/Provisioning/Destroy marks status 'Terminating', runs Scripts/TerminateInstance.groovy against the live Jenkins, cancels active builds via buildService.CancelAllBuildsForProduct, frees NPS leases, evicts reverse-proxy cache, hard-deletes the Server row, and publishes an OperationMessage to the 'destroy' RabbitMQ queue. After this, GET /Product/Server?productId=N throws NotFoundException.

### Key files

- `RadarBackend/Models/Entities/Server.cs` - Server EF entity. Holds VmName, Ip, VmSize, ServerImageType/Version (template), Status FK, Active flag, Token, ProductId. Unique composite index IX_Servers_Active_Products on (ProductId, Active). No Url column. (`RadarBackend/Models/Entities/Server.cs:9-48`)
- `RadarBackend/Models/Entities/ServerStatus.cs` - Lookup table for status names. Just {Id, Status string}. Joined to Server via Server.Status FK. Inserts via migrations. (`RadarBackend/Models/Entities/ServerStatus.cs:10-19`)
- `RadarBackend/Models/Output/Servers/ServerDto.cs` - Response DTO; Url is computed at runtime from JenkinsReverseProxy + ProductShortName, not stored. This is the shape returned by /Product/Server and /Provisioning/Server. (`RadarBackend/Models/Output/Servers/ServerDto.cs:25-46`)
- `RadarBackend/Controllers/ProvisioningController.cs` - Lifecycle endpoints: Provision (creates Server row + queues VM build), Success/Error (callbacks from orbit-provisioner), Destroy, Reboot, Reconfigure, BulkProvision/Destroy. Server GET by serverId. (`RadarBackend/Controllers/ProvisioningController.cs:39-167`)
- `RadarBackend/Controllers/ProductController.cs` - Product CRUD + the Server-by-productId read endpoint (GET /Product/Server?productId=). Product/Create does NOT create a Server row — that is a separate explicit step. Rename path triggers RECONFIGURE through messageQueue. (`RadarBackend/Controllers/ProductController.cs:287-288,55-95,140-252`)
- `RadarBackend/Services/impl/ProvisioningService.cs` - ProvisionServer: validates template+size, generates VmName 'orbit-jenkins-<slug>-<utcTimestamp>', creates Server row, mints service-account JWT, publishes ProvisionMessage. DestroyServer marks 'Terminating', runs Jenkins TerminateInstance.groovy, cancels in-flight builds, frees NPS leases, evicts reverse-proxy cache, then deletes row + queues DESTROY. (`RadarBackend/Services/impl/ProvisioningService.cs:187-282,129-170,298-346`)
- `RadarBackend/Services/impl/ProductService.cs` - GetServer/GetServerByProduct/TryGetServer/GetServers — all wrappers over productRepository.GetFlatServers(predicate) then ServerDto.Create. TryGetServer filters by ProductId AND Server.Active=true (the single active server per product). (`RadarBackend/Services/impl/ProductService.cs:246-306`)
- `RadarBackend/Services/impl/JenkinsService.cs` - GetServerUrl(productShortName) -> 'https://' + JenkinsReverseProxy + '/product/' + slug. All folder/job CRUD, TriggerBuild, GetConsoleLogResponse, Execute (Jenkins script console) reconstruct the URL from product short name on every call. (`RadarBackend/Services/impl/JenkinsService.cs:28-31,256-274,282-286`)
- `RadarBackend/Repositories/impl/ProvisioningRepository.cs` - CreateServer seeds new Server with StatusNavigation = 'None'. UpdateServerStatus accepts ip+vmName+status (called from /Provisioning/Success). GetServerStatus joins to ServerStatus and lower-cases the string. DeleteServer hard-deletes the row. (`RadarBackend/Repositories/impl/ProvisioningRepository.cs:52-103`)
- `RadarBackend/Repositories/impl/ProductRepository.cs` - GetFlatServers joins Servers + Products + ServerLoggings + ServerStatuses; WHERE Product.Active=1 (so disabled products do not appear in server queries). Used by ProductService.GetServers. (`RadarBackend/Repositories/impl/ProductRepository.cs:213-232,196-206`)
- `RadarBackend/Queue/impl/MessageQueue.cs` - Publishes ProvisionMessage{RequestId,Id,VMName,ProductName,ProductId,VMSize,Token,Action,Name,Version,Active} to RabbitMQ 'provision' queue. orbit-provisioner consumes and calls back into /Provisioning/Success. (`RadarBackend/Queue/impl/MessageQueue.cs:62-91`)
- `RadarBackend/Migrations/20250808145157_InitialCreate.cs` - Original schema: creates Servers table, ServerStatus lookup, and the unique composite index IX_Servers_Active_Products on (ProductId, Active) — enforces at-most-one-active-server-per-product. (`RadarBackend/Migrations/20250808145157_InitialCreate.cs:2929-2933`)
- `RadarBackend/Migrations/20260413110138_AddTerminatingServerStatus.cs` - Recent migration adding 'Terminating' to the ServerStatus table — the state set during DestroyServer. (`RadarBackend/Migrations/20260413110138_AddTerminatingServerStatus.cs:11-17`)
- `RadarBackend/Controllers/ServerController.cs` - Runs Jenkins management scripts (RunScript / BulkRunScript) against a product's Jenkins, identified by productId. BulkRunScript parallelizes up to 16 productIds with separate DI scopes. (`RadarBackend/Controllers/ServerController.cs:35-83`)
- `RadarBackend/appsettings.json` - Holds Integrations.JenkinsReverseProxy = 'jenkins-dev.orbit.corp.entsec.com' (env-overridden in prod) and JenkinsReverseProxyAuth. This is THE base hostname every Server URL is built from. (`RadarBackend/appsettings.json:39-40`)

### Speed implications

**Big wins for Jenkinsfile-path discovery via Radar instead of Jenkins:** (1) A single authenticated `GET /api/Product/Server?productId=N` gives you the full reverse-proxy URL plus the product's short-name slug — no traversal of `/api/json` trees on the Jenkins side. (2) `GET /api/Product/Servers` lets you enumerate every active product->URL mapping in one HTTPS round-trip (instead of crawling per-instance with 30+ folders). (3) The URL pattern is fully deterministic — `https://jenkins-dev.orbit.corp.entsec.com/product/<slug>` with `slug = productShortName.ToLower().Replace(' ', '_')` — so once you have the product short name from `GET /api/Product/GetAllProducts`, you can construct the URL locally without any extra call to Radar at all. (4) Status filtering: only `status == 'ready'` products are reachable on Jenkins; you can skip provisioning/error/terminating servers before triggering anything, avoiding wasted Jenkins probes. (5) The product short name is the Jenkins folder name (`CreateRootFolder(productShortName)` at `JenkinsService.cs:51-57`), so once you know the slug you know the top-level folder; `BuildSystemJob` rows give you the rest of the job path tree without crawling Jenkins. (6) For multi-product fan-out (e.g. `validate-release`), `POST /api/Server/BulkRunScript` already does parallel execution across up to 16 products inside Radar — better than spinning up 16 outbound Jenkins HTTP calls from validation. **Caveats:** the reverse-proxy hostname is in `appsettings.json:39` and not exposed by any endpoint, so you must either trust the constant `jenkins-dev.orbit.corp.entsec.com` (dev) / its prod equivalent, or read it once from a ServerDto.Url and parse. There is also no `Url` column on Server, so any future hostname change requires a Radar redeploy, not a DB update.

### Open questions / things to verify

- Exact list of ServerStatus rows seeded in production: confirmed-by-code values are None (set by CreateServer), Configuring, Ready, Error, Standby, Restarting, Terminating (added by 20260413110138_AddTerminatingServerStatus migration). 'Provisioning' is implied by the queue name but I did NOT find an INSERT or string comparison for that literal in this repo — orbit-provisioner may post different status strings.
- Multi-master/MM products: there is **no** dedicated multi-master modeling in radar-backend. The unique index IX_Servers_Active_Products on (ProductId, Active) enforces exactly one active Server per Product. Multiple Server rows for the same product CAN exist as standby (Active=false), and ProvisioningService.Activate (Services/impl/ProvisioningService.cs:39) supports promoting one of them — but that's blue/green failover, not true multi-master. If Orbit MM products run multiple controllers, that may be modeled outside Radar (e.g. by registering each master as a separate Product, or in orbit-provisioner state).
- Is the Server.Token field ever read? I see it stored (Server entity has Token property) but did not trace where it's read back — possibly by orbit-provisioner via a separate endpoint, or it may be vestigial.
- The reverse-proxy auth header (Integrations.JenkinsReverseProxyAuth, empty in appsettings.json:40) — when populated in prod, how does it differ from the per-product Jenkins API token that JenkinsService.GetJenkinsToken caches in Server.Token?
- ProvisioningService.UpdateServerStatus does a case-sensitive lookup `context.ServerStatuses.Single(s => s.Status == status)` — confirm orbit-provisioner posts the exact strings (e.g. 'Configuring' with capital C) or there's an implicit collation.


## Job creation flow: Radar API to Jenkins reflection (deep)

### Summary

When a user creates a Jenkins job under a (Product, Component) tree in Radar, they POST to `/v1/api/BuildSystemJob/Create` with a `CreateJobModel` (ComponentConfigId, Name, Type=`pipeline`|`mb pipeline`, ScmProvider=`git`|`github`, **ScmScriptPath = the Jenkinsfile path inside the repo**, RepoName, RepoOwner, GithubInstanceId, plus PR-handling flags and a BranchBuildStrategy). `BuildSystemJobController.Create` ([Controllers/BuildSystemJobController.cs:99-210](RadarBackend/Controllers/BuildSystemJobController.cs#L99-L210)) gates the call with `[ProductAction]`, then runs a chain of preconditions: GitHub instance exists, component config exists, **product server status is `ready`**, no duplicate `(ComponentConfigId, Name)` row already (unique index `IX_BuildSystemJob_ShortNameProduct`), name passes a regex+no-space taxonomy check, type is one of `pipeline`/`mb pipeline`, and — for GitHub-sourced jobs — the repo actually exists under the owner (`backendHelper.SearchForRepoForOwner`). If the job is a `git` `pipeline`, Radar mints a random `RemoteAuthToken` for downstream webhook auth.

The reflection to Jenkins is **synchronous, in-process** (option **(a)** from your three hypotheses — no RabbitMQ, no worker, no Jenkins-side pull). `IJenkinsService` (impl at [Services/impl/JenkinsService.cs:14-350](RadarBackend/Services/impl/JenkinsService.cs)) talks **raw HTTP** to a Jenkins reverse proxy `https://{JenkinsReverseProxy}/product/{productShortName}/...` (the per-product Jenkins controller) using a service-account `OrbitServiceAccountName` token cached in the `Server` table. The controller calls, in order: `CreateRootFolder(product)` → `CreateFolder(product, productFolder, componentFolder)` (both `POST /createItem?name=...` with the body from `Launchpad/folder.xml`, failing silently if already there), then `CreatePath(...)` which renders the job XML via `JobConfigBuilder.Build(path, instance)` and POSTs it to `…/job/{product}/job/{component}/createItem?name={job}` (or `…/config.xml` for updates). **Only after Jenkins accepts the XML** does `buildSystemJobService.CreateJob(newJob)` insert into the `BuildSystemJob` table. The response is `{ JenkinsUrl, Id }`.

The Jenkinsfile path is **always supplied by the user** at create time as `ScmScriptPath` (`required string`, [Models/Local/Job/CreateJobModel.cs:18-23](RadarBackend/Models/Local/Job/CreateJobModel.cs#L18-L23)), persisted on `BuildSystemJob.ScmScriptPath` (varchar(1024)), and emitted into the Jenkins job XML as `<scriptPath>%ScriptPath%</scriptPath>` ([Launchpad/github_mb_pipeline.xml:63](RadarBackend/Launchpad/github_mb_pipeline.xml#L63), and identically in `git_pipeline.xml`/`git_mb_pipeline.xml`). Radar does not default it. That means **for QA's purpose Radar IS authoritative for Jenkinsfile paths** — every Jenkinsfile path that exists in Jenkins came from a `BuildSystemJob.ScmScriptPath` row that Radar still holds. You do not need to crawl Jenkins to learn them.

### Endpoints

| Method | Path | Purpose | Auth | Request | Response |
|---|---|---|---|---|---|
| POST | `/v1/api/BuildSystemJob/Create` | Create a job under a Component (writes BuildSystemJob row AND creates the job in Jenkins synchronously) | [Authorize] JWT + [ProductAction] on ComponentConfigId (caller must be in a group with create perms on the owning product); product server must be in status='ready' | CreateJobModel { ComponentConfigId:int, Name:string, Type:'pipeline'\|'mb pipeline', ScmProvider:'git'\|'github', ScmScriptPath:string (the Jenkinsfile path), ScmDiscovery, ScmIncludes, ScmExcludes?, RepoName, RepoOwner, BuildForkTrust?, BuildOriginPRHead, BuildOriginPRMerge, BuildForkPRHead, BuildForkPRMerge, Active, BranchBuildStrategy:'Default'\|'SkipInitialBuildOnFirstBranchIndexing'\|'SkipInitialBuildWhenGithubChecksAreSuccessful', NoScmTriggerBranch?, GithubInstanceId:int } | JenkinsUrlDto { JenkinsUrl:string, Id:int (BuildSystemJob.Id) } |
| POST | `/v1/api/BuildSystemJob/Update` | Update a job; if the type changed, Jenkins job is DELETED then recreated; if only the name changed, Jenkins folder is renamed via confirmRename; otherwise config.xml is replaced | [Authorize] + [ProductAction] on the job's Id; server must be 'ready' | UpdateJobModel (CreateJobModel + Id:int) | JenkinsUrlDto |
| POST | `/v1/api/BuildSystemJob/Delete` | Delete a job — first deletes from Jenkins (POST .../doDelete), then deletes BuildSystemJob row (and any JobTriggerConfig rows that reference it) | [Authorize] + [ProductAction] on Id; server must be 'ready' | DeleteByIdModel { Id:int } | SuccessResponse { Message:string } |
| POST | `/v1/api/BuildSystemJob/Trigger` | Trigger a build on Jenkins for a stored job; adds an orbitGUID parameter for correlation | [Authorize][AllowEveryone] — auth required but anyone with a token can call | TriggerBuildModel { Id:int, Branch?:string (required for mb pipeline), Parameters:Dictionary<string,object> } | TriggerBuildDto { JobUrl:string, orbitGUID:string } |
| POST | `/v1/api/BuildSystemJob/WebhookJobTrigger` | Same as Trigger but parses jobId/branch out of the body parameters; intended for webhook callers | [AllowEveryone] — NO AUTH (anyone reachable on the network can fire builds if they know the jobId) | Form/JSON with at least jobId and branch keys; everything else becomes job parameters | TriggerBuildDto |
| GET | `/v1/api/BuildSystemJob/GetBuildSystemJobs?product=&component=` | List jobs for one Component by short names | [Authorize] | query: product, component | IEnumerable<JobDto> |
| GET | `/v1/api/BuildSystemJob/GetBuildSystemJobsByConfigId?configId=` | List jobs for one Component by ComponentConfig id | [Authorize] | query: configId:int | IEnumerable<JobDto> |
| GET | `/v1/api/BuildSystemJob/GetBuildSystemJobsByProductId?productId=` | List ALL jobs across ALL components of a product — single call returning every (component, jobName, ScmScriptPath, RepoOwner, RepoName, branchPatterns) for that product | [Authorize] | query: productId:int | IEnumerable<JobDto> — each item carries ProductShortName, ComponentConfigShortName, Name, Type, RepoOwner, RepoName, ScmScriptPath, ScmIncludes/Excludes, Url |
| GET | `/v1/api/BuildSystemJob/GetBuildSystemJobByJobId?id=` | Get one job (with ScmScriptPath, repo, parent product/component, etc.) | [Authorize] | query: id:int | JobDto |
| GET | `/v1/api/BuildSystemJob/GetBuildSystemJobIdByName?productName=&componentName=&jobName=` | Lookup id by names — for callers (e.g. webhooks) that only know the path triple | [Authorize] | query triple | JobIdDto { BuildSystemJobId:int } |
| GET | `/v1/api/Product/GetAllProducts` | Enumerate every product (ProductId + ProductShortName + ProductLongName) — used as the outer loop when walking all jobs across the fleet via GetBuildSystemJobsByProductId | [Authorize] | (none) | IEnumerable<ProductDto> |
| POST | `/v1/api/Product/CreateJobsForProduct` | Reconcile endpoint — re-pushes every BuildSystemJob row for the product to Jenkins (creates root folder, all component folders, and every job's XML). Only works when server status is 'configuring' (i.e. immediately after provisioner finishes installing Jenkins, not as a drift-fix on a live 'ready' server) | [ProductAction] on ProductId; server status MUST be 'configuring' | ActionByProductIdModel { ProductId:int } | 204 NoContent |
| GET | `/v1/api/JobTriggerConfig/GetJobBranches?id=` | PROXIES TO JENKINS — fetches live discovered branches for an mb pipeline job by reading {jenkins}/job/{p}/job/{c}/job/{j}/api/json. Not a Radar-only call. | [Authorize]; mb pipeline only; server 'ready' | query: id:int | IEnumerable<string> |

### Data model

**BuildSystemJob (`dbo.BuildSystemJob (EF entity in RadarBackend/Models/Entities/BuildSystemJob.cs)`)**
- Fields: `Id (PK)`, `Name (nvarchar(255)) — Jenkins job name (leaf folder)`, `Type (nvarchar(20)) — 'pipeline' or 'mb pipeline'`, `ComponentConfigId (FK → ComponentConfig.Id)`, `ScmProvider (nvarchar(6)) — 'git' or 'github'`, `ScmScriptPath (nvarchar(1024)) — THE JENKINSFILE PATH inside the repo`, `ScmIncludes (nvarchar(512)) — branch include glob (e.g. 'develop main release/*')`, `ScmExcludes (nvarchar(512)) — branch exclude glob`, `ScmDiscovery (nvarchar(8)) — branch-source discovery strategy code`, `RepoName (nvarchar(100))`, `RepoOwner (nvarchar(40))`, `GithubInstanceId (FK → GithubInstance.Id) — which GHE host (resolves to Domain+Api+CloneUrl)`, `BranchBuildStrategy (nvarchar(50))`, `NoScmTriggerBranch (nvarchar(1024))`, `BuildForkTrust (nvarchar(12)) — 'everyone'/'nobody'/'permission'/'contributors'`, `BuildOriginPRHead/Merge, BuildForkPRHead/Merge (bool)`, `RemoteAuthToken (nvarchar(20)) — auto-generated for git pipeline jobs only`, `Active (int) — 1/0`, `CreatedBy/On, UpdatedBy/On (audit)`
- BuildSystemJob.ComponentConfigId → ComponentConfig.Id (each job belongs to exactly one Component)
- ComponentConfig.ProductId → Product.ProductId
- BuildSystemJob.GithubInstanceId → GithubInstance.Id
- JobTriggerConfig.* → BuildSystemJob.Id (cascading downstream jobs)
- Unique index IX_BuildSystemJob_ShortNameProduct on (ComponentConfigId, Name)

**ComponentConfig (`dbo.ComponentConfig (EF entity)`)**
- Fields: `Id (PK)`, `ProductId (FK → Product.ProductId)`, `ShortName — used as the middle Jenkins folder name (spaces → underscores)`, `LongName`, `Active (bool) — joined as Active=true in BuildSystemJobRepository.GetJobs`
- 1 Product : N ComponentConfigs : N BuildSystemJobs

**Product (`dbo.Product (EF entity)`)**
- Fields: `ProductId (PK)`, `ProductShortName — used as the Jenkins root folder name AND in the reverse-proxy URL path /product/{lower(shortname)}/`, `ProductLongName`, `Active (int) — joined as Active=1`
- 1 Product : N ComponentConfigs
- 1 Product : 1 Server (Jenkins controller VM)

**GithubInstance (`dbo.GithubInstance (EF entity)`)**
- Fields: `Id (PK)`, `Domain (e.g. github.trellix.com)`, `Api (format string for API URL — string.Format(Api, Domain))`, `CloneUrl (format string — string.Format(CloneUrl, Domain, RepoOwner, RepoName))`, `TokenCredentialId, SshCredentialId — Jenkins credential IDs baked into the job XML`, `Active (bool)`
- BuildSystemJob.GithubInstanceId → GithubInstance.Id

**Server (`dbo.Server (EF entity; managed via Provisioning + ServerRepository)`)**
- Fields: `Status — must be 'ready' for Create/Update/Delete to proceed (or 'configuring' for CreateJobsForProduct reconcile)`, `Token — cached Jenkins API token for the product's service account; used by JenkinsService.GetJenkinsToken`
- 1 Product : 1 Server

**JobTriggerConfig (`dbo.JobTriggerConfig`)**
- Fields: `BuildSystemJobId (the trigger target)`, `cascading next-job pointers`
- JobTriggerConfig → BuildSystemJob; cleaned up by jobTriggerConfigService.deleteJobtriggerConfigByJobId during BuildSystemJob delete

### Flow (ordered)

- 1. Client POSTs CreateJobModel to /v1/api/BuildSystemJob/Create with JWT bearer.
- 2. ASP.NET pipeline: HttpRequestSummaryMiddleware → ExceptionHandlingMiddleware → JWT validation → [Authorize] → [ProductAction(ComponentConfigIdInModel,'ComponentConfigId')] which resolves the owning product via ComponentConfig → ProductGroupPermission check.
- 3. [ValidateModelFilter] runs DataAnnotations (Name/Type/ScmProvider/ScmScriptPath/ScmDiscovery/ScmIncludes/RepoName/RepoOwner/BranchBuildStrategy required).
- 4. Controller resolves GithubInstance by id (404 if missing) and ComponentConfig by id (404 if missing).
- 5. productService.GetServerStatus(configExists.ProductId) must equal 'ready' — else InvalidServerStatusException(400).
- 6. buildSystemJobService.TryGetJob(ComponentConfigId, Name) — if a row already exists, AlreadyExistsException(400). This is the uniqueness rule (also enforced by IX_BuildSystemJob_ShortNameProduct unique index).
- 7. buildSystemJobService.Validate(model): taxonomy regex check on Name, no spaces, Type ∈ {pipeline, mb pipeline}, ScmProvider ∈ {git, github}, BuildForkTrust ∈ {everyone, nobody, permission, contributors} when provided, github-sourced jobs MUST be 'mb pipeline'.
- 8. If ScmProvider == 'github', backendHelper.SearchForRepoForOwner(RepoOwner, RepoName, githubInstance) calls GHE to verify the repo exists; non-empty error → BadRequestException(400).
- 9. Build a BuildSystemJob entity (in memory) with the model fields, CreatedBy = current user, CreatedOn = UTC now, Active = 1. If Type='pipeline' and ScmProvider='git', mint a random RemoteAuthToken.
- 10. Build a JenkinsPath DTO carrying the same fields plus ProductName/ComponentName (short names, spaces→underscores) and IsCreate=true, MovePrevious=false.
- 11. jenkinsService.CreateRootFolder(product.ProductShortName): POSTs Launchpad/folder.xml to {jenkinsReverseProxy}/product/{p_lower}/createItem?name={p_underscore}. Fails silently if it already exists.
- 12. jenkinsService.CreateFolder(product, productFolder, componentFolder): POSTs the same folder.xml to .../job/{p}/createItem?name={c}. Silent on exists.
- 13. jenkinsService.CreatePath(productShortName, path, instance): JobConfigBuilder.Build(path, instance) picks one of three XML templates (Launchpad/github_mb_pipeline.xml, git_pipeline.xml, git_mb_pipeline.xml) based on ScmProvider+Type, fills tokens from JenkinsJobTokens (incl. ScriptPath = path.ScmScriptPath, RepositoryUrl = string.Format(instance.CloneUrl, instance.Domain, owner, name), GithubApi, TokenCredentialId/SshCredentialId from GithubInstance), applies traits (DiscoveryTrait, OriginPullRequestTrait, ForkPullRequestTrait, BranchBuildStrategyTrait, NoTriggerBranchTrait, FolderScanTriggerTrait), then string-replaces %Token% placeholders.
- 14. CreatePath POSTs the rendered XML to {jenkinsReverseProxy}/product/{p_lower}/job/{p}/job/{c}/createItem?name={job} using a basic-auth header built from the orbit service account name + a cached Jenkins API token (cached in Server.Token via serverRepository, minted on first use via the cookie/crumb dance in JenkinsService.GetJenkinsToken).
- 15. ONLY after Jenkins returns 200, buildSystemJobService.CreateJob(newJob) → BuildSystemJobRepository.CreateJob → context.BuildSystemJobs.Add(); context.SaveChanges(); returns the new Id.
- 16. Controller returns JenkinsUrlDto { JenkinsUrl = {jenkinsReverseProxy}/product/{p_lower}/job/{p}/job/{c}/job/{job}, Id }.
- 17. There is NO RabbitMQ publish, NO background worker, NO Jenkins-side poll, and NO BuildSystemJob row written before Jenkins accepts the XML — if Jenkins is unreachable the call throws and the DB stays clean (good: no orphan rows; bad: if the second SaveChanges fails after Jenkins succeeds, Jenkins keeps the job while Radar has no record).

### Key files

- `RadarBackend/Controllers/BuildSystemJobController.cs` - Create/Update/Delete/Trigger/WebhookJobTrigger + Get* endpoints; the entry point for all job CRUD (`RadarBackend/Controllers/BuildSystemJobController.cs:99-210 (Create) and :227-377 (Update) and :390-418 (Delete)`)
- `RadarBackend/Services/impl/BuildSystemJobService.cs` - Wraps the repository, attaches Jenkins URL to DTOs, runs the Validate() business rules (`RadarBackend/Services/impl/BuildSystemJobService.cs:161-196 (Validate)`)
- `RadarBackend/Repositories/impl/BuildSystemJobRepository.cs` - EF queries: GetJob(s) joins BuildSystemJob × ComponentConfig × Product × GithubInstance (Active filters); CreateJob/UpdateJob/DeleteJob persist (`RadarBackend/Repositories/impl/BuildSystemJobRepository.cs:37-56 (the join query — exactly what Get*ByProductId returns)`)
- `RadarBackend/Models/Entities/BuildSystemJob.cs` - EF entity; unique index on (ComponentConfigId, Name); ScmScriptPath column carries the Jenkinsfile path (`RadarBackend/Models/Entities/BuildSystemJob.cs:9-103`)
- `RadarBackend/Models/Local/Job/CreateJobModel.cs` - Request body for /Create — confirms ScmScriptPath is REQUIRED and user-supplied (`RadarBackend/Models/Local/Job/CreateJobModel.cs:5-45`)
- `RadarBackend/Models/Output/Job/JobDto.cs` - Response DTO; exposes ProductShortName + ComponentConfigShortName + Name + ScmScriptPath + RepoOwner/Name + Url — enough to fully describe a job without calling Jenkins (`RadarBackend/Models/Output/Job/JobDto.cs:7-95`)
- `RadarBackend/Models/Local/Jenkins/JenkinsPath.cs` - Internal DTO shuttled into JobConfigBuilder; carries ScmScriptPath → %ScriptPath% token (`RadarBackend/Models/Local/Jenkins/JenkinsPath.cs:1-30`)
- `RadarBackend/Services/impl/JenkinsService.cs` - ALL Jenkins HTTP calls live here — CreateRootFolder, CreateFolder, CreatePath, DeleteJob, RenameFolder, TriggerBuild, GetJenkinsToken. Talks raw HTTP to {JenkinsReverseProxy}/product/{shortname_lower}/... (`RadarBackend/Services/impl/JenkinsService.cs:112-132 (CreatePath) and :138-151 (DeleteJob)`)
- `RadarBackend/Libraries/impl/JobConfig/JobConfigBuilder.cs` - Top-level XML builder: LoadXml(path) + GetTokens + ApplyTraits + ReplaceTokens (`RadarBackend/Libraries/impl/JobConfig/JobConfigBuilder.cs:17-23`)
- `RadarBackend/Libraries/impl/JobConfig/JobConfigHelper.cs` - Picks the XML template (github_mb_pipeline.xml / git_pipeline.xml / git_mb_pipeline.xml), builds the token bag (ScriptPath = path.ScmScriptPath), token-replaces (`RadarBackend/Libraries/impl/JobConfig/JobConfigHelper.cs:17-65`)
- `RadarBackend/Launchpad/github_mb_pipeline.xml` - Jenkins config.xml template for GitHub multi-branch; %ScriptPath% lives inside <factory>/<scriptPath> (`RadarBackend/Launchpad/github_mb_pipeline.xml:61-64`)
- `RadarBackend/Services/impl/ProductService.cs` - CreateJobsForProduct — the reconcile/resync from DB → Jenkins (loops every ComponentConfig and every BuildSystemJob); only works in server status 'configuring' (`RadarBackend/Services/impl/ProductService.cs:136-199`)
- `RadarBackend/Controllers/ProductController.cs` - GetAllProducts (enumerate the fleet) and CreateJobsForProduct (POST the reconcile) (`RadarBackend/Controllers/ProductController.cs:111-115 and :315-331`)

### Speed implications

YES — Radar is strictly faster and more authoritative than Jenkins for enumerating QA's Jenkinsfile-path surface, in two calls per product (one if you cache products):

  1) `GET /v1/api/Product/GetAllProducts` — one call returns every product with `ProductId` + `ProductShortName`.
  2) For each product: `GET /v1/api/BuildSystemJob/GetBuildSystemJobsByProductId?productId=<id>` — single call returns ALL jobs across ALL components of that product, each `JobDto` already containing `ProductShortName`, `ComponentConfigShortName`, `Name`, `Type` (`pipeline`/`mb pipeline`), `ScmProvider`, `RepoOwner`, `RepoName`, `ScmScriptPath` (the Jenkinsfile path), `ScmIncludes`/`Excludes` (branch globs), `GithubInstance` (so you can build the SCM clone URL via `string.Format(instance.CloneUrl, instance.Domain, owner, name)`), `Active`, and the full Jenkins `Url`.

That is the full triple (productId, componentId, jobName) PLUS the SCM repo + Jenkinsfile path + branch include pattern, with no Jenkins round-trip required. The Radar DB is the **source of truth** for these fields — `BuildSystemJobController.Create` always demands `ScmScriptPath` as a required user-supplied string and writes it before pushing the XML to Jenkins (RadarBackend/Controllers/BuildSystemJobController.cs:149,171; RadarBackend/Launchpad/github_mb_pipeline.xml:63), so Jenkins' `<scriptPath>` is always derived from the DB row — never the other way around.

Comparison:
  - Jenkins crawl (current `index-jenkins`): N folders × M components × K jobs HTTP calls, each parsing `config.xml` or `/api/json`. Even on a fast LAN this is multi-minute for the full fleet.
  - Radar enumeration: ~`1 + |Products|` REST calls returning JSON arrays. For ~100 products this is roughly 100 calls; for the QA validation subset (a handful of products) it's <10 calls. Sub-second per call against MSSQL.

Caveats:
  - Multibranch jobs: `ScmScriptPath` is per-job, but the active **branches** are discovered at Jenkins-runtime. If you only need the Jenkinsfile path (which is constant across branches), Radar suffices. If you need the live branch list you must still call `/v1/api/JobTriggerConfig/GetJobBranches?id=` (which itself proxies to Jenkins) or `/v1/api/BuildSystemJob/GetBuildSystemJobsByProductId` + walk the `ScmIncludes` glob.
  - The `BuildSystemJobRepository.GetJobs` query inner-joins on `GithubInstance.Active && Product.Active==1 && ComponentConfig.Active==true` (Repositories/impl/BuildSystemJobRepository.cs:37-56), so disabled records are silently filtered. For the standard "active QA validation surface" this is exactly what you want; for forensics on disabled jobs Radar will hide them.
  - There is no single "give me every job across every product" endpoint — you must enumerate via `GetAllProducts` then call `GetBuildSystemJobsByProductId` per product. Consider adding one (or persuading the Radar team to add one) if this becomes hot-path.

Recommendation: replace the Jenkinsfile-path step of QA's validation discovery with a Radar walk, and only fall back to Jenkins for live branch lists, console logs, and build status — which are the things Radar legitimately doesn't own.

### Open questions / things to verify

- WebhookJobTrigger is [AllowEveryone] (no auth). I see the job-id-in-body parsing but did not trace whether the reverse proxy adds any network ACL — assume it's network-reachable from the corp intranet without further auth.
- Server.Status state machine — Update/Delete require 'ready' while CreateJobsForProduct requires 'configuring'. The 'configuring' state is set by orbit-provisioner via /Provisioning/Success callbacks (per radar-backend/CLAUDE.md); didn't verify exact transitions in this read.
- When Update detects a type change ([BuildSystemJobController.cs:338-342]) it DELETES the old Jenkins job then CREATES the new one — but the DB UpdateJob runs after. If the recreate fails between delete and update, the DB still points at a Jenkins job that no longer exists. No transactional rollback observed.
- No drift-detection endpoint: there is no /Reconcile or /SyncFromJenkins that compares the DB against Jenkins and pulls Jenkins back into Radar. The only reconcile is DB→Jenkins (CreateJobsForProduct), and it only runs in server status='configuring'.
- GithubInstance.Active = false would HIDE the job from every GetJobs result because BuildSystemJobRepository.GetJobs joins with `GithubInstance.Active && Product.Active==1 && ComponentConfig.Active==true`. Confirm whether ScmProvider='git' (non-GitHub) jobs still resolve a GithubInstance row — the join is unconditional.
- The `mb pipeline` (multibranch) jobs do NOT have a single branch in the XML — Jenkins discovers branches dynamically. So `JobDto.ScmScriptPath` is per-job but `branch` is per-build. For per-branch Jenkinsfile diffing you still need GetJobBranches (which proxies to Jenkins).
- Job XML templates use the orbit service account's Jenkins credentials (`TokenCredentialId`/`SshCredentialId` from GithubInstance) — these are stored on the Jenkins side and only referenced by ID in the XML; Radar doesn't manage them.


---

_Open questions across the four areas are aggregated above per section. If any block a release-validation step, file a focused investigation or grep against the repo directly._

<!-- END-GENERATED-DEEPDIVES -->
