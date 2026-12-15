# Ticket 7: The Complete Build Lifecycle — From Code Push to Signed Artifact

> **Prerequisites**: [00-foundations](00-foundations.md) (CI/CD, Jenkins basics), [01-orbit-overview](01-orbit-overview.md) (platform map), [02-jenkins-multi-tenancy](02-jenkins-multi-tenancy.md) (Jenkins masters), [03-build-node-provisioning](03-build-node-provisioning.md) (NPS/K8s), [04-two-agent-dance](04-two-agent-dance.md) (pypeline + node), [06-radar-backend](06-radar-backend.md) (Radar data model)

---

## Layer 1 — The Car Manufacturing Line

### What Is a Build Lifecycle?

Imagine a car factory. The lifecycle is everything that happens from the moment raw steel arrives to the moment a finished, inspected, street-legal car rolls off the lot:

1. **Raw materials arrive** (code is pushed to GitHub)
2. **Quality check the steel** (prebuild — fetch dependencies, set up workspace)
3. **Stamp the body panels** (compile — turn source code into executables)
4. **Paint and polish** (prepackage — sign binaries, run static analysis)
5. **Assemble the car** (packaging — bundle everything into the deliverable)
6. **Final inspection** (AV scan — check for malware/defects)
7. **Ship to the dealer** (delivery — upload to Artifactory)
8. **DMV registration** (milestone promotion — mark as ready for QA, release)

