# Ticket 8: pipeline-common — The Shared Library That Powers Every Build

> **Prerequisites**: [00-foundations](00-foundations.md) (CI/CD, Jenkins, shared libraries), [01-orbit-overview](01-orbit-overview.md) (platform map), [07-build-lifecycle-e2e](07-build-lifecycle-e2e.md) (end-to-end flow)

---

## Layer 1 — The Restaurant Operations Manual

### What Is pipeline-common?

Imagine a restaurant chain with 100+ locations. Every restaurant serves different food (products), but they all follow the **same operations manual**: how to open the kitchen, how to check food safety, how to log inventory, how to clean up. That manual is pipeline-common.

pipeline-common is a **shared Groovy library** containing 54 reusable "steps" that every Orbit build uses. When a developer writes a Jenkinsfile, they're writing **what** to build — pipeline-common handles **how**: creating Radar records, provisioning build nodes, uploading artifacts, handling errors, sending notifications.

### Why Does It Exist?

Without pipeline-common, every product team would need to:
- Write their own code to talk to Radar (~24 API calls per build)
- Handle build node provisioning and cleanup themselves
- Implement error handling, retries, and timeout logic
- Build their own code signing integration
- Figure out artifact upload + BOM tracking from scratch

That's thousands of lines of infrastructure code, duplicated across 100+ teams, all slightly different. pipeline-common centralizes it into one maintained library, so Jenkinsfiles can be 30-100 lines instead of 3,000.

### How Does It Get Loaded?

This is a **common mistake** new developers make. pipeline-common is NOT loaded with `@Library`. It's pre-installed on every Jenkins master:

- **How it arrives**: Mounted as a filesystem directory via FSSCM (FileSystem SCM) at `/var/jenkins_config/pipeline-common`
- **How Jenkins knows about it**: Registered as the implicit global library named `orbit` (NOT `pipeline-common`)
- **What this means**: Every Jenkinsfile can call `buildnode()`, `stage()`, `signing()`, etc. without any import statement
- **The mistake to avoid**: Writing `@Library('pipeline-common@development') _` will fail with `Could not find any definition of libraries [pipeline-common@development]`

---

## Layer 2 — Architecture and Categories

### The Three Layers of pipeline-common

```
pipeline-common/
├── vars/           ← 54 pipeline steps (the public API)
│   ├── node.groovy         ← provisioning + decorator chain
│   ├── stage.groovy         ← stage wrapper + error handling
│   ├── radar.groovy         ← all Radar API calls
│   ├── signing.groovy       ← code signing
│   ├── artifacts.groovy     ← Artifactory integration
│   ├── ... (49 more)
│
├── src/            ← Supporting classes (internal)
│   ├── org/mcafee/
│   │   ├── orbitbuild.groovy    ← the buildProfile object
│   │   └── CauseChain.groovy    ← build trigger tracking
│   └── com/mcafee/orbit/
│       ├── Artifact.groovy      ← artifact data model
│       ├── Build.groovy         ← build data model
│       ├── Credentials.groovy   ← credential helpers
│       ├── Log.groovy           ← logging internals
│       ├── Process.groovy       ← process execution
│       ├── Runner.groovy        ← command runner
│       ├── Utils.groovy         ← shared utilities
│       └── Parameters.groovy    ← parameter handling
│
├── resources/      ← Static assets loaded at runtime
│   └── org/mcafee/
│       ├── gradle/init.gradle   ← enterprise Gradle repo config
│       ├── manifest/            ← Perl manifest driver
│       └── *.html               ← email templates
│
└── test/           ← Spock BDD tests
    └── com/mcafee/orbit/
        ├── CoverageSpec.groovy
        ├── LogSpec.groovy
        └── UtilsSpec.groovy
```

### The Step Categories

The 54 steps fall into 7 functional groups. Think of them as departments in the restaurant:

```mermaid
mindmap
  root((pipeline-common))
    Orchestration
      node / buildnode
      prebuild
      compile
      prepackage
      packaging
      delivery
      stage
      skipStage
    Build Tools
      buildKPIs
      simpleworkflow
      gradle
      maven
      visualstudio
    Signing & Security
      signing
      antivirus
      bullseye
      qwietAI
    Delivery
      artifacts
      orbitDocker
      symbols
      swid
      epo
    Integration
      radar
      bom
      config
      orbit
      ecm
      notify
      request
      pypeline
    Utility
      log
      utils
      execute
      git
      ziputils
      manifest
      agent
      arguments
      global
      rethrow
      cli
      jenkins
      jenkins_server
    Deprecated
      buildnode
      coverity
      globalyzer
      gpg
      httpwrapper
      predelivery
      secureenv
      testing
      verdir
      whitelisting
```

### How the Steps Compose

pipeline-common uses a **decorator pattern** — steps wrap around each other like nesting dolls, each adding one capability:

```
buildnode('rhel81_latest') {        ← node.groovy: provisions + wraps EVERYTHING
    │
    ├── config.init()               ← fetch Radar config, inject env vars
    ├── timeout(1 DAY)              ← hard ceiling
    ├── provision NPS/K8s node      ← allocate compute
    ├── verify pypeline version     ← version gate
    ├── radar() decorator           ← create BuildRecord, init BOM, post milestones
    │
    └── YOUR CODE RUNS HERE
        │
        ├── prebuild() {            ← stage.groovy: timeout + error handling + Radar BuildStep
        │       buildProfile.addGIT(...)     ← triggers bom.scmBOM() internally
        │   }
        ├── compile() {
        │       sh 'make all'
        │   }
        ├── prepackage() {
        │       signing(...)        ← resolves cert via Radar, delegates to pypeline CLI
        │   }
        ├── packaging() {
        │       ziputils.createZip(...)
        │   }
        └── delivery() {
                artifacts.upload(...)        ← upload + record checksums + Radar
            }
```

### The buildProfile Object

The most important "invisible" piece of pipeline-common is `org.mcafee.orbitbuild` — instantiated as `buildProfile` in 117 out of 150 Orbit Jenkinsfiles.

Think of buildProfile as a **shopping cart**. As the build progresses, you "add" things to the cart — Git repos, eCM dependencies, Orbit components, Artifactory downloads. Each addition triggers the corresponding BOM entry in Radar. At the end, `uploadToArtifactory()` ships everything in the cart to the warehouse.

```groovy
buildProfile = new org.mcafee.orbitbuild()

// During prebuild — add dependencies to the cart
buildProfile.addGIT(instance: 'trellix', project: 'myapp', branch: 'main', target: 'src')
buildProfile.addECM([project: 'AMCore', version: '19.5.0'])
buildProfile.addOrbit([component: 'SharedLibs'])
buildProfile.addArtifactory([component: 'ESP', version: '11.0.0', buildNumber: '100', files: ['sdk.zip']])

// During packaging — stage files for upload
buildProfile.stashForUpload([includes: '**/*.zip'])

// During delivery — ship the cart
buildProfile.uploadToArtifactory()     // uploads all stashed files
buildProfile.publishBuildInfo()         // publishes JFrog BuildInfo metadata
```

