# Orbit Build Lifecycle — Trigger to Promotion, End to End

**Source of truth**: derived from reading `repos/pipeline-common/vars/*.groovy`, `repos/orbit-pypeline/orbit_pypeline/`, and corroborated against live build logs (NPS_Tests/osx11p52-x11-orbit #13). When this file conflicts with the deployed system, the deployed system wins — flag the drift.

**How to update**: When a new pipeline-common step changes the canonical sequence, or a new milestone is added/retired, or pypeline gains a new subcommand that other systems depend on, edit the relevant section.

Cross-refs: [[orbit-architecture]] for the static picture (components + infra), [[radar-api]] for the endpoints called below, [[orbit-architecture#build-milestones-radar-promotion-states]] for the 0–525 numeric scale, `c:\Users\DeepanshuAggarwal\jarvis\.claude\knowledge\groovy-vars.md` for the per-step catalog.

---

## The story in one paragraph

A Jenkinsfile loads `@Library('pipeline-common')` and wraps work in `buildnode('<label>') { ... }` (or modern alias `node('<label>') { ... }`). Pipeline-common's `node.groovy` provisions a fresh VM via NPS (or schedules a pod in GCP K8s), creates a Radar build record (returning the integer `BuildRecordID` that threads through everything), seeds a BOM, SSH-connects Jenkins to the node, checks out SCM, and runs the user pipeline body. The body progresses through stages (compile → test → package → sign → deliver), each posting `BuildStep` (IN_PROGRESS/SUCCESS/FAILED) entries to Radar via `radar.groovy`. Heavy work shells out to the `orbit` Python CLI (`orbit_pypeline`) installed on every node — signing calls `orbit signing`, AV calls `orbit avscan`, generic API calls go through `orbit http`. When all stages pass, the team **manually** calls `radar.updateBuildMileStoneInRadar('RTQA')` to advance the build's numeric promotion state to 100 — CDA polls Radar, sees the new state, and pulls artifacts from Artifactory to deploy. On failure the node is destroyed (unless `KeepFailedNode=true`); on success it's released back to NPS.

---

## The actors

| Actor | Role | Lives at |
|---|---|---|
| **Jenkins controller** | Hosts the pipeline DSL, schedules stages, runs the pypeline-agent container for master-side calls | per-product instance under `jenkins.orbit.corp.entsec.com/product/<team>/` |
| **pipeline-common** | The `@Library('pipeline-common')` Groovy shared library — the orchestration brain | `vars/*.groovy` in `repos/pipeline-common` |
| **orbit-pypeline** | The `orbit` CLI installed on every build node — does the actual work (HTTP, NPS, signing, AV) | `/usr/local/orbit/pypeline/orbit` on each node, sourced from `repos/orbit-pypeline` |
| **Radar backend** | System of record for build records, BOM, credentials, milestones | `radar.orbit.corp.entsec.com:8080/v1/api/` — see [[radar-api]] |
| **NPS + ePortal/CDA** | Provisions on-prem VMs in vsphere (`VLAN37000`); polls until ready | `eportal.corp.entsec.com/Services/Provisioning/CDAAPI/*` |
| **GCP / K8s** | Newer provisioning path — containers via the `pypeline` template, full VM-equivalent jobs in GCP post-4.19.0 | GCP cluster (see [[orbit-architecture#cloud-migration-map]]) |
| **Artifactory** | Artifact + Python wheel + Docker base/slave image store | `artifactory.trellix.com` (Trellix) or `artifactory.corp.int.shn.io` (Skyhigh) |
| **Signing services** | Cloud (AWS) and on-prem signing backends, selected per cert | `fastsigningsvr.corp.entsec.com` (Win), `mac-fastsigningsvr...`, `linux-fastsigningsvr...` |
| **CDA** | Cloud Deployment API — downstream of Radar; reads build records to drive deployments | `eportal.corp.entsec.com` (same host as NPS; different paths) |

---

## End-to-end sequence

```
USER / SCM EVENT
    │
    ▼
Jenkins controller picks up trigger
    │
    ▼ (in @Library('pipeline-common'))
properties() + newBuildInfo()                              ◄── creates BuildProfile (orbitbuild)
    │
    ▼ (still on master, inside pypeline container agent)
GET radar.../BuildConfiguration/GetValues
GET radar.../GithubInstance/GetAll                          ◄── enumerate SCM servers
    │
    ▼
node('<label>') { … } / buildnode('<label>') { … }
    ├── Resolve label → cloud-template (GCP K8s)
    │   OR fall back to NPS path
    │
    ├── NPS path (current default for OSX/Windows VMs):
    │   ├── GET radar.../CostCenter/Get?productShortName=<P>
    │   ├── orbit nps -E prod provision-node --label X --product-name P --os OSX
    │   │   ├── POST eportal.../CDAAPI/createPod      (with Cost_Center, PUBLIC_KEY, Machine_Changes)
    │   │   └── poll GET eportal.../CDAAPI/getJobStatus?JobGuid=<g>    (until pod ready, ~2-10 min)
    │   ├── GET eportal.../CDAStatus/getPodBuildJsonForJob?JobId=<g>  → node IP + name
    │   ├── agent.CreateNode() + pypeline.connectNode()  (Jenkins SSH-connects)
    │   └── verify orbit version matches env.ORBIT_PYPELINE_VERSION; FAIL if mismatch
    │
    ▼ (now executing on the provisioned node)
POST radar.../Build/BuildRecord  → returns BuildRecordID  ◄── universal join key
POST radar.../Bom/Bom            (BomType: BuildSystem Environment)
POST radar.../Build/BuildMilestone (Build started, by svcacct-orbit-build)
POST radar.../Build/Node         (BuildRecordID + nodeName + jobGuid + nodeLabel)
    │
    ▼ (SCM checkout — non-inline scripts)
git clone into OrbitTempCheckoutDirectory   (via ghe_trellix_ssh)
POST radar.../Bom/CodeExport     (BomType: Build, ScmType/Commit/Branch/Url)
    │
    ▼ user pipeline body executes:
    ├── prebuild { … }
    ├── stage('Compile')      → POST /Build/BuildStep IN_PROGRESS … SUCCESS
    │     └── buildKPIs(...)  → parallel: standard compile + Bullseye coverage
    │           └── after: QwietAI scan (if enableQwietAI=true)
    │                  POST /QwietAi/Scan
    ├── stage('Test')         → … BuildStep states
    │     └── POST /Test/TestRecord, /TestRecordResult, /TestCaseResult
    ├── stage('Packaging')    → builds MSI/ZIP/Docker image
    ├── stage('Pre-Delivery') → orbit avscan scan-workspace → POST /Build/AvScanStatus
    ├── stage('Signing')      → signing.call(...) / signing.dualSigning(...)
    │     ├── radar.getSigningConfiguration(type, config, customCert)
    │     ├── orbit signing sign-file -b <buildId> -c <cert> -t <type> -f <files>
    │     │     ├── if cloud: POST AWS signing service
    │     │     └── if on-prem: fs_client submit + poll + download
    │     └── POST /BuildSigning/Create per file
    ├── stage('Delivery')     → artifacts.upload(...)
    │     ├── PUT artifactory.trellix.com/<repo>/...
    │     ├── POST /Bom/ArtifactoryDependency
    │     └── POST /Build/ArtifactoryUrl
    └── notify.notifyBuild('SUCCESSFUL')  → email DL or DO NOT NOTIFY if null
    │
    ▼ (back to wrapping node() block)
finally:
    ├── on FAILURE + !KeepFailedNode: pypeline.releaseNode(jobGuid) + agent.RemoveNode()
    └── on SUCCESS: same release path
    │
    ▼ MANUAL — team decides build is promotable
radar.updateBuildMileStoneInRadar('RTQA', username, comment)
    └── POST radar.../Build/BuildMilestone → promotion state advances to 100
    │
    ▼ DOWNSTREAM (asynchronous, not in this pipeline)
CDA polls Radar for newly-RTQA'd builds in components it cares about
    └── fetches artifact URLs from /Build/BuildRecord, deploys
Validation suite (orbit-validation / ProTeTo) sees RTQA, runs its tests
    └── promotes to RC (420) → RTS (500) → RTM (525) over subsequent days/weeks
```

---

## Stage → milestone map

**Important distinction**: `BuildStep` (per-stage IN_PROGRESS/SUCCESS/FAILED) is **separate from** `BuildMilestone` (the 0–525 numeric promotion scale). pipeline-common's `stage.groovy` posts `BuildStep` automatically; **only the team explicitly advances `BuildMilestone`** by calling `radar.updateBuildMileStoneInRadar(...)`. A failed *stage* does not auto-regress the milestone.

| Stage / event | BuildStep posted | Milestone advance (numeric) | Who triggers |
|---|---|---|---|
| Trigger received | — | `Queued` (1) | Jenkins on enqueue |
| `radar.call()` completes | — | `Build started` (5) | pipeline-common `radar.groovy` |
| Every `stage('X')` entry | `X` IN_PROGRESS | — | `stage.groovy` |
| Every `stage('X')` success | `X` SUCCESS | — | `stage.groovy` |
| Every `stage('X')` failure | `X` FAILED | — | `stage.groovy` |
| Compile succeeds (user code) | — | `BUILD PASSED` (20) — sometimes | **user pipeline** (if they choose) |
| Unit testing completes | — | `AUTOMATED UNIT TESTING PASSED` (50) | user pipeline |
| Smoke test completes | — | `SMOKE-TEST PASSED` (80) | user pipeline |
| BVT completes | — | `Automated BVT PASSED` (85) | user pipeline |
| Install validation done | — | `INSTALL VALIDATION PASSED` (89) | user pipeline |
| Promote to QA | — | **`RTQA` (100)** | **explicit user call** |
| (later) BVT manual | — | `BVT PASSED` (200) | QA-side automation |
| (later) Escrow | — | `ESCROWED` (210) | release process |
| (later) Sign-off PPCT | — | `PPCT Passed` (310) | release process |
| RC decision | — | `RC` (420) | release process |
| Released | — | `RTS` / `RTP` / `RTW` (500), `RTM` (525) | release process |

Full table in [[orbit-architecture#build-milestones-radar-promotion-states]].

---

## Key orchestration steps (the load-bearing `vars/`)

### `vars/radar.groovy` — the BuildProfile + every Radar call
Implicitly fired once per build inside `node()`. Creates the Radar build record (`POST /Build/BuildRecord` → returns `BuildRecordID`), stores it globally in `orbit.Store.buildRecordId`, sets env vars `BUILD_RECORD_ID` / `BUILDVERSION` / `BUILD_PARAM_COMPONENT`, calls `bom.initBOM()`. After that, exposes the methods every other step uses: `updateBuildMileStoneInRadar`, `markBuildStep`, `addBuildLog`, `addBuildSigningInRadar`, `createNodeRecord`, `updateAvScanFlag`, `setNote`, `getSigningConfiguration`. **No `BuildRecordID` = no Orbit integration** — non-pipeline-common jobs won't appear in Radar at all.

### `vars/node.groovy` (alias `buildnode`)
The provisioning brain. Resolves a label to a cloud template (GCP K8s) or NPS path, calls pypeline to provision, waits, registers the node in Jenkins, SSH-connects, verifies pypeline version, checks out SCM into `OrbitTempCheckoutDirectory`, then runs the user body. On exit, releases the node (unless `KeepFailedNode=true` is set and the build failed). **No automatic retry on provisioning failure** — ePortal timeout = build fails immediately. `buildnode()` and `node()` are both accepted entry points.

### `vars/pypeline.groovy`
The bridge to the `orbit` Python CLI. Two execution lanes:
- `pypeline.executeOnJenkinsServer(command)` — runs inside the `pypeline` Jenkins agent container on the master. Used for pre-provisioning calls (config fetch, NPS provision, CDA poll). Plugins + creds available; no build node yet.
- `pypeline.executeOnNode(command, outputMode)` — runs on the provisioned build node after Jenkins connects. Used for signing, AV, anything needing build tools.

Higher-level wrappers: `provisionNode`, `connectNode`, `releaseNode`, `getVersion`, `signing`, `runAvScan`.

### `vars/signing.groovy`
Resolves a cert (via `radar.getSigningConfiguration(...)`), delegates to `pypeline.signing(certName, signType, files, ...)`, posts the result with `radar.addBuildSigningInRadar(...)`. Sign types: `sha2`, `sha1` (deprecated), `sha2_cs` (cross-signed), `sha2_ph` (SHA-2 photon). Cert configs are named `current`/`previous`/`next`/`test` so teams can rotate certs without Jenkinsfile changes. `signing.dualSigning(...)` signs once with each of two configs (typical for SHA-1+SHA-2 compatibility).

### `vars/artifacts.groovy` + `vars/delivery.groovy`
`delivery { artifacts.upload([files: 'build/output/*.exe']) }` is the standard idiom. Under the hood: authenticate (via `artifact_trellix_cred`), compute SHA-256, `PUT artifactory.trellix.com/<repo>/<path>/`, then `POST /Bom/ArtifactoryDependency` and `POST /Build/ArtifactoryUrl`. **The `artifact_trellix_cred` token expires every ~12 months** — silent 401 = re-issue via JFrog UI and update the Vault.

### `vars/notify.groovy`
`notify.notifyBuild('STARTED' | 'SUCCESSFUL' | 'FAILED')`. Reads `env.EMAIL_DL` (or product config). If `null` → logs `DO NOT NOTIFY` and skips. Otherwise reformats addresses via `EmailUtils.reformatEmails()` and sends HTML email via Jenkins mailer. Many teams skip explicit calls and rely on Jenkins post-build steps.

### `vars/bom.groovy`
Initializes the BOM (`initBOM` → `BuildSystem Environment`), records SCM (`scmBOM` → `Build`), and per-tool entries (e.g. `bullseyeBOM`). Calls map onto the BOM endpoints in [[radar-api#bom]]. BOM must be locked (`POST /Bom/LockBom`) before promotion to RTQA.

### `vars/stage.groovy`
Wraps every `stage(...)` in `catchError(stageResult: 'FAILURE')` and calls `radar.markBuildStep()` on entry/exit. Default timeout: **5 hours per stage** — long-running builds (full BVT) must explicitly override `[time: 12, unit: 'HOURS']`. Three onError modes: `ON_ERROR_ABORT` (default — stop downstream), `ON_ERROR_FAIL` (set FAILURE but continue), `ON_ERROR_CONTINUE` (set SUCCESS and continue — rare).

---

## The `orbit` CLI (orbit-pypeline) — what each subcommand does

`orbit` is the Python CLI installed at `/usr/local/orbit/pypeline/orbit` on every build node. Version is pinned per build (e.g. `orbit_pypeline==2.15.0.1`) and installed from `artifactory.trellix.com/.../pds-pypi-virtual/`. Venv lives at `.orbit/venvs/<version>/`. Global flag `-L {ERROR|WARN|INFO|DEBUG}`.

**Bootstrap sequence** (triggered by the first `orbit version` call on a fresh node): the `/usr/local/orbit/pypeline/orbit` entrypoint detects the target version from `env.ORBIT_PYPELINE_VERSION`, creates a venv at `.orbit/venvs/<version>/`, upgrades `pip` to latest, then `pip install orbit_pypeline==<version>` from Artifactory. Takes ~25 seconds on a fresh K8s pod (mostly download time); near-instant on reused nodes with cached venvs. Dependencies include `boto3`, `bsdiff4`, `requests`, `setuptools`. See [[build-log-anatomy#phase-8]] for annotated log output.

| Subcommand | Sub-subcommands | Purpose |
|---|---|---|
| **`orbit nps`** | `provision-node`, `connect-node`, `release-node` | NPS / CDA wrapper. `provision-node` requires `-E {dev,qa,prd,prod}`, `--label`, `--product-name`, `--os {Windows|Linux|OSX|OSXARM}`, `--vsphere-folder {DEV|STAGE|PROD|TEST}` and returns JSON with `JobGuid`/`IpAddress`/`NodeName`. `connect-node` (Windows only) POSTs to the node's executor at `http://<ip>:9092/v1.0/execute`. |
| **`orbit http`** | (none) | Generic HTTP bridge. Read JSON request from `-i`, write JSON response to `-o`. Auth via env vars (`REQUEST_TOKEN` → Bearer, or `REQUEST_USERNAME`+`REQUEST_PASSWORD` → Basic). This is what Groovy uses for arbitrary Radar calls without a dedicated subcommand. |
| **`orbit radar`** | ~30 sub-subcommands — see below | Comprehensive Radar API client. Requires `-E {dev|qa|prd|prod}`. Mirrors [[radar-api]] one-to-one. |
| **`orbit signing`** | `sign-file`, plus `fs_client` (`submit-file`, `sign-file`, `get-sign-status`, `get-signed-file`, `compare-checksum`) | Code signing. Calls `radar /signing/*` to resolve cert + service, then either hits AWS CloudHSM (cloud) or the on-prem signing server (fs_client path). |
| **`orbit avscan`** | `scan-location`, `scan-workspace`, `scan-build` | AV scanning. `scan-workspace` (used in builds) takes node ID + workspace path + `--jobGuid` + `--keepFailedNode`, scans, and posts AV status back to Radar. Exits 42 if threats found. |
| **`orbit version`** | (none) | Print installed version (resolved via `pkg_resources`). |

### `orbit radar` sub-subcommands (the high-traffic ones)

| BOM | Build records | Test / QA | Analysis |
|---|---|---|---|
| `create-bom` | `create-build` | `create-test-record` | `set-code-coverage-results` |
| `lock-bom` | `set-build-record` | `set-test-record-result` | `set-coverity-results` |
| `add-ecm-dependency` | `set-build-step` | `set-test-case-result` | `set-protex-results` |
| `add-orbit-dependency` | `set-build-milestone` | `create-interop-test-record` | `set-verdir-results` |
| `add-code-export` | `set-build-result` | `set-interop-test-record-result` | |
| `add-symbol-transaction` | `set-build-log` | `set-interop-test-suite-result` | |
| `set-agent` | `set-artifactory-url` | `set-interop-test-case-result` | |
| `set-av-dat-version` | `set-node` | | |
| `set-ecm-mock-master-record` | `set-antivirus-dat-ver` | | |
|   | `set-avscan-status` | | |
|   | `set-retain-build-permanently` | | |
|   | `set-update-whitelist-status` | | |
|   | `get-build-milestone-history` | | |
|   | `get-artifacts` | | |

### Environment variables the CLI reads

Radar auth: `RADAR_TOKEN` (preferred), `RADAR_TOKEN_FILE`, `RADAR_USERNAME`+`RADAR_PASSWORD`, `RADAR_ACCOUNT={USER|SERVICE}`.
CDA auth: `CDA_USERNAME`, `CDA_PASSWORD`, `CDA_URL` (latter pulled from Radar config).
HTTP bridge: `REQUEST_TOKEN`, `REQUEST_USERNAME`, `REQUEST_PASSWORD`.
AV: `BUILD_RECORD_ID`, `AVSCAN_BIN_LOCATION`, `AVSCAN_DAT_CACHE_FOLDER`, `AVSCAN_FLAGS`.
Node provisioning: `ORBIT_NODE_PUBLIC_SSH` (passed as `PUBLIC_KEY` in `createPod` payload).
Build env: `BUILDVERSION`, `ORBIT_BUILD_NUMBER`, `WORKSPACE`.
Artifactory: `ARTIFACTORY_USERNAME_<instance>`, `ARTIFACTORY_PASSWORD_<instance>`.
**`NETRC` is explicitly unset** by `orbit_pypeline/__init__.py` to prevent credential leakage.

### `orbit http` JSON contract

Request file:
```json
{
  "method": "GET|POST|PUT|DELETE|PATCH",
  "url": "https://radar.../v1/api/Build/BuildRecord",
  "headers": {"Authorization": "Bearer ****"},
  "params": {},
  "json": null,
  "data": null
}
```
Response file: `{"status": 200, "body": <parsed-json-or-raw-string>}`. Body is parsed as JSON iff `Content-Type: application/json`.

---

## Retry / failure semantics

- **No auto-retry on provisioning** — ePortal/NPS timeout = build fails. Wrap in `timeout([time: 1, unit: 'DAYS'])` to bound it.
- **No auto-retry on stages** — pipeline-common doesn't loop stages. `utils.exponentialRetry()` is available for manual use inside a stage body. `stageRetryCount` env var is vestigial — not consumed by pipeline-common itself, available for teams' own logic.
- **Stage failure ≠ build failure** — a `stage()` that throws sets the *stage* result to FAILURE but the user's `try/catch/finally` decides whether to fail the build, advance a milestone, etc.
- **Stage default timeout: 5 hours** — always override for long builds.
- **Pypeline version mismatch is FATAL** — `node()` verifies CLI version matches `env.ORBIT_PYPELINE_VERSION` (from Radar config). Mismatch = "Unexpected version of orbit-pypeline installed on the build node." Trigger a new build to pick up updated config.
- **Build node retention on failure** — set `KeepFailedNode: true` to leave the failed node alive for debugging; otherwise it's destroyed in the `finally` block.

---

## Build profiles (Type field)

`env.ORBIT_JOB_TYPE` determines the build-record initialization:

| Type | Meaning | Numbering | When |
|---|---|---|---|
| `DEFAULT` / `BUILD` | Standard compile | one `BuildNumber` | Most builds; PR + main + feature branches |
| `PACKAGE` | Repackage an existing build | `BuildNumber.PackageNumber` | Take a previous build and re-sign / repackage with a different cert or config (one build, N packages) |
| `BUILDANDPACKAGE` | Build + immediately package | `BuildNumber.PackageNumber` | All-in-one, rare |

Most teams have a separate **PACKAGE** job triggered per-target after the **BUILD** job succeeds (e.g. one BUILD, then PACKAGE jobs for Win/Mac/Linux variants).

---

## `executeOnJenkinsServer` vs `executeOnNode` — when each fires

| Lane | Where it runs | Why |
|---|---|---|
| `pypeline.executeOnJenkinsServer(...)` | Inside the `pypeline` Jenkins agent **container on the controller** | Pre-build calls (config fetch, NPS provisioning, CDA poll). Jenkins plugins + Vault creds available; no build node yet. |
| `pypeline.executeOnNode(...)` | On the **provisioned build node** after SSH/JNLP connect | Build-time work (sign, AV, build-record posts after node is up). Build tools available; per-platform behavior. |

Both wrap their commands in `withCredentials()` to inject the needed env vars (`RADAR_TOKEN`, `CDA_PASSWORD`, `ARTIFACTORY_PASSWORD_*`).

The execution lane is also visible in `orbit http` debug output as the `"master"` flag in the JSON request options: `"master": true` for controller-side calls, `"master": false` for node-side calls. The temp file path differs too: master → `/tmp/http-NNNNNN-request.json` (shared tmp), node → `<workspace>/.orbit/http-NNNNNN-request.json` (workspace-scoped).

---

## Known gotchas / non-obvious behaviors

1. **`stage()` failure ≠ milestone regression.** A team must explicitly call `radar.updateBuildMileStoneInRadar(buildMilestone: 'BUILD FAILED')` if they want the numeric scale to reflect it. By default, the milestone stays where it was, and only `BuildStep` records the failure.
2. **Milestone advance is always manual.** pipeline-common will never advance a build past `Build started` (5) on its own. Even after every stage passes, the team's Jenkinsfile must call `updateBuildMileStoneInRadar('RTQA')` to hit state 100. Pull requests that "passed" but never hit 100 are invisible to CDA and validation.
3. **`bullseye` failure fails the whole build.** `buildKPIs()` runs the standard build + Bullseye in `parallel(failFast: true)`. If Bullseye is enabled but its config is wrong, the entire build fails, not just the coverage step.
4. **Pypeline `getVersion` is a tripwire.** If a build node has a newer/older pypeline than Radar config expects, the build fails before any user code runs.
5. **NPS provisioning silently uses default cost center 53939** when triggered by a service account. Cosmetic — see [[failure-modes]].
6. **`EMAIL_DL: null` = silent.** No error, no email. Teams can be surprised when a "noisy" job stops emailing.
7. **`Bom/LockBom` is required before promotion.** Forgetting it = milestone advance succeeds but downstream consumers (CDA) may reject the build for an unlocked BOM.
8. **The CLI venv is per-version, persisted across builds.** `.orbit/venvs/<version>/` accumulates on the node. NPS-provisioned nodes are fresh each build, so this is fine — but on a `KeepFailedNode` retry, the venv is reused.
9. **Two callbacks happen during NPS provisioning** — `eportal createPod` returns `JobGuid` immediately, then you poll `getJobStatus` until the pod's `Job_Status` settles; then a separate `Metrics/CDAStatus/getPodBuildJsonForJob` call gives the node IP. Three endpoints, one provision.
10. **GCP / K8s path bypasses NPS.** If Radar's `CloudTemplateDetails` has the label, the build goes through the K8s template — no ePortal involved. Post-4.19.0 this is increasingly common; OSX/Windows VMs still take the NPS path.

---

## Source pointers

- pipeline-common entry points: [vars/node.groovy](../../repos/pipeline-common/vars/node.groovy), [vars/radar.groovy](../../repos/pipeline-common/vars/radar.groovy), [vars/pypeline.groovy](../../repos/pipeline-common/vars/pypeline.groovy), [vars/stage.groovy](../../repos/pipeline-common/vars/stage.groovy), [vars/signing.groovy](../../repos/pipeline-common/vars/signing.groovy), [vars/artifacts.groovy](../../repos/pipeline-common/vars/artifacts.groovy), [vars/bom.groovy](../../repos/pipeline-common/vars/bom.groovy), [vars/notify.groovy](../../repos/pipeline-common/vars/notify.groovy), [vars/buildKPIs.groovy](../../repos/pipeline-common/vars/buildKPIs.groovy).
- pypeline modules: [orbit_pypeline/main.py](../../repos/orbit-pypeline/orbit_pypeline/main.py), [lib/radar/common/auth.py](../../repos/orbit-pypeline/orbit_pypeline/lib/radar/common/auth.py), [lib/nps/common/request.py](../../repos/orbit-pypeline/orbit_pypeline/lib/nps/common/request.py).
- Radar controllers: see [[radar-api]] for the full controller table.