Every single step is recorded in a logbook (Radar's BuildRecord). A quality inspector (milestone gates) decides when the car is ready for test drives (QA), then for customers (release).

### Why Does This Matter?

Orbit runs **hundreds of builds per day** across 100+ product teams. Every build follows the same general choreography — even though the specific "car model" (product) differs. Understanding this choreography means you can:

- **Debug any build failure** — you know exactly which step failed and what system was involved
- **Write new Jenkinsfiles** — you know the expected shape and what happens behind the scenes
- **Validate builds** — you know every checkpoint that should have fired

### The Cast of Characters

Think of the build as a play with specific actors:

| Actor | Role in the Play |
|---|---|
| **Jenkins controller** | The stage director — schedules scenes, holds the script |
| **pipeline-common** | The script itself — 54 reusable "scenes" every play uses |
| **Build node** | The performer — does the actual work (compiling, signing) |
| **Pypeline pod** | The stage manager — handles logistics between director and performer |
| **orbit CLI** | The performer's toolkit — signing tools, AV scanner, API client |
| **Radar** | The logbook — records everything that happens |
| **Artifactory** | The warehouse — stores finished products |
| **Signing services** | The notary — stamps binaries as authentic |
| **NPS / K8s** | The casting agency — finds and hires performers on demand |

---

## Layer 2 — The End-to-End Flow

### The 12-Step Journey

Every Orbit build follows this sequence. Some steps happen automatically (pipeline-common does them), some are the developer's responsibility, and some happen after the build is done.

```
  DEVELOPER                  JENKINS                    RADAR                     INFRASTRUCTURE
  ────────                   ───────                    ─────                     ──────────────
      │                         │                         │                            │
  1.  │── push code ──────────► │                         │                            │
      │                         │                         │                            │
  2.  │   ◄── webhook ─────────►│── read Jenkinsfile      │                            │
      │                         │                         │                            │
  3.  │                         │── GET config ──────────► │                            │
      │                         │   ◄── env vars ─────────│                            │
      │                         │                         │                            │
  4.  │                         │── provision node ───────────────────────────────────► │
      │                         │   ◄── node IP ──────────────────────────────────────│
      │                         │                         │                            │
  5.  │                         │── POST BuildRecord ────► │                            │
      │                         │   ◄── BuildRecordID ────│                            │
      │                         │                         │                            │
  6.  │                         │── POST BOM init ───────► │                            │
      │                         │── POST "Build started" ►│                            │
      │                         │                         │                            │
  7.  │                         │── checkout SCM ─────────────────────────────────────► │ (GitHub)
      │                         │── POST CodeExport ─────►│                            │
      │                         │                         │                            │
  8.  │                         │── run stages ───────────────────────────────────────► │ (build node)
      │                         │   prebuild → compile → prepackage → packaging       │
      │                         │   POST BuildStep ──────►│   (per stage)              │
      │                         │                         │                            │
  9.  │                         │── sign binaries ────────────────────────────────────► │ (signing svc)
      │                         │── POST SigningRecord ──►│                            │
      │                         │                         │                            │
 10.  │                         │── upload artifacts ─────────────────────────────────► │ (Artifactory)
      │                         │── POST ArtifactoryUrl ─►│                            │
      │                         │                         │                            │
 11.  │                         │── POST "BUILD passed" ──►│                           │
      │                         │── release node ─────────────────────────────────────► │
      │                         │                         │                            │
 12.  │── promote to RTQA ─────────────────────────────► │                            │
      │   (manual decision)     │                         │── trigger downstream       │
      │                         │                         │   (CDA, AV scan, jobs)     │
```

### What the Developer Writes vs What pipeline-common Does

This is a critical distinction. The developer writes a **Jenkinsfile** — a short script (typically 30-100 lines) that says *what* to build. pipeline-common handles the *how* — all the Radar calls, node provisioning, error handling, BOM tracking, and cleanup.

**Developer writes** (a real Jenkinsfile, simplified):
```groovy
buildProfile = new org.mcafee.orbitbuild()
env.BUILDVERSION = '19.5.0'

buildnode('rhel81_latest') {
    prebuild() {
        buildProfile.addGIT(instance: 'trellix', project: 'myapp', branch: 'main', target: 'src')
    }
    compile() {
        sh 'cd src && make all'
    }
    prepackage() {
        signing(files: ['src/output/myapp'], type: 'sha2', configuration: 'current')
    }
    packaging() {
        ziputils.createZip(fileName: 'myapp.zip', input: 'src/output')
        buildProfile.stashForUpload([includes: '**/*.zip'])
    }
    delivery() {
        buildProfile.uploadToArtifactory()
        buildProfile.publishBuildInfo()
    }
}
```

**pipeline-common does behind the scenes** (automatically):
- Provisions a build node via NPS or K8s
- Creates a Radar BuildRecord (gets a BuildRecordID)
- Initializes a BOM (Bill of Materials)
- Posts "Build started" milestone
- Wraps every `stage()` in timeout + error handling + Radar BuildStep tracking
- Checks out source code and records the commit SHA in the BOM
- Uploads console log to Artifactory on completion
- Posts "BUILD passed" or "BUILD failed" milestone
- Releases the build node back to NPS
- Sends email notifications

### The Two Numbering Systems

Orbit tracks two different things about a build, and confusing them is a common mistake:

| System | What It Tracks | Who Updates It | Granularity |
|---|---|---|---|
| **BuildStep** | Per-stage progress (Prebuild, Compile, etc.) | pipeline-common `stage.groovy` (automatic) | IN_PROGRESS → SUCCESS or FAILED |
| **BuildMilestone** | Overall build promotion (0→525 scale) | The team (manual Radar API call) | Build started(5) → BUILD PASSED(20) → RTQA(100) → ... → RTM(525) |

A stage can fail without regressing the milestone. The milestone only advances when someone explicitly calls `radar.updateBuildMileStoneInRadar()`. This is by design — teams control their own promotion gates.

---

## Layer 3 — Step-by-Step with Exact Code Paths

### Step 1: Trigger — How the Build Starts

**What happens:** A developer pushes code to GitHub Enterprise. A webhook fires and Jenkins picks up the change.

**The webhook mechanism:**
- Every Jenkins multibranch pipeline has a GitHub webhook registered during server provisioning (via `configure.py`)
- GitHub Enterprise sends a POST to `https://jenkins.orbit.corp.entsec.com/product/<team>/github-webhook/`
- The reverse proxy (`proxy.lua`) routes to the correct Jenkins master
- Jenkins evaluates branch filters from the multibranch pipeline config
- If the branch matches, Jenkins reads the `Jenkinsfile` from the path specified in Radar's `ScmScriptPath` field on the `BuildSystemJob` entity

**Alternative triggers:**
- Manual build from Jenkins UI (sets `params.*` from the Build With Parameters form)
- Scheduled builds (Jenkins `cron` trigger in the `properties([])` block)
- Cross-pipeline trigger via `orbit.triggerBuild()` — used by orchestrator jobs that fan out to child builds

### Step 2: Jenkinsfile Parsing — The First 5 Lines That Matter

When Jenkins reads a Jenkinsfile, the first things that execute are the top-level statements. These run **before any node is allocated**:

```groovy
buildProfile = new org.mcafee.orbitbuild()    // Create the build data accumulator
env.BUILDVERSION = '19.5.0'                    // REQUIRED — becomes ComponentVersion in Radar
env.EMAILONLYONFAILURE = 'true'                // Suppress success emails
env.skipECM = 'true'                           // Skip eCM milestone tracking
env.ORBIT_JOB_TYPE = 'Build'                   // Build type: Build, Package, BuildAndPackage
```

**Critical rule:** `env.BUILDVERSION` **must** be set at top level (scripted pipeline), before `buildnode()`. pipeline-common's decorator reads it during BuildRecord creation. If it's only in a `parameters {}` block or inside a `stage`, the BuildRecord POST gets a 400: `ComponentVersion field is required`.

**The buildProfile object:**
`org.mcafee.orbitbuild` (defined in `pipeline-common/src/com/mcafee/orbit/orbitbuild.groovy`) is the high-level data accumulator used by 117 out of 150 Orbit Jenkinsfiles. Key methods:
- `addGIT(...)` — records a Git clone + triggers BOM SCM entry
- `addECM(...)` — records an eCM dependency
- `addOrbit(...)` — records an Orbit component dependency
- `addArtifactory(...)` — records an Artifactory download
- `stashForUpload(...)` — stages files for artifact upload
- `uploadToArtifactory()` — uploads staged files + records checksums in Radar
- `publishBuildInfo()` — publishes JFrog BuildInfo to Artifactory

### Step 3: Configuration Fetch — Loading the Environment

**What happens:** Before any build node exists, pipeline-common fetches configuration from Radar.

**Code path:** `config.groovy` → `config.init()`

**Radar calls:**
1. `GET /v1/api/BuildConfiguration/GetValues` — fetches all config key-value pairs for this product
2. `GET /v1/api/GithubInstance/GetAll` — enumerates SCM servers, caches in `Cache.values`

**Environment injection** (`config.groovy:46`): Mirrors these values into `env.*` **only where currently null** — your top-level overrides win:

| Env Var | Source |
|---|---|
| `ARTIFACTORY_INSTANCE` | Radar config |
| `ARTIFACTORY_TIMEOUT` | Radar config |
| `ARTIFACTORY_URL` | Radar config |
| `DEBUGLEVEL` | Defaults to `'1'` if still null |
| `GIT_CLONE_TIMEOUT` | Radar config |
| `ORBIT_BUILD_ENV` | Radar config (DEV/QA/PROD) |
| `RADAR_ENVIRONMENT` | Radar config |
| `FS_{LINUX,MAC,WINDOWS}_SIGNING_SERVER_URL` | Radar config |
| `SKIP_ECM` | Mirrored from `env.skipECM` |

### Step 4: Node Provisioning — Getting a Build Machine

**What happens:** `buildnode('rhel81_latest')` (or `node('rhel81_latest')`) triggers pipeline-common's provisioning logic.

**Code path:** `buildnode.groovy` → `node.groovy`

**Decision tree** (`node.groovy:31-71`):

```
buildnode('<label>')
    │
    ├── mapLabel(label)     ← rewrites legacy names (e.g. mlos3_latest → cloud equivalent)
    │
    ├── Is label in Radar's CloudTemplateDetails?
    │   ├── YES → K8s path (kubernetes plugin pod template handles provisioning — fast, ~30s)
    │   └── NO  → NPS path (full VM provisioning — slow, 2-10 min)
    │
    └── NPS path:
        ├── Hop to 'pypeline' Jenkins agent container (runs on controller K8s cluster)
        ├── GET /v1/api/CostCenter/Get?productShortName=<P>
        ├── orbit nps -E prod provision-node --label X --product-name P --os <OS>
        │   ├── POST eportal.../CDAAPI/createPod (with Cost_Center, PUBLIC_KEY, Machine_Changes)
        │   └── poll GET eportal.../CDAAPI/getJobStatus?JobGuid=<g> (until pod ready)
        ├── GET eportal.../CDAStatus/getPodBuildJsonForJob?JobId=<g> → node IP + name
        ├── agent.CreateNode() + pypeline.connectNode() (SSH for Linux/Mac, JNLP for Windows)
        └── verify orbit-pypeline version matches env.ORBIT_PYPELINE_VERSION
            └── MISMATCH = FATAL → POST BuildResult: FAILED, build dies immediately
```

**Timeout:** The entire `node()` block is wrapped in `timeout([time: 1, unit: 'DAYS'])` — a hard 24-hour ceiling on any build.

**No auto-retry:** If NPS provisioning fails (ePortal timeout, no capacity), the build fails immediately. There is no built-in retry mechanism.

### Step 5: BuildRecord Creation — The Universal Join Key

**What happens:** Once on the build node, pipeline-common creates the Radar BuildRecord that ties everything together.

**Code path:** `node.groovy:259-318` → `radar.groovy:11-95` (the `radar()` decorator)

**Radar call:**
```
POST /v1/api/Build/BuildRecord
Body: {
    Branch: env.BRANCH_NAME,
    BuildMilestone: "Queued",
    BuildSystemJobName: env.JOB_NAME,
    Component: <component short name>,
    ComponentVersion: env.BUILDVERSION,     ← this is why BUILDVERSION must be set
    Product: <product short name>,
    Type: env.ORBIT_JOB_TYPE || "Build",
    Guid: env.orbitGUID || null,
    ...
}
Response: { BuildRecordID: 12345 }
```

**What happens next:**
1. `BuildRecordID` is stored globally via `orbit.buildRecordId(12345)` — immutable once set
2. `currentBuild.description` and `displayName` are updated in Jenkins UI
3. Build numbering depends on `ORBIT_JOB_TYPE`:
   - `Build` / `Default` → gets a `BuildNumber` from Radar's `Component.NextBuildNumber`
   - `Package` → gets `BuildNumber.PackageNumber` (repackage an existing build)
   - `BuildAndPackage` → gets both in one shot

### Step 6: BOM Initialization + Build Started Milestone

**What happens:** Immediately after the BuildRecord, pipeline-common initializes the Bill of Materials and posts the first milestone.

**Radar calls (in sequence):**

```
POST /v1/api/Bom/Bom
Body: { BuildRecordID: 12345, BomType: "BuildSystem Environment",
        BuildSystem: "Orbit", BuildSystemVersion: "2.11.0" }

POST /v1/api/Build/BuildMilestone
Body: { BuildRecordID: 12345, BuildMilestone: "Build started",
        Username: "svcacct-orbit-build" }
```

The "Build started" milestone advances the build's promotion state to **5** (the first non-zero state).

**Notification:** `notify.notifyBuild('started')` fires an email to `env.EMAIL_DL` — unless gated by `EMAIL_ONLY_ON_FAILURE` or `EMAILONLYONFAILURE`.

**Node record:**
```
POST /v1/api/Build/Node
Body: { BuildRecordID: 12345, Name: "orbit-node-abc123",
        JobGuid: "...", NodeLabel: "rhel81_latest" }
```

### Step 7: SCM Checkout — Getting the Code

**What happens:** For non-inline/non-replay jobs, pipeline-common checks out the source code.

**Code path:** `node.groovy:112` → `utils.checkoutBuildSHA('OrbitTempCheckoutDirectory', 'Build', lfsRepo)`

**What fires:**
1. `git clone` into `OrbitTempCheckoutDirectory/` using `ghe_trellix_ssh` credential
2. BOM code export recorded:
   ```
   POST /v1/api/Bom/CodeExport
   Body: { BomType: "Build", ScmType: "git", Commit: "<sha>",
           Branch: "<branch>", Url: "https://github.trellix.com/..." }
   ```
3. First Jenkins artifact archived: `build_record_id.txt` containing the BuildRecordID

### Step 8: The Build Stages — Where the Real Work Happens

**What happens:** The user's Jenkinsfile body executes. This is where the 5 canonical lifecycle stages run.

**The stage wrapper** (`stage.groovy:24-69`) — every stage is wrapped:

```groovy
stage('Compile', timeLimit: [time: 5, unit: 'HOURS']) {
    // ──► POST /v1/api/Build/BuildStep { StepName: "Compile", StepResult: "IN_PROGRESS" }
    // ... user's build commands ...
    // ──► POST /v1/api/Build/BuildStep { StepName: "Compile", StepResult: "SUCCESS" }
    //     (or "FAILED" if an exception is thrown)
}
```

**Default timeout:** 5 hours per stage. Override with `timeLimit: [time: 12, unit: 'HOURS']` for long builds.

**Error handling modes** (set via `onError` parameter):
- `ON_ERROR_ABORT` (default) — stage fails, downstream stages are skipped, build fails
- `ON_ERROR_FAIL` — stage fails, but downstream stages still run, build is marked FAILURE
- `ON_ERROR_CONTINUE` — stage is marked SUCCESS even if it threw, build continues as if nothing happened

#### Stage: Prebuild (116/150 Jenkinsfiles)

**Purpose:** Fetch dependencies, unzip, set up workspace. Mandatory per pipeline-common docs.

**Typical contents:**
```groovy
prebuild() {
    buildProfile.addGIT(instance: 'trellix', project: 'myapp', branch: 'release/19.5.x', target: 'src')
    buildProfile.addECM([project: 'AMCore', version: env.BUILDVERSION])
    buildProfile.addOrbit([component: 'SharedLibs'])
    ziputils.unzipFile(fileName: 'src/deps.zip', targetDir: env.WORKSPACE)
}
```

**Behind the scenes:** Each `addGIT`/`addECM`/`addOrbit` call triggers the corresponding `bom.*` method internally — recording every dependency in the BOM for reproducibility.

#### Stage: Compile (47/150 Jenkinsfiles)

**Purpose:** Run the actual build (msbuild, gradle, npm, cmake, etc.).

**The `buildKPIs` wrapper** — the most common way to compile:
```groovy
compile() {
    int rc = buildKPIs([
        buildCommand: 'msbuild Solution.sln /p:Configuration=Release',
        enableBullseye: true,       // parallel code-coverage build
        enableQwietAI: true,        // sequential static analysis scan
        buildLog: 'build.log',
    ])
}
```

**What `buildKPIs` does** (`buildKPIs.groovy:132`):
1. Runs the standard build command
2. In parallel (if enabled): runs a second build with Bullseye code-coverage instrumentation on a **new** `node(REUSE_LABEL)` — a separate build node
3. Sequentially (if enabled): runs QwietAI/ShiftLeft SAST scan
4. Radar calls:
   - `POST /v1/api/CodeCoverage/SetResults` (Bullseye results)
   - `POST /v1/api/QwietAi/Scan` (ShiftLeft results)

**Orchestrator pattern:** Some compile stages don't compile at all — they fan out to child builds:
```groovy
compile() {
    parallel(
        Kernel: { build job: '../Builds/kernel_build', wait: true, parameters: [...] },
        UserMode: { build job: '../Builds/usermode_build', wait: true, parameters: [...] },
        failFast: false
    )
}
```

#### Stage: Prepackage (55/150 Jenkinsfiles)

**Purpose:** Sign binaries, run static analysis, restructure files for packaging. This is the canonical home for `signing()` calls.

**Typical contents:**
```groovy
prepackage() {
    signing(files: ['build/output/binary.exe', 'build/output/driver.sys'],
            type: 'sha2', configuration: 'current')
    verdir.runVerdir()
    buildProfile.stashForUpload([includes: '**/*.zip'])
}
```

**The signing flow** (detailed in the Signing section below).

#### Stage: Packaging (61/150 Jenkinsfiles)

**Purpose:** Bundle everything into the consumable deliverable (ZIP, MSI, Docker image, etc.).

**Note:** The Radar BuildStep is named `Package` (singular), not "Packaging" — despite the wrapper being called `packaging()`.

**Typical contents:**
```groovy
packaging() {
    ziputils.createZip(fileName: 'release.7z', input: 'output/', password: env.PKG_PASSWORD)
    buildProfile.stashForUpload([includes: '**/*.7z'])
}
```

#### Stage: Delivery (86/150 Jenkinsfiles)

**Purpose:** Upload finished artifacts to Artifactory. Last canonical stage.

**The standard idiom:**
```groovy
delivery() {
    buildProfile.uploadToArtifactory()
    buildProfile.publishBuildInfo()
}
```

**What happens under the hood** (`artifacts.groovy:44-142`):

1. **Authenticate** with Artifactory using `artifact_trellix_cred` credential
2. **Compute SHA-256** for each file
3. **Upload** via `PUT artifactory.trellix.com/<repo>/<component>_<version>/b<buildNumber>/`
   - Repository path: `<component>-local/<component>_<version>/b<buildNumber>/`
   - Override with `env.ARTIFACTORY_REPOSITORY_OVERRIDE` for test/soak jobs
4. **Record in Radar** (one-shot):
   ```
   POST /v1/api/Build/ArtifactoryUrl
   Body: { BuildRecordID: 12345, ArtifactoryUrl: "https://artifactory.trellix.com/..." }
   ```
5. **Record checksums:**
   ```
   POST /v1/api/Bom/ArtifactoryDependency
   Body: { checksums for each uploaded file }
   ```
6. **Retry logic:** Wrapped in `utils.exponentialRetry(5, ARTIFACTORY_TIMEOUT)` — Artifactory is the most common flake point

### Step 9: Code Signing — The Trust Chain

**What happens:** Binaries are digitally signed so end users can verify authenticity.

**Code path:** `signing.groovy:72-89` → `pypeline.signing()` → `orbit signing sign-file`

**The signing flow:**

```
signing(files: ['binary.exe'], type: 'sha2', configuration: 'current', customCert: 'skyhigh')
    │
    ├── 1. Resolve certificate:
    │   GET /v1/api/Signing/GetSigningConfiguration?type=sha2&configuration=current&customCert=skyhigh
    │   Response: { CertName: "SkyhighSHA2_2024", ServiceUrl: "https://fastsigningsvr.corp.entsec.com" }
    │
    ├── 2. Delegate to orbit CLI:
    │   orbit signing sign-file -b <buildRecordId> -c SkyhighSHA2_2024 -t sha2 -f binary.exe
    │   │
    │   ├── Cloud path (AWS CloudHSM): POST to AWS signing service
    │   └── On-prem path (fs_client): submit-file → poll get-sign-status → get-signed-file
    │
    └── 3. Record in Radar:
        POST /v1/api/BuildSigning/Create
        Body: { BuildRecordID: 12345, CertificateIdentity: "SkyhighSHA2_2024",
                Tool: "sha2", Status: "Success", FileName: "binary.exe" }
```

**Signing types:**

| Type | Platform | Typical `customCert` | Use Case |
|---|---|---|---|
| `sha2` | Windows | `skyhigh`, `platform`, `mea` | Standard Windows binary signing |
| `sha2_cs` | Windows | | Cross-signed (SHA-1 + SHA-2 compatibility) |
| `ev_sign` | Windows | `evsign` | Extended Validation (higher trust) |
| `hlk_sign` | Windows | | Hardware Lab Kit (driver signing) |
| `mac` | macOS | `fireeye` | Mac application signing (`configuration: 'CURRENT'`) |
| `linux_kernel` | Linux | (none) | Kernel module signing |
| `rpm` | Linux | | RPM package signing |
| `deb` | Linux | | Debian package signing |
| `elf` | Linux | | ELF binary signing |
| `jar` | Cross-platform | | Java JAR signing |
| `android` | Android | | APK signing |

**Certificate configurations:** `current` / `previous` / `next` / `test` — teams can rotate certs without Jenkinsfile changes. Radar resolves the actual cert name.

**Mac notarization** — an additional step after signing:
```groovy
signing.notarizeFiles([files: 'path/to/app.dmg', mailDL: 'team@trellix.com'], wait = false)
```
Triggers a separate `MAC_Notarization` Jenkins job. **Must be called AFTER `uploadToArtifactory()`** — the notarization job needs to fetch the file from Artifactory.

### Step 10: AV Scanning — Checking for Malware

**What happens:** Built artifacts are scanned for malware before delivery.

**Two scanning paths:**

1. **Implicit scan** (most common): `artifacts.upload()` triggers an AV scan automatically unless `DISABLEAVSCAN=true` or `skipScan:true`

2. **Explicit scan** via `antivirus` step:
   ```groovy
   antivirus(['path/to/scan'], nodeID)
   // or
   antivirus.scanWorkspace(nodeID, jobGuid)
   ```

**Code path:** `antivirus.groovy:21-197` → `pypeline.runAvScan()` → `orbit avscan scan-workspace`

**Radar calls:**
```
POST /v1/api/Build/AvScanStatus
Body: { BuildRecordID: 12345, Status: "Successful" | "Positive" | "Failed" }
```

**The nuclear option — exit code 42:** If the AV scanner detects a positive (malware found):
1. Emails `ORBIT_CORE_TEAM_EMAIL`
2. Sets `Positive` AV flag in Radar
3. Posts `BUILD IS A THROW-AWAY` milestone (state 0)
4. Sets `currentBuild.result = 'FAILURE'`
5. **Calls `Jenkins.instance.doExit(null, null)`** — hard-kills the entire Jenkins JVM

This is deliberately extreme. A malware-positive build is a security incident — the build node is potentially compromised and must not be reused.

**AWS Batch AV scan** (triggered by milestone action at promotion state 20):
When a build reaches `BUILD PASSED` (state 20), Radar's `TriggerAvScan` action automatically submits an AWS Batch job to scan the artifacts asynchronously. This is separate from the in-pipeline scan.

### Step 11: Build Completion — Cleanup and Recording

**What happens:** After all stages finish (or a failure occurs), the `finally` block runs.

**Code path:** `node.groovy:294-317` (decorator finally) + `node.groovy:140-160` (outer finally)

**Sequence:**

```
Build stages complete (success or failure)
    │
    ├── POST /v1/api/Build/BuildMilestone
    │   Body: { BuildMilestone: "BUILD passed" }    ← state 20
    │   (or "BUILD failed" if any stage failed)
    │
    ├── If replay build:
    │   POST /v1/api/Build/BuildMilestone
    │   Body: { BuildMilestone: "BUILD IS A THROW-AWAY" }    ← resets to state 0
    │
    ├── notify.notifyBuild('SUCCESSFUL' | 'FAILED')
    │   └── Email to env.EMAIL_DL (or skip if null / EMAIL_ONLY_ON_FAILURE)
    │
    ├── POST /v1/api/Build/BuildResult
    │   Body: { BuildRecordID: 12345, Result: "SUCCESS" | "FAILED" }
    │
    ├── radar.markBuildComplete()
    │   └── Triggers Jenkins job 'ADMIN/uploadConsoleTextToArtifactory'
    │       └── retry(5) + try/catch — failure here does NOT fail the build
    │
    └── Node teardown (NPS-provisioned nodes only):
        ├── pypeline.releaseNode(nps.JobGuid)
        ├── agent.RemoveNode(nps.NodeName)
        └── UNLESS: currentBuild.result == 'FAILURE'
                     && env.KeepFailedNode == 'true'
                     && Radar.CanKeepNodeOnFailure(product)
            → Node is kept alive for debugging
```

### Step 12: Milestone Promotion — The Human Gates

**What happens:** After a successful build, the team manually promotes it through quality gates.

**Critical fact:** pipeline-common **never** advances a build past "Build started" (5) on its own. Even after every stage passes and "BUILD passed" (20) is posted, the build sits at state 20 until someone explicitly promotes it.

**The promotion chain:**

```
BUILD passed (20)       ← automatic (pipeline-common)
    │
    ▼ (manual — team decision)
RTQA (100)              ← "Ready To QA" — CDA can now pull artifacts
    │                      Radar triggers: TriggerJob, TriggerAvScan, Notify
    │
    ▼ (QA automation)
BVT PASSED (200)        ← Basic Verification Test passed
    │
    ▼ (release process)
RC (420)                ← Release Candidate
    │                      Radar triggers: SetRetainPermanentlyFlag
    │
    ▼ (release process)
RTS (500)               ← Ready To Ship
    │
    ▼ (release process)
RTM (525)               ← Released To Manufacturing (final)
```

**Validators that block promotion** (run before any advance):

| Validator | When | What It Checks |
|---|---|---|
| `MilestoneProgressionValidator` | Always (state >= 0) | Can only move forward (or repeat if `CanRepeatMilestoneLevel` is set) |
| `CleanedUpRecordValidator` | Always (state >= 0) | Blocks promotion if build was already cleaned up |
| `AvScanStatusMilestoneValidator` | State >= 100 (RTQA) | AV scan must be successful (if build has Artifactory URL) |
| `ValidateUserGroup` | Configurable threshold | Build creator must be in ROOT or a configured permission group |

**Actions that fire on promotion:**

| Action | Fires At State | What It Does |
|---|---|---|
| `TriggerJob` | 20 (BUILD PASSED) | Looks up `JobTriggerConfig` for the component, triggers downstream Jenkins jobs |
| `TriggerAvScan` | 20 (BUILD PASSED) | Submits AWS Batch AV scan job |
| `Notify` | 21 | Sends email to product subscription list |
| `TagGithub` | 90 | Creates git tag `ProductName_ComponentName_vVersion_bBuildNumber` |
| `SetRetainPermanentlyFlag` | 420 (RC) | Marks build for permanent retention (never auto-deleted) |

**BOM locking:** Before promotion to RTQA (100), the BOM should be locked:
```
POST /v1/api/Bom/LockBom
Body: { BuildRecordID: 12345 }
```
Forgetting this means CDA may reject the build for an unlocked BOM.

---

## The Complete API Call Sequence

Here is every Radar API call made during a typical successful build, in order:

```
 #  │ Endpoint                              │ When                       │ Who
────┼───────────────────────────────────────┼────────────────────────────┼──────────────────
 1  │ GET  BuildConfiguration/GetValues     │ Pipeline startup           │ config.groovy
 2  │ GET  GithubInstance/GetAll            │ Pipeline startup           │ config.groovy
 3  │ GET  CostCenter/Get                   │ Node provisioning          │ pypeline (NPS)
 4  │ POST Build/BuildRecord               │ On node, first thing       │ radar.groovy
 5  │ POST Bom/Bom                         │ Immediately after #4       │ bom.groovy
 6  │ POST Build/BuildMilestone            │ "Build started" (state 5)  │ radar.groovy
 7  │ POST Build/Node                      │ Register build node        │ radar.groovy
 8  │ POST Bom/CodeExport                  │ After SCM checkout         │ bom.groovy
 9  │ POST Build/BuildStep (IN_PROGRESS)   │ Enter prebuild             │ stage.groovy
10  │ POST Build/BuildStep (SUCCESS)       │ Exit prebuild              │ stage.groovy
11  │ POST Build/BuildStep (IN_PROGRESS)   │ Enter compile              │ stage.groovy
12  │ POST Build/BuildStep (SUCCESS)       │ Exit compile               │ stage.groovy
13  │ POST Build/BuildStep (IN_PROGRESS)   │ Enter prepackage           │ stage.groovy
14  │ GET  Signing/GetSigningConfiguration │ Resolve certificate        │ signing.groovy
15  │ POST BuildSigning/Create             │ Record signing result      │ signing.groovy
16  │ POST Build/BuildStep (SUCCESS)       │ Exit prepackage            │ stage.groovy
17  │ POST Build/BuildStep (IN_PROGRESS)   │ Enter packaging            │ stage.groovy
18  │ POST Build/BuildStep (SUCCESS)       │ Exit packaging             │ stage.groovy
19  │ POST Build/BuildStep (IN_PROGRESS)   │ Enter delivery             │ stage.groovy
20  │ POST Build/ArtifactoryUrl            │ Set artifact location      │ artifacts.groovy
21  │ POST Bom/ArtifactoryDependency       │ Record checksums           │ artifacts.groovy
22  │ POST Build/BuildStep (SUCCESS)       │ Exit delivery              │ stage.groovy
23  │ POST Build/BuildMilestone            │ "BUILD passed" (state 20)  │ node.groovy
24  │ POST Build/BuildResult               │ "SUCCESS"                  │ node.groovy
────┼───────────────────────────────────────┼────────────────────────────┼──────────────────
    │ TOTAL: ~24 Radar API calls per build │                            │
```

Additional calls if features are enabled:
- Bullseye: `POST CodeCoverage/SetResults`
- QwietAI: `POST QwietAi/Scan`
- Test results: `POST Test/TestRecord`, `POST Test/TestRecordResult`, `POST Test/TestCaseResult`
- AV scan: `POST Build/AvScanStatus`
- Symbols: `POST Build/SymbolsTransactionID`

---

## Build Profiles — How Build Type Affects the Flow

`env.ORBIT_JOB_TYPE` changes how build numbering works:

| Type | When | Build Number | Package Number | Example |
|---|---|---|---|---|
| `Build` (default) | Standard compilation | Auto-incremented from `Component.NextBuildNumber` | N/A | Build #42 |
| `Package` | Repackage existing build | Inherited from parent build | Auto-incremented | Build #42, Package #3 |
| `BuildAndPackage` | All-in-one | Auto-incremented | Auto-incremented | Build #43, Package #1 |

**Common pattern:** A BUILD job compiles once, then separate PACKAGE jobs repackage for different targets (Win/Mac/Linux variants, different cert profiles). One build → N packages.

---

## The orbit CLI — What Runs on the Build Node

Every build node has the `orbit` Python CLI installed at `/usr/local/orbit/pypeline/orbit`. Version is pinned per build via `env.ORBIT_PYPELINE_VERSION` (from Radar config).

**How Jenkins calls it:** The `pypeline` Groovy step has two lanes:

| Lane | Where It Runs | When |
|---|---|---|
| `pypeline.executeOnJenkinsServer(cmd)` | Inside the `pypeline` container on the Jenkins controller | Pre-build: config fetch, NPS provisioning, CDA polling |
| `pypeline.executeOnNode(cmd)` | On the provisioned build node | Build-time: signing, AV, Radar posts after node is up |

**Subcommands used during a build:**

| Subcommand | Example | Purpose |
|---|---|---|
| `orbit nps provision-node` | `orbit nps -E prod provision-node --label rhel81_latest --product-name MyApp --os Linux` | Request a VM from NPS/CDA |
| `orbit nps connect-node` | (Windows only) | POST to node's executor at `http://<ip>:9092/v1.0/execute` |
| `orbit nps release-node` | `orbit nps release-node --job-guid <guid>` | Return the VM to NPS |
| `orbit signing sign-file` | `orbit signing sign-file -b 12345 -c SkyhighSHA2 -t sha2 -f binary.exe` | Sign a file |
| `orbit avscan scan-workspace` | `orbit avscan scan-workspace --node-id 567 --job-guid <guid>` | Scan for malware |
| `orbit http` | (via request.groovy) | Generic HTTP bridge for Radar calls |
| `orbit version` | `orbit version` | Print installed version |

**Auth:** The CLI reads `RADAR_TOKEN` (preferred), `RADAR_TOKEN_FILE`, or `RADAR_USERNAME` + `RADAR_PASSWORD` from environment variables. `NETRC` is explicitly unset by `orbit_pypeline/__init__.py` to prevent credential leakage.

---

## Known Gotchas — What Trips People Up

### 1. Stage failure does NOT regress the milestone
A failed compile stage posts `BuildStep: Compile = FAILED` but the milestone stays at whatever it was. The team must explicitly call `radar.updateBuildMileStoneInRadar(buildMilestone: 'BUILD FAILED')` if they want the numeric scale to reflect it. Most teams don't — they just look at the BuildResult.

### 2. Milestone advance is always manual
pipeline-common posts "Build started" (5) and "BUILD passed" (20) automatically. Everything above 20 requires the team to call `updateBuildMileStoneInRadar('RTQA')` etc. Builds that "passed" but never hit 100 are invisible to CDA and validation.

### 3. Bullseye failure kills the whole build
`buildKPIs()` runs standard build + Bullseye in `parallel(failFast: true)`. If Bullseye is enabled but misconfigured, the entire build fails — not just coverage.

### 4. Pypeline version mismatch is fatal
`node.groovy:83-91` compares `pypeline.getVersion(false)` against `env.ORBIT_PYPELINE_VERSION`. Any mismatch → build dies before any user code runs. Fix: trigger a fresh build (Radar config may have updated).

### 5. No auto-retry on anything
Neither provisioning nor stages have built-in retry. Teams use `utils.exponentialRetry()` for flaky operations (Artifactory uploads, signing calls) and `retry(N) { ... }` for specific blocks.

### 6. Artifactory credential rotation
The `artifact_trellix_cred` token expires approximately every 12 months. Silent 401 errors = re-issue via JFrog UI and update the Vault. This is the #1 cause of "delivery suddenly stopped working."

### 7. `EMAIL_DL: null` = silent
No error, no exception — just no email. Teams can be surprised when a previously noisy job goes quiet because someone removed the `EMAIL_DL` environment variable from the Jenkins folder config.

### 8. The BOM must be locked before promotion
`POST /v1/api/Bom/LockBom` is required before promoting to RTQA (100). Forgetting it doesn't block the promotion in Radar, but downstream consumers (CDA) may reject the build for an unlocked BOM.

### 9. Replay builds get thrown away
If Jenkins detects this is a "replay" (re-run of the same pipeline), the decorator automatically posts `BUILD IS A THROW-AWAY` milestone (state 0) in the finally block. This prevents replayed builds from accidentally entering the promotion pipeline.

### 10. Three endpoints for one NPS provision
NPS provisioning isn't a single call — it's three:
1. `POST eportal createPod` → returns `JobGuid` immediately
2. `GET eportal getJobStatus` → poll until pod ready (2-10 min)
3. `GET CDAStatus getPodBuildJsonForJob` → returns the node IP and name

---

## Quick Reference — The Jenkinsfile Shape

Every Orbit Jenkinsfile follows this template:

```groovy
// ─── REQUIRED HEADER ───
buildProfile = new org.mcafee.orbitbuild()
env.BUILDVERSION = '<version>'

// ─── CONVENTIONAL HEADER ───
env.EMAILONLYONFAILURE = 'true'
env.ORBIT_TEST_JOB = 'true'
env.skipECM = 'true'
env.DEBUGLEVEL = '4'

properties([
    buildDiscarder(logRotator(numToKeepStr: '10')),
    parameters([
        string(name: 'buildNodeLabel', defaultValue: 'rhel81_latest'),
    ])
])

// ─── BUILD BODY ───
buildnode(params.buildNodeLabel ?: 'rhel81_latest') {
    global()    // expose tool paths

    prebuild() {
        // Fetch deps, set up workspace
    }

    compile() {
        // Build the code
    }

    prepackage() {
        // Sign binaries
    }

    packaging() {
        // Bundle deliverables
    }

    delivery() {
        buildProfile.uploadToArtifactory()
        buildProfile.publishBuildInfo()
    }
}
```

**What NOT to do** — common anti-patterns:

| Mistake | Consequence | Fix |
|---|---|---|
| Use declarative `pipeline { }` syntax | `BUILDVERSION` not set when decorator reads it → 400 error | Use scripted pipelines |
| Write `@Library('pipeline-common@development') _` | `Could not find any definition of libraries [pipeline-common@development]` | pipeline-common is pre-loaded as `orbit` via FSSCM — no `@Library` needed |
| Put `BUILDVERSION` only in `parameters { }` | Not promoted to `env.BUILDVERSION` in newer plugins → 400 error | Set `env.BUILDVERSION` at top level |
| Wrap `orbitDocker(...)` in `packaging { }` | Nested stages — `orbitDocker` creates its own 3 stages | Call `orbitDocker()` directly inside `buildnode { }` |
| Call `bom.*` methods directly | All `bom.*` methods are `private` — `MissingMethodException` | Use `buildProfile.addGIT/addECM/addOrbit/addArtifactory` |
| Skip `prebuild()` entirely | Missing "Prebuild" BuildStep in Radar — validation audits flag it | Include even if empty: `prebuild() { log.info('no-op') }` |
| Use `println` for logging | Bypasses level gating, pollutes console uploads | Use `log.info()` / `log.debug()` |

---

## Mermaid: The Complete Build Sequence

```mermaid
sequenceDiagram
    participant Dev as Developer
    participant GHE as GitHub Enterprise
    participant JM as Jenkins Master
    participant PC as pipeline-common
    participant PP as Pypeline Pod
    participant NPS as NPS / K8s
    participant BN as Build Node
    participant Radar as Radar API
    participant Art as Artifactory
    participant Sign as Signing Service

    Dev->>GHE: git push
    GHE->>JM: webhook POST
    JM->>PC: Load Jenkinsfile
    
    rect rgb(240, 248, 255)
        Note over PC,Radar: Configuration Phase
        PC->>Radar: GET BuildConfiguration/GetValues
        PC->>Radar: GET GithubInstance/GetAll
    end

    rect rgb(255, 248, 240)
        Note over PC,NPS: Provisioning Phase
        PC->>PP: Create pypeline pod
        PP->>NPS: provision-node
        NPS-->>PP: node IP + name
        PP->>BN: SSH/JNLP connect
        PP->>BN: Verify pypeline version
    end

    rect rgb(240, 255, 240)
        Note over PC,Radar: Registration Phase
        PC->>Radar: POST Build/BuildRecord → BuildRecordID
        PC->>Radar: POST Bom/Bom (init BOM)
        PC->>Radar: POST Build/BuildMilestone (Build started)
        PC->>Radar: POST Build/Node
        PC->>GHE: git clone (SCM checkout)
        PC->>Radar: POST Bom/CodeExport
    end

    rect rgb(255, 255, 240)
        Note over BN,Radar: Build Stages
        loop Each stage (prebuild → compile → prepackage → packaging → delivery)
            PC->>Radar: POST Build/BuildStep (IN_PROGRESS)
            BN->>BN: Execute stage body
            PC->>Radar: POST Build/BuildStep (SUCCESS)
        end
    end

    rect rgb(255, 240, 245)
        Note over BN,Sign: Signing (during prepackage)
        PC->>Radar: GET Signing/GetSigningConfiguration
        BN->>Sign: orbit signing sign-file
        Sign-->>BN: signed binary
        PC->>Radar: POST BuildSigning/Create
    end

    rect rgb(240, 245, 255)
        Note over BN,Art: Delivery
        BN->>Art: PUT artifacts
        PC->>Radar: POST Build/ArtifactoryUrl
        PC->>Radar: POST Bom/ArtifactoryDependency
    end

    rect rgb(245, 255, 245)
        Note over PC,NPS: Completion
        PC->>Radar: POST Build/BuildMilestone (BUILD passed)
        PC->>Radar: POST Build/BuildResult (SUCCESS)
        PC->>NPS: releaseNode + RemoveNode
    end

    rect rgb(255, 245, 238)
        Note over Dev,Radar: Manual Promotion (later)
        Dev->>Radar: POST Build/BuildMilestone (RTQA)
        Radar->>Radar: Run validators + actions
        Note right of Radar: TriggerJob, TriggerAvScan,<br/>Notify, TagGithub,<br/>SetRetainPermanentlyFlag
    end
```

---

## Source Code Annotations (T13 Deep Dive)

These details come from reading `vars/*.groovy` source directly. They add precision to the descriptions above.

### Node OS Detection — Label-Prefix to remoteFS

When `node.groovy` registers a new Jenkins slave via `agent.CreateNode()`, it determines the working directory (`remoteFS`) from the label's prefix:

```groovy
private String getRemoteFS(String label) {
    if (label.startsWith('w'))          return 'E:\\'          // Windows (wXXX labels)
    if (label.startsWith('osxarm') ||
        label.startsWith('osx'))        return '/Users/orbit'   // Mac
    return '/home/orbit'                                        // Linux (default)
}
```

This is why Windows build paths start with `E:\` and Linux paths start with `/home/orbit`. The label is the sole signal — OS is not fetched from Radar for this purpose.

### orbit.Store — Build Number Formats

The `orbit.Store` class stores two forms of the build number:

```groovy
buildNumber      = "19.5.0-42"    // full: "<version>-<counter>" — used in artifact paths
buildNumberOnly  = "42"           // just the counter — used in Radar fields
packageNumber    = "3"            // only set for ORBIT_JOB_TYPE = 'Package'
```

Both are mirrored to `env.*` immediately on set:
- `env.ORBIT_BUILD_NUMBER = "19.5.0-42"`
- `env.ORBIT_BUILD_NUMBER_ONLY = "42"`

**Practical**: when constructing Artifactory download paths for a specific build, use `env.ORBIT_BUILD_NUMBER_ONLY` as the `<buildNumber>` component of the path `<component>-local/<component>_<version>/b<buildNumber>/`.

### Radar HTTP Calls — The Exact Mechanism

Every `POST /v1/api/...` call in the API sequence table above flows through `request.groovy` like this:

```
request.post(url: 'https://radar.../Build/BuildRecord', body: {...}, token: 'orbit_radar_cred')
    │
    ├── Write body to: $WORKSPACE/.orbit/http-0003847291-request.json
    ├── Run: orbit http --request-file <req> --response-file <resp>
    │        (via pypeline.executeOnNode() on build node)
    │        (or pypeline.executeOnJenkinsServer() if master:true)
    ├── Read: $WORKSPACE/.orbit/http-0003847291-response.json
    └── Call fixNullInObject() to replace JSONNull with Groovy null
```

The 10-digit zero-padded random number avoids collisions when parallel stages make simultaneous HTTP calls (e.g., stage entry AND a signing call firing at the same instant).

### ArtifactoryUrl — The One-Shot Guard

The API sequence shows `POST Build/ArtifactoryUrl` fires once per build (call #20). This is enforced by a static flag:

```groovy
private static class ArtifactoryState {
    static boolean isUrlSetInRadar = false
}
```

If a Jenkinsfile calls `artifacts.upload()` twice (binaries then symbols), only the first call hits Radar. The second call silently skips. Radar returns 409 on duplicates — this guard prevents that error.

### agent.groovy — Where Slave Registration Happens

Step 4 (node provisioning) says "SSH/JNLP connect." Under the hood, this is two sequential Jenkins Java API calls in `agent.groovy`:

1. `agent.CreateNode(name, remoteFS, javaPath, ip)` → calls `Jenkins.instance.addNode(node)` + `Jenkins.instance.save()`
2. For Linux: controller immediately initiates SSH connection to `ip:22` using `orbit_node_ssh` credential
3. For Windows: controller waits for the agent to call back via JNLP using the secret from `agent.GetJnlpSecretForNode(name)` → `Jenkins.instance.getComputer(name).getJnlpMac()`

The `@NonCPS` annotation on all these methods is required because Jenkins Java API calls cannot run inside Groovy CPS-transformed code.

---

## Cross-References

- **How nodes get provisioned**: [03-build-node-provisioning](03-build-node-provisioning.md)
- **The two-agent architecture**: [04-two-agent-dance](04-two-agent-dance.md)
- **How traffic reaches Jenkins**: [05-networking](05-networking.md)
- **Radar's data model and API surface**: [06-radar-backend](06-radar-backend.md)
- **The pipeline-common shared library**: [08-pipeline-common](08-pipeline-common.md) (next)
- **Complete vars/ step reference with signatures**: [13-pipeline-vars-deepdive](13-pipeline-vars-deepdive.md) (T13)
- **Credentials and signing certificates**: [09-credentials-security](09-credentials-security.md) (upcoming)