**Behind the scenes**, each `add*` method fires the corresponding `bom.*` call — `addGIT` triggers `bom.scmBOM`, `addECM` triggers `bom.eCMBOM`, etc. This is why `bom.*` methods are all `private` — users should never call them directly.

---

## Layer 3 — Step-by-Step Deep Dive

### The Orchestration Steps

These steps form the skeleton of every build. They don't do "real work" — they establish the structure that everything else hangs on.

#### `node.groovy` / `buildnode.groovy` — The Main Orchestrator

**Used by:** 128/150 Jenkinsfiles

`buildnode.groovy` is a 7-line deprecated shim that delegates to `node.groovy`. Both are accepted entry points — keep using `buildnode` because that's what 128/150 files do.

`node.groovy` is the single most complex file in pipeline-common. It handles:

1. **Configuration fetch** (`config.init()`) — GET from Radar, inject into env vars (only where null)
2. **Label mapping** (`mapLabel(label)`) — rewrite legacy template names to current equivalents
3. **Provisioning dispatch** — K8s (fast, ~30s) vs NPS (slow, 2-10 min) based on CloudTemplateDetails
4. **Version gate** — compare installed pypeline version against expected; mismatch = fatal
5. **BuildRecord creation** — the `radar()` decorator that creates the universal join key
6. **SCM checkout** — clone source code, record commit SHA in BOM
7. **User closure execution** — finally runs your `{ ... }` body
8. **Cleanup** — post milestones, release node, upload console log

**Key methods:**

| Method | Purpose |
|---|---|
| `call(label, options, body)` | Main entry point — provisions, decorates, runs body, cleans up |
| `decorator(body)` | Inner wrapper — creates BuildRecord, inits BOM, posts milestones |
| `mapLabel(label)` | Rewrites legacy template names via Radar config |

**The timeout wrap:** Everything inside `node()` is wrapped in `timeout([time: 1, unit: 'DAYS'])` — a hard 24-hour ceiling. There is no way to override this from the Jenkinsfile.

#### `stage.groovy` — The Stage Wrapper

**Used by:** Every lifecycle stage (prebuild, compile, prepackage, packaging, delivery) delegates to this

`stage.groovy` overrides Jenkins' native `stage` step. Every call:

1. Sets `env.current_stage` for downstream error reporters
2. Wraps in `timeout()` (default 5 hours)
3. Wraps in `catchError()` for controlled failure handling
4. Posts `radar.markBuildStep(IN_PROGRESS)` on entry
5. Runs the body
6. Posts `radar.markBuildStep(SUCCESS)` or `FAILED` on exit

**The three error handling modes:**

| Mode | What Happens | When to Use |
|---|---|---|
| `ON_ERROR_ABORT` (default) | Stage fails → downstream stages skipped → build fails | Standard — one failure should stop everything |
| `ON_ERROR_FAIL` | Stage fails → build marked FAILURE → downstream stages still run | When later stages have independent cleanup |
| `ON_ERROR_CONTINUE` | Stage is marked SUCCESS even if it threw → build continues | Rare — for truly optional stages |

```groovy
// Standard — abort on failure
compile() { sh 'make all' }

// Continue even if this stage fails
stage('Optional Analysis', onError: 'ON_ERROR_CONTINUE') {
    qwietAI(language: 'java', pathToCode: '.')
}
```

#### The Five Lifecycle Wrappers

Each is a thin wrapper around `stage.groovy` with a fixed stage name:

| Wrapper | Radar BuildStep Name | Default Timeout | Notes |
|---|---|---|---|
| `prebuild()` | `Prebuild` | 5 hours | Docs say **mandatory** — even if empty |
| `compile()` | `Compile` | 5 hours | |
| `prepackage()` | `Prepackage` | 5 hours | |
| `packaging()` | `Package` (singular!) | 5 hours | Note the name mismatch |
| `delivery()` | `Delivery` | 5 hours | |

All accept `timeLimit: [time: 12, unit: 'HOURS']` to override the default 5-hour ceiling.

### The Integration Steps — Talking to External Systems

#### `radar.groovy` — The Radar API Client

**Used by:** Every build (implicitly via the decorator), 12/150 Jenkinsfiles call directly

This is the Radar integration hub. Every other step that needs to talk to Radar goes through methods defined here.

**Key methods:**

| Method | Radar Endpoint | When Called |
|---|---|---|
| `call()` (decorator) | `POST Build/BuildRecord` | Once — inside `node()` decorator |
| `updateBuildMileStoneInRadar(args)` | `POST Build/BuildMilestone` | "Build started", "BUILD passed/failed" |
| `markBuildStep(name, result)` | `POST Build/BuildStep` | Entry/exit of every stage |
| `setArtifactoryUrlInRadar(url)` | `POST Build/ArtifactoryUrl` | Once — during delivery |
| `postArtifacts(checksums)` | `POST Bom/ArtifactoryDependency` | After artifact upload |
| `createNodeRecord(...)` | `POST Build/Node` | After node is provisioned |
| `addBuildSigningInRadar(args)` | `POST BuildSigning/Create` | After each signing operation |
| `getSigningConfiguration(type, config, cert)` | `GET Signing/GetSigningConfiguration` | Before signing |
| `markBuildComplete()` | Triggers `uploadConsoleTextToArtifactory` | In the finally block |
| `getBuildSystemJobId(product, component, job)` | `GET BuildSystemJob/...` | For `orbit.triggerBuild` |
| `triggerOrbitBuild(jobId, ...)` | `POST Build/TriggerBuild` | Cross-pipeline triggers |
| `setBullseyeResults(...)` | `POST CodeCoverage/SetResults` | After Bullseye runs |
| `uploadShiftLeftScanDetails(...)` | `POST QwietAi/Scan` | After QwietAI runs |
| `updateAvScanFlag(status)` | `POST Build/AvScanStatus` | After AV scan |
| `sendSymbolsTransactionID(log)` | `POST Build/SymbolsTransactionID` | After symbol upload |

**How auth works:** Every Radar call goes through `request.groovy`, which uses `withCredentials` to inject `orbit_radar_cred` as a Bearer token. The actual HTTP call is delegated to the `orbit http` CLI subcommand.

#### `config.groovy` — Configuration from Radar

**Called:** Once per build, by `node.groovy` during initialization

Fetches configuration key-value pairs from Radar and injects them into environment variables. Critical design decision: **only sets env vars where they are currently null** — your top-level overrides always win.

**Methods:**

| Method | Purpose |
|---|---|
| `init()` | One-time initialization — fetch all configs, inject env vars |
| `call(key)` | Get a single config value by key (cached after init) |
| `group(key)` | Get a group of config values |
| `array(key)` | Get an array config value |

**Env vars injected by config.init():**

| Env Var | Purpose |
|---|---|
| `ARTIFACTORY_INSTANCE` | Which Artifactory server to use |
| `ARTIFACTORY_TIMEOUT` | Upload/download timeout |
| `ARTIFACTORY_URL` | Artifactory base URL |
| `DEBUGLEVEL` | Log level (defaults to `'1'` = ERROR) |
| `GIT_CLONE_TIMEOUT` | Git clone timeout |
| `ORBIT_BUILD_ENV` | Environment: DEV/QA/PROD |
| `RADAR_ENVIRONMENT` | Passed as `-E` to every pypeline subprocess |
| `FS_*_SIGNING_SERVER_URL` | Per-platform signing server URLs |
| `SKIP_ECM` | Mirrored from `env.skipECM` |

#### `bom.groovy` — Bill of Materials Tracking

**Every method is `private`** — user Jenkinsfiles must NOT call `bom.*` directly.

BOM tracking records every input and output of a build for reproducibility. The methods are invoked internally by other steps:

| Internal Method | Triggered By | What It Records |
|---|---|---|
| `initBOM()` | `radar.call()` | Build system name and version |
| `scmBOM()` | `buildProfile.addGIT()` | Git repo, branch, commit SHA |
| `eCMBOM()` | `buildProfile.addECM()` | eCM dependency, version |
| `orbitBOM()` | `buildProfile.addOrbit()` | Orbit component dependency |
| `lockBOM()` | Manual call before RTQA promotion | Freezes the BOM |

#### `notify.groovy` — Email Notifications

**Used by:** The decorator (automatically), rarely called directly

Sends HTML emails for build events (STARTED, SUCCESSFUL, FAILED).

**Gating logic** (evaluated in this order):
1. `env.EMAIL_DL` is null → `DO NOT NOTIFY` (silent skip, no error)
2. `env.SEND_CUSTOM_EMAILS` is true → always send
3. `env.EMAIL_ONLY_ON_FAILURE` or `env.EMAILONLYONFAILURE` is true → skip STARTED and SUCCESSFUL
4. `env.EMAIL_ON_STARTED` is false → skip STARTED only

**Email templates** live in `resources/org/mcafee/`:
- `default.html` — failure/started template
- `success.html` — successful build template
- `triggerfailure.html` — cross-pipeline trigger failure

#### `request.groovy` — The HTTP Client

**Used by:** Every step that calls Radar or any HTTP API

This is NOT a raw curl wrapper. It's a structured HTTP client that:

1. Writes the request as JSON to `$WORKSPACE/.orbit/http-<random>-request.json`
2. Calls `pypeline.executeOnNode('orbit http -i <file> -o <file>')` (or `executeOnJenkinsServer` when `master: true`)
3. Reads the response JSON
4. Handles `withCredentials` for auth (`orbit_radar_cred` → Bearer token)
5. Retries 3 times with 3-minute timeout
6. Throws on `status >= 400` unless `fail: false`

**The two execution lanes:**
- `master: false` (default) — runs on the build node via `executeOnNode`. Used for most Radar calls during the build.
- `master: true` — runs on the Jenkins controller via `executeOnJenkinsServer`. Used during provisioning (before a build node exists).

#### `orbit.groovy` — Cross-Pipeline Triggers and Metadata

**Used by:** 18/150 Jenkinsfiles directly

Two responsibilities:

**1. Cross-pipeline triggering:**
```groovy
Map result = orbit.triggerBuild('ProductName', 'ComponentName', 'JobName', branch, parameters, wait, timeout)
// result = { JobUrl: '...', orbitGUID: '...' }
```
Internally: looks up the job ID via `radar.getBuildSystemJobId()`, then triggers via `radar.triggerOrbitBuild()`. On failure, sends a trigger-failure email and rethrows.

**2. Immutable build metadata:**
```groovy
orbit.buildRecordId()       // get
orbit.buildRecordId(12345)  // set (once — throws if you try to change it)
orbit.buildSha()
orbit.buildNumber()
orbit.packageNumber()
```
Backed by `orbit.Store` — set-once accessors that also mirror into `env.*` vars (`BUILD_RECORD_ID`, `BUILD_SHA`, `ORBIT_BUILD_NUMBER`, `ORBIT_PACKAGE_NUMBER`).

### The Build Tool Steps

#### `buildKPIs.groovy` — The Standard Build Wrapper

**Used by:** 47/150 Jenkinsfiles (via `compile()` stage)

The "do a build" helper that runs up to three things in parallel:

```
buildKPIs(buildCommand: 'msbuild Solution.sln', enableBullseye: true, enableQwietAI: true)
    │
    ├── Standard build (always)
    │   └── sh/bat buildCommand
    │
    ├── Bullseye build (parallel, on a SECOND node via node(REUSE_LABEL))
    │   └── bullseye(sourceDir: ..., buildCmd: buildCommand, ...)
    │   └── POST CodeCoverage/SetResults to Radar
    │
    └── QwietAI scan (sequential, after builds complete)
        └── qwietAI(language: ..., pathToCode: ...)
        └── POST QwietAi/Scan to Radar
```

**Key behavior:**
- Uses `parallel(failFast: true)` for standard + Bullseye → if Bullseye is misconfigured, the whole build fails
- Auto-disables KPIs via Radar config (`DISABLEQWIETAI` / `DISABLEBULLSEYE`)
- Bullseye runs on a **separate build node** (`node(REUSE_LABEL)`) — a fresh VM just for coverage
- Returns QwietAI status (0 = success)
- Asserts `REUSE_LABEL` is set (must be inside `node {}`)

#### Compile Tool Wrappers

| Step | Tool | Integration Level |
|---|---|---|
| `gradle` | Gradle (via Wrapper) | Full — injects enterprise repo via `init.gradle`, pulls Artifactory creds, delegates to `buildKPIs` |
| `maven.mavenMain` | Maven | Partial — no Bullseye/QwietAI/Radar integration |
| `visualstudio` | Visual Studio (devenv) | Full — resolves devenv path by version (9-17), delegates to `buildKPIs` |
| `simpleworkflow` | Generic | Thin wrapper around `buildKPIs` |
| `execute` | Any shell command | OS-agnostic dispatcher (`isUnix() ? sh : bat`) |

### The Signing & Security Steps

#### `signing.groovy` — Code Signing

**Used by:** 67/150 Jenkinsfiles

The canonical entry for all code signing flows. Internal structure:

```groovy
signing(files: ['binary.exe'], type: 'sha2', configuration: 'current', customCert: 'skyhigh')
```

**What happens:**
1. `radar.getSigningConfiguration(type, configuration, customCert)` → resolves cert name + server URL
2. `pypeline.signing(certName, type, files, removeExistingSignatures)` → calls `orbit signing sign-file`
3. `radar.addBuildSigningInRadar(...)` → records result in Radar (success or failure)

**Signing types and their platforms:**

| Type | Platform | Typical customCert |
|---|---|---|
| `sha2` | Windows | `skyhigh`, `platform`, `mea` |
| `sha2_cs` | Windows | (cross-signed) |
| `ev_sign` | Windows | `evsign` |
| `hlk_sign` | Windows | (Hardware Lab Kit) |
| `mac` | macOS | `fireeye` |
| `linux_kernel` | Linux | (none) |
| `rpm` | Linux | |
| `deb` | Linux | |
| `elf` | Linux | |
| `jar` | Cross-platform | |
| `android` | Android | |

**Certificate configurations:** `current` / `previous` / `next` / `test` — teams rotate certs without Jenkinsfile changes.

**20+ deprecated shims** exist (`EVSign`, `HLKSign`, `PPLSigning`, `signRPM`, etc.) — all `@Deprecated(['signing()'])`. They emit warnings and redirect to the canonical `signing()` call. Five (`gpgSign`, `serverSignFiles`, `jarSigning`, `SignLssMcAfeeSHA1[_CS]`, `digitalSign`) throw `error()` — fully removed.

**Mac notarization** — separate step, must come AFTER `uploadToArtifactory()`:
```groovy
signing.notarizeFiles([files: 'path/to/app.dmg', mailDL: 'team@trellix.com'], wait = false)
// Triggers a separate MAC_Notarization Jenkins job that fetches from Artifactory
```

#### `antivirus.groovy` — AV Scanning

**Used by:** 4/150 directly (most rely on the implicit scan in `artifacts.upload`)

**The exit code 42 nuclear option:**
If the AV scanner finds malware:
1. Email `ORBIT_CORE_TEAM_EMAIL`
2. Set `Positive` AV flag in Radar
3. Post `BUILD IS A THROW-AWAY` milestone (state 0)
4. Set `currentBuild.result = 'FAILURE'`
5. **Call `Jenkins.instance.doExit(null, null)`** — hard-kills the entire JVM

This is deliberately extreme — a malware-positive build is a security incident.

#### `bullseye.groovy` — Code Coverage

**Used by:** 5/150 directly (usually invoked via `buildKPIs(enableBullseye: true)`)

Wraps a build in Bullseye instrumentation:
1. `cov01 --on` (enable instrumentation)
2. `covselect --deleteAll` (reset previous data)
3. Run the build command
4. Run test executable
5. `cov01 --off`
6. Upload `.cov` and `.xml` files to Artifactory
7. `radar.setBullseyeResults(...)` to record results

#### `qwietAI.groovy` — Static Analysis (SAST)

**Used by:** Via `buildKPIs(enableQwietAI: true)` typically

Self-installing — downloads the `sl` binary from `cdn.shiftleft.io` (Linux) or `files.orbit.corp.entsec.com` (Windows). Uses `shiftleft_token` credential. Posts results to `radar.uploadShiftLeftScanDetails(...)`.

### The Delivery Steps

#### `artifacts.groovy` — Artifactory Integration

**Used by:** 2/150 directly (everyone goes through `buildProfile.uploadToArtifactory`)

Two operations:

**Upload** (`artifacts.upload`):
1. Authenticate with Artifactory using `artifact_trellix_cred`
2. Build upload spec for path `<component>-local/<component>_<version>/b<buildNumber>/`
3. Compute SHA-256 checksums
4. Upload files
5. One-shot `radar.setArtifactoryUrlInRadar(url)`
6. `radar.postArtifacts(checksums)` for BOM tracking
7. Wrapped in `utils.exponentialRetry(5, ARTIFACTORY_TIMEOUT)` — Artifactory is the most common flake point

**Download** (`artifacts.download`):
- Standard mode: requires `component`, `version`, `buildNumber` — builds the Artifactory path automatically
- Root mode: arbitrary `repo/path/` with custom credentials

**Override for test/soak:** `env.ARTIFACTORY_REPOSITORY_OVERRIDE` redirects all uploads away from production repos.

#### `orbitDocker.groovy` — Docker Image Builds

**Used by:** Teams building Docker images (not captured in orbit-validation count)

Self-contained Docker pipeline that fires **three Jenkins stages**:
1. `DockerBuild` — `docker build`
2. `DockerTest` — optional test run
3. `DockerPublish` — push to registries (including `latest` tag on master)

**Anti-pattern warning:** Do NOT wrap `orbitDocker()` in `packaging { }` — it creates its own stages. Call it at top level inside `buildnode { }`.

#### `symbols.groovy` — Windows Symbol Server

**Used by:** 1/150 directly (usually implicit via delivery)

Windows-only. Runs `symstore.exe add` to upload PDB files to the symbol server. **Only runs when** `ORBIT_BUILD_ENV == 'PROD'` OR `ORBIT_TEST_JOB == true`.

### The Utility Steps

#### `log.groovy` — Structured Logging

**Used by:** 54/150 Jenkinsfiles (migration from `println` incomplete)

Level-gated logging controlled by `env.DEBUGLEVEL`:

| Level | Value | Method | When |
|---|---|---|---|
| ERROR | 1 | `log.error('msg')` | Always shown |
| WARN | 2 | `log.warn('msg')` | DEBUGLEVEL >= 2 |
| INFO | 3 | `log.info('msg')` | DEBUGLEVEL >= 3 |
| DEBUG | 4 | `log.debug('msg')` | DEBUGLEVEL >= 4 |
| (always) | — | `log.echo('msg')` | Always shown (bypasses level) |

**Format:** `[HH:mm:ss.SSS] LEVEL [file.method()] message`

**Lazy evaluation** — the optional second-arg closure avoids computing expensive strings at suppressed levels:
```groovy
log.debug('Environment dump', { env.getEnvironment().collect { "${it.key}=${it.value}" }.join('\n') })
// The closure only executes if DEBUGLEVEL >= 4
```

#### `utils.groovy` — The Utility Swiss Knife

**Used by:** 61/150 Jenkinsfiles

The most commonly used utilities:

| Method | Purpose |
|---|---|
| `exponentialRetry(retries, timeout, sleepTime) { }` | Retry with exponential backoff — the canonical retry harness |
| `isNullOrEmptyString(val)` | Null/empty check (Groovy's `?.empty` has CPS issues) |
| `silentCmd(cmd)` / `silentCmdWithStatus(cmd)` | Run command with stdout suppressed |
| `formatPathForOS(path)` | Convert path separators for current OS |
| `mapNetworkFolder(cred, server, folder, drive)` | Mount SMB network share (Windows) |
| `runRobocopy(src, dest, file, flags)` | Windows file copy with retry |
| `splitJenkinsJobName(name)` | Parse `product/component/job` from `JOB_NAME` |
| `searchAndReplace(file, search, replace)` | File content substitution |
| `deleteFiles(pattern)` | Delete files by glob |
| `defineBuildParameters()` | Expose build metadata as env vars |
| `checkoutBuildSHA(dir, type, lfsRepo)` | SCM checkout with BOM recording |

**Deprecated methods (don't use):** `postJSON` → `request.post`, `createZip`/`unzipFile` → `ziputils.*`, `encodeURL`/`decodeURL` → native Groovy, `printlnDebug`/`printDebug`/`log` → `log.*`, `stageError`/`stageFinal`/`uploadSDKDocs`.

#### `git.groovy` — Git Operations

**Methods:**
- `gitMain(instance, project, branch, target, ...)` — Clone a GHE repo with optional LFS support, record in BOM
- `getCommitMessage(path)` — Get the latest commit message

Uses `ghe_trellix_ssh` credential for authentication. Timeout governed by `GIT_CLONE_TIMEOUT` from Radar config.

#### `pypeline.groovy` — The orbit CLI Bridge

**Two execution lanes:**

| Lane | Where | When |
|---|---|---|
| `executeOnJenkinsServer(cmd)` | pypeline container on Jenkins controller | Before build node exists (config fetch, NPS provisioning) |
| `executeOnNode(cmd)` | Provisioned build node | During build (signing, AV, Radar posts) |

**Higher-level wrappers:**
- `provisionNode(...)` — NPS provision sequence
- `connectNode(...)` — SSH/JNLP connection
- `releaseNode(jobGuid)` — Return node to NPS
- `getVersion(throwOnError)` — Get installed pypeline version
- `signing(cert, type, files, ...)` — Sign files via orbit CLI
- `runAvScan(locations, log)` — AV scan via orbit CLI

Both lanes wrap commands in `withCredentials()` to inject `RADAR_TOKEN`, `CDA_PASSWORD`, `ARTIFACTORY_PASSWORD_*`.

#### `arguments.groovy` — Parameter Validation

A utility step used by other steps to validate their input maps:
```groovy
arguments([
    files:    [type: 'list',    mandatory: true],
    type:     [type: 'string',  mandatory: true],
    config:   [type: 'string',  default: 'current'],
])
```
Checks types, enforces mandatory params, applies defaults. Used internally by signing, artifacts, etc.

---

## Step Dependency Graph

Understanding which steps call which other steps is essential for debugging:

```mermaid
flowchart TD
    JF[Jenkinsfile] --> BN[buildnode / node]
    BN --> CFG[config.init]
    BN --> PP_PROV[pypeline.provisionNode]
    BN --> RADAR_DEC[radar decorator]
    RADAR_DEC --> BOM_INIT[bom.initBOM]
    RADAR_DEC --> NOTIFY_START[notify.notifyBuild started]
    
    JF --> PB[prebuild]
    JF --> CP[compile]
    JF --> PP_STG[prepackage]
    JF --> PKG[packaging]
    JF --> DLV[delivery]
    
    PB --> STG[stage]
    CP --> STG
    PP_STG --> STG
    PKG --> STG
    DLV --> STG
    
    STG --> RADAR_STEP[radar.markBuildStep]
    RADAR_STEP --> REQ[request]
    REQ --> PP_EXEC[pypeline.executeOnNode]
    
    JF --> BKPI[buildKPIs]
    BKPI --> BS[bullseye]
    BKPI --> QAI[qwietAI]
    
    JF --> SIGN[signing]
    SIGN --> RADAR_CERT[radar.getSigningConfiguration]
    SIGN --> PP_SIGN[pypeline.signing]
    SIGN --> RADAR_REC[radar.addBuildSigningInRadar]
    
    JF --> ART[artifacts.upload]
    ART --> RADAR_URL[radar.setArtifactoryUrlInRadar]
    ART --> RADAR_ART[radar.postArtifacts]
    ART --> UTILS_RETRY[utils.exponentialRetry]
    
    JF --> AV[antivirus]
    AV --> PP_AV[pypeline.runAvScan]
    AV --> RADAR_AV[radar.updateAvScanFlag]
    
    BN --> NOTIFY_END[notify.notifyBuild final]
    BN --> RADAR_RESULT[radar.markBuildComplete]
    BN --> PP_REL[pypeline.releaseNode]
    
    style BN fill:#4a90d9,color:#fff
    style STG fill:#e6a23c,color:#fff
    style REQ fill:#67c23a,color:#fff
    style PP_EXEC fill:#909399,color:#fff
```

---

## The Frequency Hierarchy

How often each step appears across ~150 real Orbit Jenkinsfiles:

| Tier | Steps | Count | Interpretation |
|---|---|---|---|
| **Universal** | `buildnode`, `buildProfile` | 117-128 | Every real build uses these |
| **Standard** | `prebuild`, `delivery` | 86-116 | Part of the expected lifecycle |
| **Common** | `signing`, `packaging`, `utils`, `prepackage`, `log`, `compile` | 47-67 | Used by most product builds |
| **Moderate** | `global`, `verdir`, `orbit`, `ziputils`, `visualstudio` | 14-30 | Specific use cases |
| **Targeted** | `radar` (direct), `stage` (explicit), `skipStage`, `manifest`, `bullseye`, `antivirus` | 1-12 | Specialized or implicit |
| **Indirect** | `request`, `ecm`, `bom`, `notify`, `predelivery` | 0 | Called only by other steps, never directly |

**Key insight:** Most teams interact with pipeline-common through `buildProfile.*` methods, not by calling individual steps. The steps marked "0 direct calls" are heavily used — just not directly by Jenkinsfiles.

---

## The Five Jenkinsfile Archetypes

Every Orbit Jenkinsfile fits one of five patterns. Knowing which archetype you're working with tells you which steps matter:

### 1. Smoke / Sandbox
**Purpose:** Prove a node label works, test Artifactory connectivity, minimal viable pipeline
**Steps used:** `buildnode`, `stage`, `sh`/`bat`
**Lines:** ~30
**Copy from:** `ENS-QA/Artifactory_Test`

### 2. Soak Runner (Full Product Build)
**Purpose:** Full real product build re-executed for regression/perf soaking
**Steps used:** ALL 5 lifecycle wrappers, `buildProfile.*`, `buildKPIs`, `signing`, `ziputils`
**Lines:** 80-200
**Copy from:** `soak-test-jobs/AMCoreSoak.groovy`

### 3. Signing Job
**Purpose:** Pull binaries, sign them, push them back
**Steps used:** `buildProfile.addArtifactory`, `signing()` (in `retry(5)`), `delivery`
**Lines:** 50-100
**Copy from:** `EVHLKSigning.groovy`

### 4. Multi-Product Orchestrator
**Purpose:** Fan out to many child builds across OS images
**Steps used:** `compile()` (as orchestrator), `parallel`, `build job:` or `orbit.triggerBuild`
**Lines:** 50-150
**Copy from:** `NpsTestScript.groovy` (Groovy) or `trigger_master_builds.py` (Python, preferred)

### 5. PDSVAL Runner (Loadable Step)
**Purpose:** Reusable Jenkins step that can't go into pipeline-common
**Steps used:** Custom stages, `return this` at end for `load` consumers
**Lines:** 30-80
**Copy from:** `pdsval_runner.groovy`

---

## Gotchas and Anti-Patterns

### Common Mistakes

| Mistake | Error You Get | Fix |
|---|---|---|
| `@Library('pipeline-common@development') _` | `Could not find any definition of libraries [pipeline-common@development]` | Don't write it — library is pre-loaded as `orbit` |
| `pipeline { }` (declarative) | BuildRecord 400: `ComponentVersion field is required` | Use scripted pipelines |
| `BUILDVERSION` only in parameters | `BUILDVERSION` not in `env.*` when decorator reads it | Set `env.BUILDVERSION` at top level |
| `bom.initBOM()` in Jenkinsfile | `MissingMethodException` — all `bom.*` methods are `private` | Use `buildProfile.addGIT/addECM/addOrbit` |
| `orbitDocker()` inside `packaging {}` | Nested stages — `orbitDocker` creates its own 3 stages | Call at top level inside `buildnode {}` |
| Skipping `prebuild()` | Missing "Prebuild" BuildStep in Radar — validation flags it | Include even if empty |
| `println` for logging | Bypasses level gating, pollutes console uploads | Use `log.info()` / `log.debug()` |
| Deprecated signing shims | Warnings + audit clutter | Use canonical `signing(type: ...)` |
| `sh 'hostname'` on rhel81 | Binary missing on minimal RHEL containers | Use `uname -n` |
| `buildnode('mlos3_latest')` | Broken pip configs on QA → pypeline install fails | Use `rhel81_latest` or parameterize |
| No `parameters([...])` in `properties([...])` | First build has no UI parameters | Always declare the parameter contract |

### Design Decisions Worth Understanding

**Why scripted over declarative?** pipeline-common's `node()` reads `env.BUILDVERSION` before executing the user's closure. Declarative's `environment {}` block applies inside the agent — too late. This is a fundamental architectural constraint that forces all Orbit builds to use scripted pipelines.

**Why FSSCM over @Library?** FSSCM mounts the library as a directory, so updates are filesystem operations (no Artifactory roundtrip). The library is pinned to a specific tag per environment (e.g., `Pipeline-common-2.36.1`), not a branch. This means production builds always use the production-tagged version.

**Why are bom.* methods private?** To enforce consistency. If teams called `bom.scmBOM()` directly, they might forget parameters or double-count dependencies. By routing through `buildProfile.addGIT()`, the BOM is always populated correctly.

**Why `parallel(failFast: true)` for Bullseye?** This is actually a controversial decision — if Bullseye is misconfigured, it kills the entire build, not just the coverage step. The rationale was "if you enable coverage, you care about it." In practice, this causes unexpected failures when the Bullseye license expires or the coverage toolchain is broken.

---

## Environment Variable Reference

pipeline-common reads and sets dozens of environment variables. Here's the ownership map:

| Var | Set By | Required? | Used By |
|---|---|---|---|
| `BUILDVERSION` | Jenkinsfile top-level | **REQUIRED** | radar.groovy (ComponentVersion) |
| `RADAR_API` | Jenkins controller global | **REQUIRED** | Every Radar call |
| `ORBIT_PYPELINE_VERSION` | Jenkins controller global | **REQUIRED** | node.groovy (version gate) |
| `EMAIL_DL` | Jenkins folder env / Jenkinsfile | CONVENTIONAL | notify.groovy |
| `EMAILONLYONFAILURE` | Jenkinsfile top-level | CONVENTIONAL | notify.groovy |
| `ORBIT_TEST_JOB` | Jenkinsfile top-level | CONVENTIONAL | artifacts, symbols |
| `skipECM` | Jenkinsfile top-level | CONVENTIONAL | config.groovy |
| `DEBUGLEVEL` | Jenkinsfile top-level | CONVENTIONAL | log.groovy |
| `ORBIT_JOB_TYPE` | Jenkinsfile top-level | OPTIONAL | radar.groovy (build type) |
| `ARTIFACTORY_REPOSITORY_OVERRIDE` | Jenkinsfile top-level | OPTIONAL | artifacts.groovy |
| `KeepFailedNode` | Jenkinsfile top-level | OPTIONAL | node.groovy (teardown) |
| `BUILD_RECORD_ID` | orbit.Store (auto) | Auto-set | Downstream stages |
| `ORBIT_BUILD_NUMBER` | orbit.Store (auto) | Auto-set | Artifactory paths |
| `REUSE_LABEL` | node.groovy (auto) | Auto-set | buildKPIs (parallel node) |

---

## Layer 4 — Source Code Annotations (T13 Deep Dive)

This section adds code-level details derived from reading `vars/*.groovy` directly. These fill gaps in the conceptual layers above.

### global.groovy — The Read-Only Constants Object

`global.groovy` is not a callable step — it's a singleton CpsScript with `setProperty` overridden to throw, making every field effectively final at runtime.

**Library version**:

```groovy
String BuildSystemVersion = '2.11.0'
```

**Log level constants** (used by `log.groovy` comparisons):

```groovy
int ORBIT_DEBUG = 4    // log.debug() threshold
int ORBIT_INFO  = 3    // log.info() threshold
int ORBIT_WARN  = 2    // log.warn() threshold
int ORBIT_ERROR = 1    // log.error() threshold (default DEBUGLEVEL)
int ORBIT_FATAL = 0    // always shown
```

**HTTPS proxy** (injected into subprocess env):

```groovy
String HTTPS_PROXY = 'proxy.ess.gslb.entsec.com:9090'
```

**Windows tool paths** (all under `E:\Tools\`):

```groovy
String WIN_7ZIP     = 'E:\\Tools\\7-zip\\7z.exe'
String WIN_GIT      = 'E:\\Tools\\git\\bin\\git.exe'
String WIN_PYTHON   = 'E:\\Tools\\Python39\\python.exe'
String WIN_PERL     = 'E:\\Tools\\strawberry\\perl\\bin\\perl.exe'
String WIN_CMAKE    = 'E:\\Tools\\CMake\\bin\\cmake.exe'
String WIN_SIGNTOOL = 'E:\\Tools\\Windows Kits\\10\\bin\\x64\\signtool.exe'
```

**Linux tool paths**:

```groovy
String UNIX_GIT      = '/usr/bin/git'
String UNIX_PYTHON   = '/usr/bin/python3'
String UNIX_7ZIP     = '/usr/bin/7za'
String UNIX_RPMBUILD = '/usr/bin/rpmbuild'
```

**Radar URL map** — the full `getRadarUrl()` map (all keys prefixed with `radarPostURLBase + '/'`):

| Key | Path Suffix | Usage |
|---|---|---|
| `AddBuildLog` | `Build/BuildLog` | Upload log text |
| `AddBuildRecordData` | `Build/BuildRecord` | Create BuildRecord |
| `AddBuildResult` | `Build/BuildResult` | Post final result |
| `AddBuildSigning` | `buildsigning/create` | Record signing op |
| `AddBuildStepData` | `Build/BuildStep` | Per-stage tracking |
| `GetSigningConfiguration` | `Signing/Config` | Cert resolution |
| `InitBOM` | `bom/Bom` | Initialize BOM |
| `LockBOM` | `bom/LockBom` | Freeze BOM |
| `nodeRecord` | `Build/Node` | Record node provisioning |
| `triggerOrbitBuild` | `BuildSystemJob/trigger` | Cross-pipeline trigger |
| `UpdateBuildMilestone` | `Build/BuildMilestone` | Milestone advancement |
| `SetNote` | `build/note` | Attach note to build |
| `ArtifactoryUrl` | `Build/ArtifactoryUrl` | Record Artifactory URL |
| `ArtifactoryDependency` | `Bom/ArtifactoryDependency` | Record artifact checksums |
| `GetBuildSystemJobId` | `BuildSystemJob/GetBuildSystemJobsByProductId` | Job lookup for triggers |

**Immutability**: `global.setProperty()` throws `MissingPropertyException`. Any attempt to assign `global.WIN_GIT = 'something'` fails at runtime.

---

### orbit.Store — Exact Class Structure

The `orbit.Store` inner class is the build's in-memory state. Each field uses a synchronized set-once pattern:

```groovy
final class Store {
    private static int buildRecordId       = 0      // 0 = not set
    private static String buildSha         = null
    private static String buildNumber      = null    // e.g. "19.5.0-42"
    private static String buildNumberOnly  = null    // e.g. "42"
    private static String packageNumber    = null
    private static String buildNodes       = null    // comma-separated

    static synchronized void setBuildRecordId(def value) {
        if (this.@buildRecordId == 0) {
            this.@buildRecordId = value as int
            env.BUILD_RECORD_ID = value.toString()   // ← always mirrors to env.*
        } else {
            throw new Exception("Build record id already set")
        }
    }
    // All other setters follow the same pattern
}
```

**Key consequence**: Once `setBuildRecordId` is called, `env.BUILD_RECORD_ID` is also set automatically. When debugging why a downstream step has the build record ID, check `env.BUILD_RECORD_ID` — it's populated automatically by the Store.

**Zero-value sentinel**: `buildRecordId` uses `0` (not `null`) as the "not set" sentinel because Groovy `int` can't be `null`. This is why `orbit.buildRecordId()` returning `0` means "BuildRecord not yet created."

---

### request.groovy — Exact File Protocol

The file-based HTTP bridge uses a specific naming convention:

```groovy
// File naming uses paddedRandomNumber() → 10-digit zero-padded integer
// e.g.: /tmp/http-0003847291-request.json
//       $WORKSPACE/.orbit/http-0003847291-response.json

def call(Map options) {
    def number = paddedRandomNumber()
    withCredentials([usernamePassword(credentialsId: 'orbit_radar_cred', ...)]) {
        retry(3) {
            timeout(time: 3, unit: 'MINUTES') {
                String requestFile, responseFile
                if (options.master) {
                    requestFile  = "/tmp/http-${number}-request.json"
                    responseFile = "/tmp/http-${number}-response.json"
                } else {
                    requestFile  = "$env.WORKSPACE/.orbit/http-${number}-request.json"
                    responseFile = "$env.WORKSPACE/.orbit/http-${number}-response.json"
                }
                List<String> cmd = ['http', '--request-file', requestFile, '--response-file', responseFile]
                if (options.master) {
                    new File(requestFile).text = JsonOutput.toJson(options)
                    pypeline.executeOnJenkinsServer(cmd, [...])
                    data = new JsonSlurperClassic().parseText(new File(responseFile).text)
                } else {
                    writeJSON(file: requestFile, json: options)
                    pypeline.executeOnNode(cmd)
                    data = fixNullInObject(readJSON(file: responseFile))
                }
            }
        }
    }
}
```

**`fixNullInObject()`**: Groovy's JSON parser returns `net.sf.json.JSONNull` objects for JSON `null` values. Standard `== null` checks return `false` for `JSONNull`. This method recursively walks Maps and Lists replacing `JSONNull` with Groovy `null`. Without it, null-checks on Radar response fields silently fail.

**Why not direct HTTP?** The `orbit http` CLI handles SSL, authentication token refresh, and Radar-specific error interpretation. Delegating through the CLI means the library doesn't need to bundle an HTTP client or handle certificate changes.

---

### agent.groovy — Jenkins Java API Calls

`agent.groovy` provides `@NonCPS` wrappers for Jenkins Java API calls. All methods bypass CPS transformation (required for Jenkins API access).

**`CreateNode`** — registers a new Jenkins slave:

```groovy
@NonCPS
private void CreateNode(def name, def remoteFS, String javaPath, def ip = null) {
    def launcher = new JNLPLauncher()               // Windows: JNLP pull
    if (ip) {                                        // Linux/Mac: SSH push
        launcher = new SSHLauncher(ip, 22, 'orbit_node_ssh')
        launcher.setSshHostKeyVerificationStrategy(new NonVerifyingKeyVerificationStrategy())
        launcher.setJavaPath(javaPath)
    }
    def node = new DumbSlave(name, remoteFS, launcher)
    node.setLabelString(name)           // label = name (how it's found by node() call)
    node.setNodeDescription('Dynamic node provisioned via NPS.')
    node.setNumExecutors(1)
    node.setMode(Node.Mode.NORMAL)
    node.setRetentionStrategy(new RetentionStrategy.Always())
    Jenkins.instance.addNode(node)
    Jenkins.instance.save()             // persists to config.xml
}
```

**`GetJnlpSecretForNode`** — retrieves the Windows node's JNLP secret (needed so the remote agent can call back):

```groovy
@NonCPS
String GetJnlpSecretForNode(def name) {
    return Jenkins.instance.getComputer(name).getJnlpMac()
}
```

**`RemoveNode`** — deregisters after build:

```groovy
@NonCPS
void RemoveNode(def name) {
    Jenkins.instance.nodes.find { it.name == name }?.getComputer().doDoDelete()
    Jenkins.instance.save()
}
```

**`IsDockerNode`**: checks if `node.nodeDescription` contains `'Docker Node'` OR `node.labelString` contains `'kubernetes_agent'`.

**Connection model summary**:

| OS | Launcher | Auth | Who initiates |
|---|---|---|---|
| Linux / Mac | `SSHLauncher(ip, 22, 'orbit_node_ssh')` | SSH key via `orbit_node_ssh` cred | Controller pushes |
| Windows | `JNLPLauncher()` | JNLP secret via `getJnlpMac()` | Agent pulls (JNLP callback) |

---

### config.groovy — Cache Includes GitHub Instances

The `Cache.values` list is populated by two Radar calls, not one:

```groovy
private void init() {
    if (Cache.values.isEmpty()) {
        // 1. Product configuration key-value pairs
        Cache.values = request.get(
            url: "${env.RADAR_API}/BuildConfiguration/GetValues",
            token: 'orbit_radar_cred',
            master: true
        )
        // 2. GitHub Enterprise instance list — appended to the SAME cache
        def instances = request.get(
            url: "${env.RADAR_API}/GithubInstance/getAll",
            token: 'orbit_radar_cred',
            master: true
        )
        Cache.values.addAll(instances)
        injectEnvVars()
    }
}
```

`call(key)` searches the combined list: `Cache.values.find { it.Key == key }?.Value`. This means `config('github_instance')` can return GHE instance data using the same lookup API as configuration values.

---

### artifacts.groovy — ArtifactoryState Singleton

The `ArtifactoryState` static class ensures `setArtifactoryUrlInRadar` is called **at most once per build**, even if multiple `artifacts.upload()` calls happen in parallel:

```groovy
private static class ArtifactoryState {
    static boolean isUrlSetInRadar = false
}

private void setArtifactoryUrlInRadar() {
    if (!ArtifactoryState.isUrlSetInRadar) {
        ArtifactoryState.isUrlSetInRadar = true
        radar.setArtifactoryUrlInRadar(env.ARTIFACTORY_URL)
    }
    // Subsequent calls are no-ops — flag is already true
}
```

**Why this matters**: Radar rejects duplicate `ArtifactoryUrl` POST calls with a 409. In builds with multiple artifact upload steps (e.g., separate uploads for binaries and symbols), only the first call actually hits Radar. The rest are silently skipped.

**The Artifactory path**: built as `<component>-local/<component>_<version>/b<buildNumber>/`. Example: `myapp-local/myapp_19.5.0/b42/binary.zip`. Override with `env.ARTIFACTORY_REPOSITORY_OVERRIDE`.

---

## Layer 5 — src/ Class Relationships (T14 Deep Dive)

`vars/` steps are the public API of pipeline-common. `src/` contains the typed backing classes that the modern steps delegate into. Two separate hierarchies exist — see [14-pipeline-internals](14-pipeline-internals.md) for the full deep-dive. The diagram below shows how they relate:

```mermaid
classDiagram
    class Build {
        +getLog() Logger
        +getConfig() Map
        +getArtifacts() BuildArtifacts
        -internals: BuildInternals
    }
    class BuildInternals {
        +log: Logger
        +env: Environment
        +context: Context
        +config: BuildConfiguration
        +toolbox: AgentToolbox
        -artifacts: BuildArtifacts
    }
    class Context {
        +sh() bat() stash() unstash()
        +withCredentials() withEnv()
        +execute(command)
        +getArtifacts() getBom() getRadar()
    }
    class BuildConfiguration {
        +BUILD_VERSION: String
        +JOB_NAME: String
        +HIERARCHY: BuildHierarchy
        +ORBIT_BUILD_ENV: String
        +toMap() Map
    }
    class BuildArtifactsHandler {
        +stashList: List
        +buildInfo: ArtifactoryBuildInfo
        +stashNumber: int
    }
    class RunnerWithParameters~T~ {
        +run(T args)
        +run(Map args)
        +run(Closure args)
        #call(T args)*
        -getParametersInstance()
    }
    class Parameters {
        +fromMap(Map)
        +fromClosure(Closure)
        +validate()
        +isOptional(field)
    }
    class orbitbuild {
        +@Field stashNumber: int
        +@Field stashList: List
        +@Field buildInfo
        +addGIT(Map)
        +addECM(Map)
        +addOrbit(Map)
        +stashForUpload(Map)
        +uploadToArtifactory()
        +publishBuildInfo()
    }

    Build --> BuildInternals : private
    BuildInternals --> Context : wraps SerializableScript
    BuildInternals --> BuildConfiguration : reads env.*
    BuildInternals --> BuildArtifacts : lazy
    BuildArtifacts --> BuildArtifactsHandler : delegates
    BuildArtifactsHandler --> RunnerWithParameters : stash/upload/download ops
    RunnerWithParameters --> Parameters : hydrate + validate
    BuildConfiguration --> BuildHierarchy : parses JOB_NAME
```

### The two entry points

| Entry | Package | Style | Used by |
|---|---|---|---|
| `new Build(script, config)` | `com.mcafee.orbit` | OOP, typed | Modern Jenkinsfiles using the Build API |
| `new org.mcafee.orbitbuild()` | `org.mcafee` | Script-style, `@Field` state | 117/150 existing Jenkinsfiles (most common) |

Both work. They don't share inheritance. The `orbitbuild` script-style approach is what you'll encounter most frequently in real Orbit Jenkinsfiles.

### The Context bridge (why src/ can call vars/)

Classes in `src/` can't directly call Jenkins pipeline steps (`sh`, `stash`, etc.) because those are CPS-transformed closures in `vars/`. `Context` solves this by capturing the `SerializableScript` reference and delegating all step calls through it. Every `src/` class that needs to run a shell command or stash a file holds a `Context` instance.

```
Jenkinsfile (vars/ scope)
    └── orbitbuild.addOrbit() [src/org/mcafee/]
            └── context.getArtifacts() → script.artifacts [back to vars/]
                    └── artifacts.download(...)
```

### The Parameters + Runner pattern

Any `src/` class that needs flexible invocation (Map, Closure, or typed object) extends `RunnerWithParameters<T>`. The concrete parameter class is found by naming convention: `BuildArtifactsUpload` looks for `BuildArtifactsUploadParameters` via `GroovyClassLoader`. Breaking the naming contract causes a runtime `ClassNotFoundException`.

---

## Cross-References

- **Complete vars/ step catalog with signatures**: [13-pipeline-vars-deepdive](13-pipeline-vars-deepdive.md) (T13)
- **Full src/ class hierarchy, code snippets, patterns**: [14-pipeline-internals](14-pipeline-internals.md) (T14)
- **What happens at each step of a build**: [07-build-lifecycle-e2e](07-build-lifecycle-e2e.md)
- **How the shared library reaches Jenkins masters**: [02-jenkins-multi-tenancy](02-jenkins-multi-tenancy.md)
- **The two agents that execute pipeline-common code**: [04-two-agent-dance](04-two-agent-dance.md)
- **Radar's API that pipeline-common calls**: [06-radar-backend](06-radar-backend.md)
- **Credentials pipeline-common uses**: [09-credentials-security](09-credentials-security.md) (next)
