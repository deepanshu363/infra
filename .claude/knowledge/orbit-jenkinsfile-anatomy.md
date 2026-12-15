# Orbit Jenkinsfile Anatomy

Structural reference for writing Jenkinsfiles that run on Orbit Jenkins instances
(`jenkins-qa.orbit.corp.entsec.com/product/<short>/...`,
`jenkins.orbit.corp.entsec.com/...`) — what the framework requires, what's
optional, what real teams put in, and the load-order trap that makes
declarative pipelines fail.

**Related**: [groovy-vars.md](groovy-vars.md) (one-line catalog of every
`vars/*.groovy` step), [failure-modes.md](failure-modes.md) (known
errors + fixes), memory file `reference_orbit_minimal_jenkinsfile.md`
(the proven minimal template).

**First-validated against**: `sandbox/deepanshu/smoke-jenkinsfile` build #7 on
[ProTeTo/Sandbox/Smoke](https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/Sandbox/job/Smoke/7/),
2026-06-10.

---

## TL;DR

- **Use scripted pipelines, not declarative.** `pipeline-common`'s `node()`
  decorator reads `env.BUILDVERSION` *before* your closure runs; declarative
  `environment {}` blocks apply *inside* the agent — too late.
- **The 5-line minimum that actually runs to green**: set `env.BUILDVERSION` +
  3 sandbox-marker envs, declare `properties { parameters { ... } }`, then
  `buildnode(label) { stage('Smoke') { sh '...' } }`. See [Skeleton 1](#skeleton-1--minimal-smoke).
- **Real Orbit jobs follow a 5-stage lifecycle**: `prebuild → compile →
  prepackage → packaging → delivery`. Skip stages your job doesn't need but
  **don't skip `prebuild`** — pipeline-common's docs call it
  *mandatory* ([prebuild.groovy:6](../../repos/pipeline-common/vars/prebuild.groovy#L6)).
- **`buildProfile = new org.mcafee.orbitbuild()` is the high-level object**
  that most real Jenkinsfiles drive — `buildProfile.addGIT(...)`,
  `addOrbit`, `addECM`, `addArtifactory`, `stashForUpload`,
  `uploadToArtifactory`, `publishBuildInfo`. 117/~150 files in
  orbit-validation use it.
- **Frequency** (out of ~150 files in orbit-validation):
  buildnode=128, buildProfile=117, prebuild=116, delivery=86, signing=67,
  packaging=61, prepackage=55, compile=47, global=30, verdir=27, orbit=18,
  ziputils=15, visualstudio=14, radar=12, bullseye=5, antivirus=4,
  swid=3, symbols=1. `request`/`ecm`/`bom`/`predelivery`/`notify` = 0 direct
  calls (everyone goes through `buildProfile`).

---

## Required header

What appears at the **top of the file before `buildnode()`**, in order.
Severity column: **REQUIRED** = build fails / silently 4xx's without it,
**CONVENTIONAL** = absent only from broken / experimental jobs, **OPTIONAL** =
only relevant for specific job classes.

| # | Line / Block | Why | Sev | Source |
|---|---|---|---|---|
| 1 | ~~`@Library('pipeline-common@development') _`~~ | **DO NOT WRITE THIS LINE.** pipeline-common is pre-loaded on every Orbit Jenkins master as the implicit global library `orbit` (NOT `pipeline-common`) — FSSCM-mounted at `/var/jenkins_config/pipeline-common`, `defaultVersion: development`. Console proves it on every build: `Loading library orbit@Pipeline-common-2.36.1`. Writing `@Library('pipeline-common@...') _` 404s with `Could not find any definition of libraries [pipeline-common@development]` (confirmed on sandbox Build #1, 2026-06-11). If you ever need to pin a different version, write `@Library('orbit@<tag>') _`. 128/150 orbit-validation Jenkinsfiles omit `@Library` entirely. See [[pipeline-common-preembedding]]. | DO NOT WRITE | empirical (every Orbit build console); [basic-orbit-jenkinsfile.groovy:12](../../repos/orbit-templates/jenkinsfile-templates/basic-orbit-jenkinsfile.groovy#L12) |
| 2 | `buildProfile = new org.mcafee.orbitbuild()` | Instantiates the high-level build profile. Required if you call `buildProfile.addGIT/addOrbit/addECM/addArtifactory/stashForUpload/uploadToArtifactory/publishBuildInfo` (which 117/150 orbit-validation files do). Pure smoke jobs that only use `sh` can omit it. | CONVENTIONAL | [ENS-QA/Artifactory_Test:1](../../repos/orbit-validation/ENS-QA/Artifactory_Test#L1); orbitbuild.groovy in pipeline-common/src/org/mcafee/ |
| 3 | `env.BUILDVERSION = '0.0.0.0'` (or `params.BUILD_VERSION`) | **ComponentVersion** in the Radar BuildRecord POST + `%VERSION%` in email subject + Artifactory upload path. **Must be set top-level, NOT inside `environment { }`**, NOT as a job parameter alone — `node()`'s decorator reads it before the user closure runs. | REQUIRED | [radar.groovy:37](../../repos/pipeline-common/vars/radar.groovy#L37), [radar.groovy:65,73,82](../../repos/pipeline-common/vars/radar.groovy#L65), [notify.groovy:64,150](../../repos/pipeline-common/vars/notify.groovy#L64) |
| 4 | `env.EMAILONLYONFAILURE = 'true'` (or `EMAIL_ONLY_ON_FAILURE`) | Suppresses STARTED + PASSED emails. Sandbox/smoke jobs always set this — else `notify.notifyBuild` fires on every milestone. notify reads `EMAIL_ONLY_ON_FAILURE` first, falls back to `EMAILONLYONFAILURE`. | CONVENTIONAL | [notify.groovy:103-108](../../repos/pipeline-common/vars/notify.groovy#L103) |
| 5 | `env.ORBIT_TEST_JOB = 'true'` | Marks the build as test-mode so artifacts/symbols route to test Artifactory paths. Standard for sandbox + QA validation jobs. | CONVENTIONAL | Convention; checked by artifacts/symbols/delivery |
| 6 | `env.skipECM = 'true'` | Skips the eCM milestone push. config.init mirrors lowercase → `env.SKIP_ECM` only if null, so your top-level assignment wins. | CONVENTIONAL | [config.groovy:42,45-50](../../repos/pipeline-common/vars/config.groovy#L42) |
| 7 | `env.DEBUGLEVEL = '4'` | `node.groovy` defaults `DEBUGLEVEL` to `'1'` (ERROR-only) if null. Almost every Orbit job overrides to `'4'` (DEBUG) at the top, often bridged from `params.debuglevel`. | CONVENTIONAL | [node.groovy:42-44](../../repos/pipeline-common/vars/node.groovy#L42) |
| 8 | `properties([ parameters([ string(name: 'buildNodeLabel', defaultValue: 'rhel81_latest', ...), choice(name: 'debuglevel', ...), string(name: 'payload', ...) ]) ])` | Declares the parameter contract Orbit jobs expect. `buildNodeLabel` selects the NPS template; `debuglevel` maps to `env.DEBUGLEVEL`; `payload` is the GHE webhook body. Without `properties{ parameters }` the job has no UI inputs on first build. | CONVENTIONAL | [ENS-QA/Artifactory_Test:6-24](../../repos/orbit-validation/ENS-QA/Artifactory_Test#L6) |
| 9 | `env.ORBIT_JOB_TYPE = 'Build'` (or `'Package'`, `'BuildAndPackage'`) | Defaults to `'Default'`/`'Build'`. Drives the buildNumber/packageNumber switch in `radar()`. Only set explicitly for repackage / build-and-package workflows. | OPTIONAL | [radar.groovy:45,58,61-89](../../repos/pipeline-common/vars/radar.groovy#L45) |
| 10 | `env.EMAIL_DL = 'pds-build@trellix.com'` | Required for notifyBuild to send emails at all. Production jobs usually set this at Jenkins folder level; sandbox jobs that suppress via `EMAILONLYONFAILURE` can skip. | CONVENTIONAL | [notify.groovy:71,122-126](../../repos/pipeline-common/vars/notify.groovy#L71) |
| 11 | `env.ARTIFACTORY_REPOSITORY_OVERRIDE = 'ORBIT_TEST-local/<JobName>'` | Soak/test-runner archetype — redirects all `artifacts.upload` away from production repos. | OPTIONAL | [artifacts.groovy:74-79](../../repos/pipeline-common/vars/artifacts.groovy#L74) |
| 12 | `env.OrbitUseProdDependencies = true`, `env.BugTrackingProductName = "EUA"`, etc. | Soak-runner specific. Pull deps from prod even when publishing to test repo + cross-link Bugzilla to Radar. | OPTIONAL | soak-test-jobs/AMCoreSoak.groovy |

---

## What happens between `buildnode()` and your closure

The decorator chain from `buildnode(label) { ... }` to your first
user-line. Every step is timestamped + tracked in Radar.

1. **`buildnode.groovy:1-7`** is a 7-line `@Deprecated(['node()'])` shim
   — `buildnode(label, options, body)` → `node(label, options, body)`.
   Functionally identical. Keep using `buildnode` because 128/150 real files do.
2. **`node.groovy:30 — config.init()`**. Idempotent first-call.
   GETs `${env.RADAR_API}/BuildConfiguration/GetValues` +
   `GithubInstance/getAll`, caches in `Cache.values`. Then mirrors a fixed
   list of values into env vars (`ARTIFACTORY_INSTANCE`, `ARTIFACTORY_TIMEOUT`,
   `ARTIFACTORY_URL`, `DEBUGLEVEL`, `GIT_CLONE_TIMEOUT`, `ORBIT_BUILD_ENV`,
   `ORBIT_BUILD_ENV_OC`, `FS_{LINUX,MAC,WINDOWS}_SIGNING_SERVER_URL`,
   `RADAR_ENVIRONMENT`, `SKIP_ECM`) **only where currently null**
   ([config.groovy:46](../../repos/pipeline-common/vars/config.groovy#L46))
   — your top-level overrides win.
3. **`node.groovy:31 — mapLabel(label)`** — rewrites legacy template names
   (e.g. `mlos3_latest` → cloud equivalent) via `CDA_TEMPLATES` config group.
4. **`node.groovy:32-33`** — sets `env.current_stage='node'`,
   `env.current_task='initial'` for downstream error reporters.
5. **`node.groovy:40 — timeout([time: 1, unit: 'DAYS'])`** wraps everything.
6. **`node.groovy:42-44`** — `DEBUGLEVEL` defaults to `'1'` if still null.
7. **Provisioning** ([node.groovy:48-71](../../repos/pipeline-common/vars/node.groovy#L48)) —
   for non-K8s labels: hops to a `pypeline` Jenkins agent, runs inside the
   `build-container`, `pypeline.provisionNode → orbit nps provision-node`,
   then `agent.CreateNode`, then `pypeline.connectNode` (Windows JNLP). For
   native K8s labels, the kubernetes plugin's pod template handles
   provisioning — this block is skipped.
8. **`node.groovy:72 — steps.node(label)`** allocates the build node.
9. **Inside the node** ([node.groovy:73-111](../../repos/pipeline-common/vars/node.groovy#L73)):
   - `git config --global core.longpaths true` (ORPL-364 long-path fix).
   - `withEnv(["REUSE_LABEL=${label}"])` so parallel sub-branches can re-resolve.
   - Wraps in `TimestamperBuildWrapper` + `AnsiColorBuildWrapper` →
     `[HH:mm:ss]` timestamps + ANSI color in console.
   - **Pypeline-version gate** ([node.groovy:83-91](../../repos/pipeline-common/vars/node.groovy#L83)):
     compares `pypeline.getVersion(false)` against `env.ORBIT_PYPELINE_VERSION`.
     Mismatch → POST `BuildResult: FAILED` to Radar, then `error()`. Kills
     the build before anything else runs.
   - **`radar.createNodeRecord(...)`** → POST `Build/Node` registers this
     physical agent. Node id cached via `orbit.buildNode(env.NODE_NAME, nodeId)`.
   - First-call only: archives `build_record_id.txt` as a Jenkins artifact.
   - **SCM checkout** for build SHA: `utils.checkoutBuildSHA('OrbitTempCheckoutDirectory', 'Build', lfsRepo)` records the commit. Skipped for inline/replay jobs.
10. **`decorator(insideNode)`** ([node.groovy:259-318](../../repos/pipeline-common/vars/node.groovy#L259)) runs only on the top-most `node()` call (`if (!orbit.buildRecordId())`):
    - **`radar()`** ([radar.groovy:11-95](../../repos/pipeline-common/vars/radar.groovy#L11)) — POST `Build/BuildRecord`.
      Captures `BuildRecordID`, sets `currentBuild.description` +
      `displayName`, then calls `bom.initBOM()` → POST `bom/Bom` with
      `BuildSystem: 'Orbit'`, `BuildSystemVersion: '2.11.0'`.
    - **`radar.updateBuildMileStoneInRadar(buildMilestone: 'Build started', username: 'svcacct-orbit-build')`** — first official milestone.
    - **`notify.notifyBuild('started')`** — STARTED email (gated by `EMAIL_ON_STARTED` / `EMAIL_ONLY_ON_FAILURE` / `EMAILONLYONFAILURE` / `SEND_CUSTOM_EMAILS`).
    - **Cause chain** — if `env.CAUSECHAIN_ENABLED`, records `jenkins.getCauseChain()` into `env.CAUSECHAIN`.
    - **`utils.defineBuildParameters()`** — exposes build metadata downstream.
11. **`decorator:284 — body.call(newRecord)`** — finally invokes your
    `buildnode(label) { ... }` closure body. Your `stage(...)`/`prebuild()`/
    `compile()`/etc. now run.

**On exit** (decorator `finally`, [node.groovy:294-317](../../repos/pipeline-common/vars/node.groovy#L294)):
1. POST milestone `BUILD passed` or `BUILD failed`.
2. If replay: add extra `BUILD IS A THROW-AWAY` milestone.
3. `notify.notifyBuild` (final).
4. POST `Build/BuildResult` (`SUCCESS` / `FAILED`).
5. **`radar.markBuildComplete()`** ([radar.groovy:309-336](../../repos/pipeline-common/vars/radar.groovy#L309)) — triggers
   `ADMIN/uploadConsoleTextToArtifactory` Jenkins job, wrapped in
   `retry(5) + try/catch`. Failure here **does NOT fail your build**.

**Outer `finally`** ([node.groovy:140-160](../../repos/pipeline-common/vars/node.groovy#L140)): NPS-provisioned nodes only —
`pypeline.releaseNode(nps.JobGuid)` + `agent.RemoveNode(nps.NodeName)`,
unless `currentBuild.result == 'FAILURE' && env.KeepFailedNode == 'true' && Radar.CanKeepNodeOnFailure(product)`.

---

## Stage-wrapper menu

The five canonical Orbit lifecycle wrappers + the underlying primitive.
All wrappers delegate to `stage(name, timeLimit, body)`, so every one produces
a Jenkins stage AND a Radar BuildStep with the matching name.

| Wrapper | Shape | Radar BuildStep | Purpose | Source | Real-job count |
|---|---|---|---|---|---|
| **`prebuild`** | `prebuild(timeLimit: [time: 5, unit: 'HOURS']) { ... }` | `Prebuild` | **MANDATORY** per pipeline-common docs. Fetch deps, unzip, set up workspace. | [prebuild.groovy:6,20-22](../../repos/pipeline-common/vars/prebuild.groovy#L6) | 116 / 150 |
| **`compile`** | `compile(timeLimit: [time: 5, unit: 'HOURS']) { ... }` | `Compile` | Run the actual build (msbuild, gradle, npm, etc.). Orchestrator jobs put parallel `build job:` fan-out here. | [compile.groovy:20-22](../../repos/pipeline-common/vars/compile.groovy#L20) | 47 / 150 |
| **`prepackage`** | `prepackage(timeLimit: [time: 5, unit: 'HOURS']) { ... }` | `Prepackage` | Sign binaries, run static analysis, restructure files for packaging. Canonical home for `signing(...)` calls. | [prepackage.groovy:5-7,21-23](../../repos/pipeline-common/vars/prepackage.groovy#L5) | 55 / 150 |
| **`packaging`** | `packaging(timeLimit: [time: 5, unit: 'HOURS']) { ... }` | `Package` (**singular**, not "Packaging") | Copy + zip into the consumable deliverable. | [packaging.groovy:14-16](../../repos/pipeline-common/vars/packaging.groovy#L14) | 61 / 150 |
| **`delivery`** | `delivery(timeLimit: [time: 5, unit: 'HOURS']) { artifacts.upload(...) }` | `Delivery` | Push to Artifactory. `artifacts.upload` inside here triggers `setArtifactoryUrlInRadar` + `postArtifacts` side-effects. Last canonical stage. | [delivery.groovy:19-21](../../repos/pipeline-common/vars/delivery.groovy#L19) | 86 / 150 |
| `stage` (primitive) | `stage('Name', timeLimit: [time: 5, unit: 'HOURS'], onError: 'ON_ERROR_ABORT') { ... }` | `<Name>` | Underlying primitive. Wraps body in `timeout()` + `catchError()`, writes Radar BuildStep IN_PROGRESS→SUCCESS/FAILED, sets `env.current_stage`. **Always use this over native Jenkins `stage`.** `onError` values: `ON_ERROR_ABORT` (default — fail + stop), `ON_ERROR_FAIL` (fail + continue), `ON_ERROR_CONTINUE` (mark SUCCESS + continue). | [stage.groovy:24-69](../../repos/pipeline-common/vars/stage.groovy#L24) | 12 / 150 explicit calls |
| `skipStage` | `skipStage('Compile', skipIt = true) { /* body when not skipped */ }` | (none when skipped) | Conditional skip. Allowed names: Prebuild / Compile|Build / Prepackage / Package|Packaging / Predelivery / Delivery. Asserts NOT already inside a stage. | [skipStage.groovy:38-88](../../repos/pipeline-common/vars/skipStage.groovy#L38) | 9 / 150 |
| ~~`predelivery`~~ | `predelivery(timeLimit:...) { ... }` | `Predelivery` | **DEPRECATED** (`@Deprecated(['stage()'])`). Use a custom `stage()` instead. | [predelivery.groovy:6-10](../../repos/pipeline-common/vars/predelivery.groovy#L6) | 0 / 150 |

---

## Block catalogue — by function

What goes **inside** `buildnode { ... }`. Each block is one user-callable step;
see [groovy-vars.md](groovy-vars.md) for the rest. Steps marked
**DEPRECATED** still appear in legacy files; do not use in new code.

### Compile helpers

| Step | Shape | Purpose | Source |
|---|---|---|---|
| `buildKPIs` | `int rc = buildKPIs([buildCommand: 'msbuild ...', enableBullseye: true, enableQwietAI: true, buildLog: 'x.log', buildTarget: 'release', projName: env.BUILD_PARAM_COMPONENT, qwietAILanguage: 'java', qwietAIAppName: '...', qwietAITimeout: '240m0s'], preBuildClosure)` | Core "do a build" helper. Runs standard build + (in parallel via `parallel(..., failFast: true)`) optional Bullseye-instrumented build on a fresh `node(REUSE_LABEL)` + sequential QwietAI. Auto-disables KPIs via Radar config `DISABLEQWIETAI` / `DISABLEBULLSEYE`. Asserts `arg.buildCommand` and `REUSE_LABEL` are set (must be inside `node{}`). Returns QwietAI status (0 = success). | [buildKPIs.groovy:132](../../repos/pipeline-common/vars/buildKPIs.groovy#L132) |
| `simpleworkflow` | `int rc = simpleworkflow([buildCommand: 'npm run build', enableBullseye: true, testFileToRun: 'tests\\unit_tests.exe', exclusionsFile: 'exclusions.txt'], preBuildClosure)` | Thin wrapper that forwards everything to `buildKPIs`. Use when you don't want to remember every option name. | [simpleworkflow.groovy:68-85](../../repos/pipeline-common/vars/simpleworkflow.groovy#L68) |
| `gradle` | `gradle(buildTask: 'clean build test', wrapperPath: '...', option: '--info')` | Gradle build. Forces Trellix enterprise repo via `libraryResource('org/mcafee/gradle/init.gradle')`, pulls `artifactory_trellix_cred` via `withCredentials`, runs `gradlew $task -Part_dep_*`, then delegates to `buildKPIs(buildCommand: gradleCmd, enableBullseye: false, buildLog: 'GradleBuild.log', errorString: ' FAILURE')`. | [gradle.groovy:42-119](../../repos/pipeline-common/vars/gradle.groovy#L42) |
| `maven.mavenMain` | `maven.mavenMain(option: 'clean install', mavenDir: '/home/orbit/.m2', mavenHomePath: '/usr/local/apache-maven-3.5.4', parameter: 'Unit Tests')` | Maven build. **Note**: top-level `maven(...)` is NOT defined — you must call `.mavenMain`. Does **not** integrate with Bullseye/QwietAI/Radar (unlike buildKPIs). | [maven.groovy:16-54](../../repos/pipeline-common/vars/maven.groovy#L16) |
| `visualstudio` | `int rc = visualStudio(version: '17', solutionFile: 'src\\proj.sln', targets: 'Release|x64', vsEdition: 'Enterprise', x64: true, enableBullseye: false)` | Visual Studio compile. Windows-only (returns 1 on Unix). Resolves devenv path by version (9..17), composes precommand from `vsvars*.bat` / `vcvars*.bat`, delegates to `buildKPIs`. Also exposes `visualstudio.updateVersionInfo(...)` for substituting `_DATE_`/`_CURRENT_YEAR_`/`_COPYRIGHT_` tokens. | [visualstudio.groovy:114-218](../../repos/pipeline-common/vars/visualstudio.groovy#L114) |

### Package / Sign

| Step | Shape | Purpose | Source |
|---|---|---|---|
| `orbitDocker` | `orbitDocker(image_tag: '...', distribution: 'mlos3', project: env.JOB_NAME, credId: 'artifactory_api_token', buildArgs: [KEY: 'value'], useDefaultRepo: true, dockerRegistries: [...])` | Self-contained Docker pipeline that fires **three** Jenkins stages of its own (DockerBuild / DockerTest / DockerPublish). **Do NOT wrap in `packaging{}`** — call at top level inside `buildnode{}`. Sets `env.skipECM=true`. Validates `image_tag` (no spaces, not "stable"). On master + `!SkipLatestTag` also tags+pushes `latest`. | [orbitDocker.groovy:37-159](../../repos/pipeline-common/vars/orbitDocker.groovy#L37) |
| `epo.createEPO2048Pkg` | `epo.createEPO2048Pkg(epoPkgName: '/path/to/epo_pkg.zip', dirToPkg: '${packageRoot}', pkgCatalogXml: 'PkgCatalog.xml', licenseType: 'LICENSED')` | ePO package builder. Calls `signing.epoSign46(signType:'autopackage', ...)` then `ziputils.createZip`. Errors hard if catalog xml missing. | [epo.groovy:24-61](../../repos/pipeline-common/vars/epo.groovy#L24) |
| `swid` | `swid()` (no args — reads `env.SWIDLOCATION/SWIDFILE/SWIDPRODUCTID/SWIDLANGUAGE`) | Generates SWID XML tag (ISO 19770-2), uploads via `artifacts.upload`. Pulls `SWIDTAG_REGID`/`SWIDTAG_SW_CREATOR` from Radar config. | [swid.groovy:30-63](../../repos/pipeline-common/vars/swid.groovy#L30) |
| `manifest.processManifestList` / `processManifestSource` / `processManifestMultidimensional` | `List rows = manifest.processManifestList('BuildScripts\\signing_manifest.pl', env.WORKSPACE + ' Release')` | Manifest-file parser. Drops `manifestDriver.pl` into `$WORKSPACE/manifestJob/`, runs under `WIN_PERL_EXE`, parses `<requiredManifest>_output.txt`. List → array of rows; Source → key=val map; Multidimensional → `String[lineCount][columnCount]`. | [manifest.groovy:12-156](../../repos/pipeline-common/vars/manifest.groovy#L12) |
| `ziputils.createZip` / `unzipFile` | `ziputils.createZip(fileName: 'artifact.7z', input: '.', exclusions: 'a,b', password: 'secret', encryptFilenames: false)`<br>`ziputils.unzipFile(fileName: 'pkg.zip', targetDir: env.WORKSPACE, password: 'secret')` | 7-Zip wrappers. `-mhe+` filename-encryption only when `encryptFilenames=true` AND `fileName` ends `.7z`. Passwords wrapped in `maskPasswords{}`. Per-OS binary path: `C:\Tools\7-Zip\7z.exe` / `/usr/local/bin/7za` / `7za`. | [ziputils.groovy:19-95](../../repos/pipeline-common/vars/ziputils.groovy#L19) |
| `signing` | `signing(files: ['path/to/f1', 'path/to/f2'], type: 'sha2', configuration: 'current', customCert: 'skyhigh', removeExistingSignatures: false)` | **Canonical signing entry.** Resolves cert via `radar.getSigningConfiguration(type, configuration, customCert)`, delegates to `pypeline.signing(cert_name, type, files, removeExistingSignatures)`. Should live inside `prepackage{}`. Configurations: `current` / `previous` / `next` / `test`. customCert: `skyhigh`/`platform`/`evsign`/`mea`. | [signing.groovy:72-89](../../repos/pipeline-common/vars/signing.groovy#L72) |
| `signing.epoSign46` | `signing.epoSign46(signType: 'autopackage', fileToEncrypt: '.mcs', xmlName: 'PkgCatalog.xml', licenseType: 'LICENSED')` | ePO 2048-bit signer. signType: `encrypt`/`package`/`autopackage`. On Unix, hops to `node(config('EPO_SIGN_NODE_LABEL'))` (Windows-only signing host). POSTs `radar.addBuildSigningInRadar(...)` in both success + failure paths. | [signing.groovy:334-543](../../repos/pipeline-common/vars/signing.groovy#L334) |
| `signing.notarizeFiles` | `signing.notarizeFiles([files: 'path/to/f1,path/to/f2', mailDL: 'team@trellix.com'], wait = false)` | OSX notarization. Uploads files via `artifacts.upload`, then `orbit.triggerBuild('Notarization', 'MAC_Notarization', 'Notarization_Job', 'master', [...])`. **Call AFTER `buildProfile.uploadToArtifactory`** per docstring. | [signing.groovy:737-792](../../repos/pipeline-common/vars/signing.groovy#L737) |
| ~~`signing.dualSigning` / `MASigning` / `serverSignFileMA` / `localMASign` / `epoFipsExtSignAFile` / `ePoExtSignAFile` / `SignLssMcAfeeSHA2[_CS]` / `digitalSignSHA256` / `PPLSigning` / `signRPM` / `signDeb` / `signElf` / `jarSign256` / `SIAExtSign` / `XMLSign` / `EVSign` / `HLKSign` / `PlatformSign` / `FedRampXMLSign` / `PCLSign` / `androidSign`~~ | `signing.<legacyName>(files: [...], certConfig: 'CURRENT')` | **DEPRECATED** — all `@Deprecated(['signing()'])`. Emit a warning, then dispatch to canonical `signing(type: '<type>')`. `gpgSign` / `serverSignFiles` / `jarSigning` / `SignLssMcAfeeSHA1[_CS]` / `digitalSign` throw `error()` — fully removed. | [signing.groovy:112-1073](../../repos/pipeline-common/vars/signing.groovy#L112) |

### Publish / record-keeping

| Step | Shape | Purpose | Source |
|---|---|---|---|
| `artifacts.upload` | `artifacts.upload(files: ['file1', 'file2'], component: 'MYCOMP', flat: true, recursive: true, artifactType: 'Build', skipScan: false)` | Primary publish step — lives in `delivery{}`. Builds upload spec for `<COMPONENT>-local/<component>_<version>/b<buildNumber>/` (overridable via `ARTIFACTORY_REPOSITORY_OVERRIDE`). One-shot `radar.setArtifactoryUrlInRadar`, then `radar.postArtifacts(checksums)`. Wrapped in `utils.exponentialRetry(5, ARTIFACTORY_TIMEOUT)`. `DISABLEAVSCAN` (Radar or env) skips the implicit AV; `skipScan:true` is the documented escape hatch. | [artifacts.groovy:44-142](../../repos/pipeline-common/vars/artifacts.groovy#L44) |
| `artifacts.download` | `artifacts.download(component: 'ESP', version: '11.0.0', buildNumber: '100', files: ['file1','file2'], artifactoryInstance: env.ARTIFACTORY_INSTANCE, target: env.WORKSPACE)`<br>or<br>`artifacts.download(root: 'repo/path/', credentialsId: 'cred', url: 'https://...', files: [...])` | Fetch from Artifactory. Two modes: standard (asserts component/version/buildNumber) or root (arbitrary repo + credentialsId, uses `Artifactory.newServer(..., bypassProxy: true)`). Timeout `ARTIFACTORY_TIMEOUT` + `retry(5)`. | [artifacts.groovy:243-323](../../repos/pipeline-common/vars/artifacts.groovy#L243) |
| `symbols.uploadSymbols` | `symbols.uploadSymbols(['Release Binaries': 'sdk\\release\\*', 'Debug Binaries': 'sdk\\debug\\*'])` | Windows-only Microsoft symbol-store upload. **Skips unless `ORBIT_BUILD_ENV=='PROD'` OR `env.ORBIT_TEST_JOB=true`.** Maps a network drive, runs `symstore.exe add /compress /f <loc> /o /r /s D:\<JOBNAME> /t <JOBNAME> /v $BUILDVERSION /c <comment>` per entry, asserts log contains `Number of errors = 0`, posts `radar.sendSymbolsTransactionID(log)`. | [symbols.groovy:19-113](../../repos/pipeline-common/vars/symbols.groovy#L19) |
| ⚠ `bom` (helper, INTERNAL) | (no public methods — every `def` is `private`) | Despite appearing in [groovy-vars.md](groovy-vars.md), **every method on bom.groovy is private** (`initBOM`, `scmBOM`, `eCMBOM`, `orbitBOM`, `avDatVersion`, `ecmMockedRecordID`, `lockBOM`). Invoked only by other vars/ files (git, ecm, antivirus, node). **User Jenkinsfiles must NOT call `bom.*` directly** — BOM updates happen automatically when you use `git`/`ecm`/`artifacts`/`antivirus`. | [bom.groovy:3-203](../../repos/pipeline-common/vars/bom.groovy#L3) |
| `ecm.getPackageJobDetails` / `getBuildJobDetails` | `def details = ecm.getPackageJobDetails(project: 'Syscore', version: '15.5.0', promotionStateNumber: '100', buildState: 'Package Passed')` | Active eCM query. Pulls `CREDENTIAL_FOR_ECM_API_AUTHENTICATION` via `withCredentials`, hits `config('eCMAPIURL')`, asserts response contains `PROJECT`. Returns raw text. `downloadDependencyFrom*` cousins are private. | [ecm.groovy:25-168](../../repos/pipeline-common/vars/ecm.groovy#L25) |

### QA / security gates

| Step | Shape | Purpose | Source |
|---|---|---|---|
| `bullseye` | `bullseye(sourceDir: 'build_folder', buildCmd: 'npm run build', filesToBackup: '*.cpp', testFileToRun: 'tests\\unit_tests.exe', exclusionsFile: 'exclusions.txt', covFile: 'bullseye.cov', coverageType: 'Unit Tests', projName: env.BUILD_PARAM_COMPONENT)` | Code-coverage gate. Inside `dir(sourceDir)`, `withEnv [COVFILE, OUTPUT, COVBUILDZONE=$buildRecordId]` runs `cov01 --on` → `covselect --deleteAll` → user buildCmd → testFileToRun → `cov01 --off`. Uploads cov/xml/backup via `artifacts.upload`, posts `radar.setBullseyeResults(...)`. Cross-platform PATH injection via `BULLSEYE_HOME`. `buildKPIs(enableBullseye:true)` invokes this — most teams don't call directly. | [bullseye.groovy:35-94](../../repos/pipeline-common/vars/bullseye.groovy#L35) |
| `qwietAI` | `int rc = qwietAI(language: 'java', pathToCode: '.', appName: env.BUILD_PARAM_COMPONENT, appGroup: env.BUILD_PARAM_PRODUCT, sourceCodeId: 12345, branch: 'main', timeout: '240m0s')` | QwietAI / ShiftLeft SAST. Self-skips when `config('DISABLEQWIETAI')=true`. Auto-installs `sl` binary (cdn.shiftleft.io on Unix; `files.orbit.corp.entsec.com` on Windows). Uses `shiftleft_token` credential. Posts `radar.uploadShiftLeftScanDetails(...)`. Typically invoked via `buildKPIs(enableQwietAI:true)`. | [qwietAI.groovy:29-220](../../repos/pipeline-common/vars/qwietAI.groovy#L29) |
| `antivirus` | `antivirus(['path/to/scan', 'path/to/other'], nodeID = null)`<br>`antivirus.scanWorkspace(nodeID, jobGuid = '')` | AV-scan gate. Skips if `env.DISABLEAVSCAN=true`. Calls `pypeline.runAvScan(locations, log)`, uploads log via `artifacts.upload(skipScan:true)`. **On exit=42 (positive detection):** emails `ORBIT_CORE_TEAM_EMAIL`, sets `Positive` AV flag in Radar, posts `BUILD IS A THROW-AWAY` milestone, sets `currentBuild.result='FAILURE'`, **then calls `Jenkins.instance.doExit(null,null)` — hard-kills the JVM**. Deprecated single-string + `avScanLocation` shims still exist. | [antivirus.groovy:21-197](../../repos/pipeline-common/vars/antivirus.groovy#L21) |
| ~~`coverity`~~ | `coverity()` | DEPRECATED no-op. | groovy-vars.md:28 |
| ~~`globalyzer.runGlobalyzer`~~ | `globalyzer.runGlobalyzer()` | DEPRECATED (i18n analysis) — no functional implementation. | groovy-vars.md:36 |

### Cross-pipeline / utility

| Step | Shape | Purpose | Source |
|---|---|---|---|
| `orbit.triggerBuild` | `Map result = orbit.triggerBuild('ProductName', 'ComponentName', 'JobName', branch = null, parameters = [Key: 'Val'], wait = false, timeout = 3600)` | Cross-pipeline trigger. Internally `radar.getBuildSystemJobId(...) → radar.triggerOrbitBuild(jobId, branch, params, wait, timeout)`. Returns `{ JobUrl, orbitGUID }`. On failure: `notify.NotifyOnTriggerFailure(product, component, job, branch?:'N/A', paramCount, errorMsg)` then rethrows. Used by `signing.notarizeFiles`, by orchestrator Jenkinsfiles for fan-out. | [orbit.groovy:26-59](../../repos/pipeline-common/vars/orbit.groovy#L26) |
| `orbit.buildRecordId` / `buildSha` / `buildNumber` / `buildNumberOnly` / `packageNumber` | `int rid = orbit.buildRecordId()`<br>`orbit.buildRecordId(12345)` (set-once — throws if reassigned to different value) | Immutable build-metadata accessors backed by `orbit.Store`. Setters mirror into env vars (`BUILD_RECORD_ID`, `BUILD_SHA`, `ORBIT_BUILD_NUMBER`, `ORBIT_BUILD_NUMBER_ONLY`, `ORBIT_PACKAGE_NUMBER`). | [orbit.groovy:65-247](../../repos/pipeline-common/vars/orbit.groovy#L65) |
| `request` / `request.get` / `request.post` / `request.put` | `def body = request(url: 'http://example.com/api', method: 'POST', token: 'orbit_radar_cred', user: 'creds_id', headers: [Accept: 'application/json'], params: [k: 'v'], json: [foo: 'bar'], fail: true, master: false, error: 'Failed to POST...')` | Generic HTTP client — NOT raw curl. Writes options to `$WORKSPACE/.orbit/http-<rand>-request.json`, invokes pypeline `http` subcommand via `pypeline.executeOnNode` (or `executeOnJenkinsServer` when `master:true`, which uses `/tmp/`), reads response JSON. `withCredentials` (token → `REQUEST_TOKEN`, user → `REQUEST_USERNAME/PASSWORD`) + `retry(3)` + 3min timeout. Throws on `status >= 400` unless `fail:false`. Other vars/ files call this internally; user Jenkinsfiles call it directly when integrating with a non-Radar HTTP API. | [request.groovy:39-137](../../repos/pipeline-common/vars/request.groovy#L39) |
| `log.echo` / `log.debug` / `log.info` / `log.warn` / `log.error` | `log.info('message')`<br>`log.debug('msg', { 'lazy expensive detail' })`<br>`log.echo('always-logged')` | Structured logger. Level gated by `env.DEBUGLEVEL` (1=ERROR..4=DEBUG, default INFO). Format `[HH:mm:ss.SSS] LEVEL [file.method()] message`. The optional second-arg `Closure` is the canonical way to log expensive computations without paying for them at a suppressed level. **Prefer `log.*` over `println`.** | [log.groovy:11-135](../../repos/pipeline-common/vars/log.groovy#L11) |
| `execute` | `execute 'git --version'`<br>`execute('docker build .', 'Docker build failed')` | OS-agnostic shell dispatcher (`isUnix() ? sh : bat`). 2-arg overload wraps in try/catch + `log.error(msg)` + rethrow. Used heavily by orbitDocker, ziputils, bullseye. | [execute.groovy:9-33](../../repos/pipeline-common/vars/execute.groovy#L9) |
| `utils.exponentialRetry` / `mapNetworkFolder` / `silentCmd[WithStatus]` / `formatPathForOS` / `runRobocopy` / `searchAndReplace` / `deleteFiles` / `mapReporter` / `getCloudTemplateDetails` / `getBuildNodeID` / `isNullOrEmptyString` / `isNullOrEmptyInMap` / `splitJenkinsJobName` | `utils.exponentialRetry(retries: 3, time_out: 30, sleep_time: 2) { /* closure */ }`<br>`utils.mapNetworkFolder(credentialName, remoteServer, folderName, driveLetter, ...)`<br>`utils.silentCmd(cmd)` / `int rc = utils.silentCmdWithStatus(cmd)`<br>`utils.runRobocopy(src: '...', dest: '...', file: '...', flags: '/mt /R:60', replaceFlags: true)` | Utility surface. `mapNetworkFolder` is the standard credentialed SMB mapping. `exponentialRetry` is the canonical retry harness. `silentCmd*` wraps bat/sh with stdout suppression + status capture. `mapReporter` is a debug-friendly Map dumper. **Deprecated methods** to avoid: `postJSON` (use `request.post`), `createZip`/`unzipFile` (use `ziputils.*`), `encodeURL`/`decodeURL`, `printlnDebug`/`printDebug`/`log` (use `log.*`), `stageError`/`stageFinal`/`uploadSDKDocs`. | [utils.groovy:25,454,504,536,607,674,737,790,881,951,1320-1334](../../repos/pipeline-common/vars/utils.groovy#L25) |
| `global` | `global()` (no args) | Read-only static-config exposer. Call as the first line inside `buildnode{}` to make `global.path.WIN_PERL_EXE`, `WIN_GIT_EXE`, etc. available. Used by 30/150 files (any job that shells out to bundled tools). | [global.groovy](../../repos/pipeline-common/vars/global.groovy) |

---

## Skeleton examples

### Skeleton 1 — minimal smoke

Smallest scripted Jenkinsfile that runs to green on a ProTeTo QA Jenkins
instance. Proven on
[ProTeTo/Sandbox/Smoke #7](https://jenkins-qa.orbit.corp.entsec.com/product/proteto/job/ProTeTo/job/Sandbox/job/Smoke/7/),
2026-06-10. No `buildProfile`, no Orbit lifecycle stages — just enough to
satisfy the node decorator and Radar.

```groovy
env.BUILDVERSION       = '0.0.0.0'   // REQUIRED — ComponentVersion in BuildRecord
env.EMAILONLYONFAILURE = 'true'      // CONVENTIONAL — suppress success emails
env.ORBIT_TEST_JOB     = 'true'      // CONVENTIONAL — route to test paths
env.skipECM            = 'true'      // CONVENTIONAL — skip eCM milestone
env.DEBUGLEVEL         = '4'         // CONVENTIONAL — DEBUG-level logs

properties([
    parameters([
        string(name: 'buildNodeLabel', defaultValue: 'rhel81_latest', description: 'Jenkins node label'),
    ])
])

buildnode(params.buildNodeLabel ?: 'rhel81_latest') {
    stage('Smoke') {
        echo "Hello"
        // `hostname` binary missing on minimal RHEL container — use uname -n
        sh 'set -eux; uname -a; uname -n; whoami; pwd; date'
    }
}
```

### Skeleton 2 — real product build

Full `prebuild → compile → prepackage → packaging → delivery` lifecycle.
Pattern from `repos/orbit-validation/soak-test-jobs/AMCoreSoak.groovy`,
stripped to the bones.

```groovy
@Library('pipeline-common@development') _

buildProfile = new org.mcafee.orbitbuild()

env.BUILDVERSION                   = '19.5.0'
env.skipECM                        = true
env.OrbitUseProdDependencies       = true
env.ARTIFACTORY_REPOSITORY_OVERRIDE = "ORBIT_TEST-local/${env.JOB_NAME.replaceAll('/', '_')}"
env.ORBIT_TEST_JOB                 = 'true'
env.EMAIL_ONLY_ON_FAILURE          = 'true'

properties([
    buildDiscarder(logRotator(artifactDaysToKeepStr: '2', daysToKeepStr: '3', numToKeepStr: '10')),
    parameters([
        choice(name: 'BUILD_VERSION', choices: ['19.5.0', '19.4.0'].join('\n')),
        string(name: 'projNodeLabel', defaultValue: 'w2k16_latest'),
        booleanParam(name: 'ENABLE_BULLSEYE', defaultValue: false),
        choice(name: 'PACKAGE_TYPE', choices: ['Build', 'BuildAndPackage'].join('\n')),
        string(name: 'COMPONENT_OVERRIDE_STRING', defaultValue: ''),
    ])
])

env.BUILDVERSION   = params.BUILD_VERSION
env.ORBIT_JOB_TYPE = params.PACKAGE_TYPE

buildnode(params.projNodeLabel) {
    global()  // expose global.path.WIN_PERL_EXE, WIN_GIT_EXE, etc.

    prebuild() {
        buildProfile.addGIT(instance: 'trellix', project: 'amcore', branch: 'release/19.5.x', target: 'src')
        // resolve overrides, prep workspace
    }

    compile() {
        parallel(
            Kernel: { build job: '../Orbit_Soak_Tests/AMCORE_build', wait: true,
                      parameters: [string(name: 'BUILDVERSION', value: env.BUILDVERSION)] },
            failFast: false
        )
    }

    prepackage() {
        buildProfile.addECM([project: 'AMCore', version: env.BUILDVERSION])
        buildProfile.addOrbit([component: 'AMCoreShared'])
        ziputils.unzipFile(fileName: 'src/deps.zip', targetDir: env.WORKSPACE)
        signing(files: ['build/output/binary.exe'], type: 'sha2', configuration: 'current')
        verdir.runVerdir()
        buildProfile.stashForUpload([includes: '**/*.zip'])
    }

    packaging() {
        // loop over packagesToCreate -> manifest.processManifestMultidimensional + ziputils + buildProfile.stashForUpload
    }

    delivery() {
        buildProfile.uploadToArtifactory()
        buildProfile.publishBuildInfo()
    }
}
```

### Skeleton 3 — signing-only

Pattern from `repos/orbit-validation/EVHLKSigning.groovy`. No compile, no
packaging — just pull files, sign them, push them back.

```groovy
@Library('pipeline-common@development') _

buildProfile = new org.mcafee.orbitbuild()

env.ORBIT_JOB_TYPE = 'Build'
env.skipECM        = true

properties([
    parameters([
        choice(name: 'signMethod',  choices: ['EV', 'HLK'].join('\n')),
        choice(name: 'projectType', choices: ['ORBIT', 'ECM', 'CUSTOM'].join('\n')),
        string(name: 'projectName',    defaultValue: ''),
        string(name: 'projectVersion', defaultValue: ''),
        string(name: 'files',          defaultValue: ''),  // CSV
        string(name: 'emailDL',        defaultValue: ''),
    ])
])

// Fail-fast assertions
['projectName', 'projectVersion', 'files', 'emailDL'].each { p ->
    if (utils.isNullOrEmptyString(params[p])) {
        error "Required parameter '${p}' is missing"
    }
}

env.BUILDVERSION = params.projectName

buildnode('w2k16_latest') {  // signing host pinned — certs/HSM live here
    env.EMAIL_DL = params.emailDL
    def filesList = params.files.split(',').collect { it.trim() }

    prebuild() {
        sh 'mkdir -p unsignedFiles signedFiles'
        buildProfile.addArtifactory([
            files:  filesList,
            root:   "src-repo/${params.projectName}/${params.projectVersion}/",
            target: 'unsignedFiles',
        ])
        filesList.eachWithIndex { f, i ->
            stage("Signing: ${f}") {
                dir('unsignedFiles') {
                    try {
                        retry(5) {  // signing toolchain treated as flaky
                            if (params.signMethod == 'HLK') {
                                signing(files: [f], type: 'hlk_sign')
                            } else {
                                signing(files: [f], type: 'ev_sign', customCert: 'evsign')
                            }
                        }
                        radar.addBuildSigningInRadar(
                            CertificateIdentity: params.signMethod,
                            Tool:    params.signMethod,
                            Status:  'Success',
                            FileName: f,
                        )
                    } catch (err) {
                        radar.addBuildSigningInRadar(
                            CertificateIdentity: params.signMethod,
                            Tool:    params.signMethod,
                            Status:  'Failure',
                            FileName: f,
                        )
                        rethrow(err)
                    }
                }
            }
        }
        bat 'xcopy unsignedFiles\\signed signedFiles /Y /S'
    }

    delivery() {
        // env-aware path: redirect to test repo unless ORBIT_BUILD_ENV is PROD and not a test job
        def isTestUpload = (env.ORBIT_BUILD_ENV?.toUpperCase() != 'PROD') || env.ORBIT_TEST_JOB
        def repoRel = isTestUpload
            ? "isecg-test-appbuild-local/${params.projectName}/${params.projectVersion}/"
            : "src-repo/${params.projectName}/${params.projectVersion}/"
        dir('signedFiles') {
            buildProfile.stashForUpload([includes: '**'])
        }
        buildProfile.uploadToArtifactory()
        buildProfile.publishBuildInfo()
    }
}
```

---

## Anti-patterns / gotchas

| Anti-pattern | Why it bites | Fix |
|---|---|---|
| **Declarative `pipeline { agent { label } environment { BUILDVERSION = '0.0.0.0' } ... }`** | `node()`'s decorator reads `env.BUILDVERSION` BEFORE the agent block — declarative `environment{}` applies INSIDE the agent. Result: BuildRecord 400 `ComponentVersion field is required`, build dies before any stage runs. | Use **scripted** pipelines. Set `env.BUILDVERSION` top-level before `buildnode()`. |
| **`agent any` / bare `node { ... }` (no label)** | pipeline-common's `node` step is redefined to require a label arg. `agent any` → `node { ... }` → `MissingMethodException: No signature of method: node.call() is applicable for argument types: (CpsClosure2)`. | Use `agent { label 'rhel81_latest' }` or `buildnode('rhel81_latest') { ... }`. |
| **Declaring `BUILDVERSION` as a job parameter alone** | Job parameters populate `params.BUILDVERSION` and the `Parameters` dict in the BuildRecord — but in newer plugin versions they do NOT auto-promote to `env.BUILDVERSION`. The radar() decorator only reads `env.BUILDVERSION`. | Set `env.BUILDVERSION` at top-level scripted (above any `buildnode()` call). |
| **`sh 'hostname'` on rhel81_latest** | The minimal RHEL pypeline container strips `/usr/bin/hostname` (inetutils package). `set -e` kills the script on the first failure. | Use `uname -n` (coreutils, base-image essential). Same risk class for `which`, `host`, `dig`, `nslookup`, `vim` — stick to coreutils + bash built-ins for diagnostic scripts. |
| **Wrapping `orbitDocker(...)` in `packaging { ... }`** | `orbitDocker` fires its OWN three Jenkins stages (DockerBuild/DockerTest/DockerPublish). Wrapping nests stages incorrectly. | Call `orbitDocker(...)` at top level inside `buildnode{}`, not inside any lifecycle wrapper. |
| **Calling `bom.initBOM()` / `bom.scmBOM()` / etc. directly from a Jenkinsfile** | Every `bom.*` method is `private def` — accessible only to other vars/ files. User Jenkinsfiles get a MissingMethodException OR (worse, if they grovel through CPS) double-write BOM rows. | Use `buildProfile.addGIT`/`addECM`/`addOrbit`/`addArtifactory` — they fire the right `bom.*` calls implicitly. |
| **Skipping `prebuild { }`** | Docs explicitly call it mandatory ([prebuild.groovy:6](../../repos/pipeline-common/vars/prebuild.groovy#L6)). Building without it works for smoke jobs but the Radar BuildStep row for "Prebuild" is missing — release-validation milestone audits flag the job as "no prebuild". | Even with no prep work, declare `prebuild() { log.info('No prebuild work for this job') }`. |
| **Calling deprecated signing shims (`EVSign`, `HLKSign`, `PPLSigning`, `signRPM`, `signDeb`, etc.)** | All `@Deprecated(['signing()'])` — they still work but emit deprecation warnings on every build and clutter Radar audit. | Use canonical `signing(type: '<type>', customCert: '<cert>', files: [...])`. |
| **`gpgSign` / `serverSignFiles` / `jarSigning` / `SignLssMcAfeeSHA1[_CS]` / `digitalSign`** | These shims throw `error()` — fully removed from pipeline-common. Old Jenkinsfiles still reference them. | Migrate to `signing(type: ...)`. |
| **`println`/`printf` for logging** | Bypasses level gating. Sandbox output pollutes Radar console-text uploads. | Use `log.info(...)` / `log.debug(...)` with optional lazy-eval closure. |
| **`utils.createZip` / `utils.unzipFile` / `utils.postJSON` / `utils.encodeURL` / `utils.printlnDebug`** | All deprecated. | Use `ziputils.createZip`/`unzipFile`, `request.post`, native Groovy URL encoding, `log.*`. |
| **Triggering `MAC_Notarization` before `buildProfile.uploadToArtifactory`** | `signing.notarizeFiles` POSTs `artifacts.upload` then `orbit.triggerBuild` — but if your signed binary is not yet in Artifactory, the Notarization job has nothing to fetch. | Per the docstring: call `signing.notarizeFiles` AFTER your `delivery() { buildProfile.uploadToArtifactory(); buildProfile.publishBuildInfo() }`. |
| **Calling `predelivery() { ... }`** | `@Deprecated(['stage()'])`. Used in 0/150 orbit-validation files. | Use a custom `stage('Predelivery') { ... }` or fold the work into `delivery()`. |
| **Hard-coding `buildnode('mlos3_latest')`** | `mlos3*` images on QA have broken pip configs (`orbit_pypeline==2.15.0.1` not findable). See [failure-modes.md](failure-modes.md). Also, hardcoding ignores `params.buildNodeLabel`. | `buildnode(params.buildNodeLabel ?: 'rhel81_latest')`. |
| **Forgetting `parameters([ ... ])` in `properties([ ... ])`** | First build has no UI parameters. Users have to run-and-fail before the params appear. | Always declare the parameter contract up front. |

---

## Frequency of use across `orbit-validation/`

(Count = how many files invoke the step at least once.)

| Step | Files | Notes |
|---|---|---|
| `buildnode` | 128 | Universal despite being `@Deprecated`. Cross-extension count (most files have no extension). |
| `buildProfile` (instance) | 117 | The high-level addGIT/addOrbit/addECM/addArtifactory/stashForUpload/uploadToArtifactory/publishBuildInfo entry-point — effectively required. |
| `prebuild` | 116 | Mandatory per docs. 12-file gap from `buildnode` is unfinished `.txt` scratch files. |
| `delivery` | 86 | Often gutted (soak archetype deliberately empties to prevent prod uploads). |
| `signing` | 67 | Concentrated in EVHLKSigning, OsxSigning, androidSigning*, labelSigning*, PPLsigning, notarizationSigning, dlp-signing. |
| `packaging` | 61 | Wherever zips/cabs are produced. |
| `utils` | 61 | `isNullOrEmptyString`, `silentCmdWithStatus`, `runRobocopy`, `formatPathForOS`, `splitJenkinsJobName`. |
| `prepackage` | 55 | Almost exclusively the soak/full-build archetype. |
| `log` | 54 | Migration from `println` incomplete (CWSSoak, NpsTestScript still use raw println). |
| `compile` | 47 | In orchestrator archetype, doesn't compile — fans out to sibling jobs. |
| `global` | 30 | First line inside `buildnode{}` for jobs needing bundled tool paths. |
| `verdir` | 27 | Soak/full-build only. |
| `orbit` | 18 | `orbit.triggerBuild` — lower than expected because most orchestrators use `build job:` directly. |
| `ziputils` | 15 | Sanctioned archive handling. Do NOT use native `unzip` on Windows agents. |
| `visualstudio` | 14 | Windows C++ only. |
| `radar` | 12 | Mostly `radar.addBuildSigningInRadar` in signing files; everyone else lets `buildProfile.publishBuildInfo` handle Radar implicitly. |
| `stage` (explicit) | 12 | Signing archetype uses one per file; `pdsval_runner` declares its own. |
| `skipStage` | 9 | Lightly used. |
| `manifest` | 5 | AMCore-family soak jobs only (drives Perl `new_manifest.pl`). |
| `bullseye` | 5 | Triggered via `ENABLE_BULLSEYE` param. |
| `antivirus` | 4 | Most jobs rely on implicit scan inside `delivery()`. |
| `swid` | 3 | ENS-QA family only. |
| `simpleworkflow` | 3 | Maven-flavored jobs (CWSSoak). |
| `artifacts` | 2 | Direct calls rare — `buildProfile.uploadToArtifactory` is preferred. |
| `symbols` | 1 | Symbol-server upload happens implicitly via `delivery()`. |
| `coverity` | 1 | Deprecated. |
| `testing` | 1 | Practically unused. |
| `request` / `ecm` / `bom` / `predelivery` / `notify` / `whitelisting` / `gpg` | 0 | All zero direct calls — go through `buildProfile.*` or are removed. |

---

## Archetypes — when to copy what

| Archetype | Best copy-from | When |
|---|---|---|
| **Smoke / sandbox** | `ENS-QA/Artifactory_Test` (or the minimal template in [reference_orbit_minimal_jenkinsfile.md](../../C:/Users/DeepanshuAggarwal/.claude/projects/c--Users-DeepanshuAggarwal-jarvis/memory/reference_orbit_minimal_jenkinsfile.md)) | Proving a new node label works, single Artifactory pull check, smallest viable Jenkinsfile (~30 lines). |
| **Soak runner** | `soak-test-jobs/AMCoreSoak.groovy` | Full real product build re-executed for regression/perf soaking. Uses ALL 5 lifecycle closures, redirects via `ARTIFACTORY_REPOSITORY_OVERRIDE`, gutted `delivery()`. |
| **Signing job** | `EVHLKSigning.groovy` | Validating a signing flow (EV/HLK/Authenticode/OsxNotarization/Android). Inherit assert-required-params header, `retry(5)` wrapper around signing calls, per-file `stage('Signing: <file>')`, env-aware delivery path. |
| **Multi-product orchestrator** | `NpsTestScript.groovy` (Groovy) **OR** `pdsValidation/advance-monitoring/trigger_master_builds.py` (Python — preferred for new work) | Fan-out across many OS images. Compile()-as-orchestrator pattern. For new work prefer the Python runner; copy the Groovy file only when constrained to stay in Jenkins. |
| **PDSVAL runner / callable step** | `pdsval_runner.groovy` | Reusable Jenkins step you can't get merged into pipeline-common. Use `def step = load 'path.groovy'` then `step(config: ...)`. Note the closing `return this` is REQUIRED for `load` consumers. |

---

## Quick-reference: env var ownership

| Env var | Set by | Severity | Used by |
|---|---|---|---|
| `RADAR_API` | Jenkins controller global | REQUIRED | every Radar call |
| `ORBIT_PYPELINE_VERSION` | Jenkins controller global | REQUIRED | node.groovy:84-85 (mismatch → fail) |
| `JOB_NAME`, `BUILD_NUMBER`, `BUILD_URL`, `NODE_NAME`, `WORKSPACE`, `JENKINS_URL`, `JOB_BASE_NAME` | Jenkins auto-inject | REQUIRED | radar, notify, pypeline |
| `BUILDVERSION` | Jenkinsfile top-level | REQUIRED | radar.groovy:37 — ComponentVersion in BuildRecord |
| `RADAR_ENVIRONMENT` | auto from Radar config | REQUIRED | passed as `-E` to every pypeline subprocess |
| `BRANCH_NAME` | Multibranch / fallback in radar() | CONVENTIONAL | BuildRecord, notify |
| `EMAIL_DL` | Jenkins folder env / Jenkinsfile | CONVENTIONAL | notify emails |
| `EMAIL_ONLY_ON_FAILURE` / `EMAILONLYONFAILURE` | Jenkinsfile top-level | CONVENTIONAL | notify gating |
| `EMAIL_ON_STARTED` | Jenkinsfile top-level | OPTIONAL | suppress STARTED emails (default true) |
| `SEND_CUSTOM_EMAILS` | Jenkinsfile top-level | OPTIONAL | force emails even when EMAIL_ONLY_ON_FAILURE would suppress |
| `ORBIT_TEST_JOB` | Jenkinsfile top-level | CONVENTIONAL | routes artifacts/symbols to test paths |
| `skipECM` → mirrored to `SKIP_ECM` | Jenkinsfile top-level | CONVENTIONAL | config.init mirrors |
| `DEBUGLEVEL` | Jenkinsfile top-level (from params.debuglevel) | CONVENTIONAL | log levels; default 1 if null |
| `ARTIFACTORY_INSTANCE`, `ARTIFACTORY_URL`, `ARTIFACTORY_TIMEOUT`, `ORBIT_BUILD_ENV`, `ORBIT_BUILD_ENV_OC`, `GIT_CLONE_TIMEOUT`, `FS_{LINUX,MAC,WINDOWS}_SIGNING_SERVER_URL` | auto from Radar config | CONVENTIONAL | various |
| `ARTIFACTORY_REPOSITORY_OVERRIDE` | Jenkinsfile top-level | OPTIONAL (soak) | redirects all artifacts.upload |
| `ORBIT_JOB_TYPE` | Jenkinsfile top-level | OPTIONAL | radar.groovy:45,58,61-89 — Build/Package/BuildAndPackage |
| `KickOffComment`, `orbitGUID`, `buildToPackage`, `buildMileStoneOfBuildToPackage`, `packageType` | Jenkinsfile top-level / set by orbit.triggerBuild | OPTIONAL | BuildRecord payload |
| `KeepFailedNode` | Jenkinsfile top-level | OPTIONAL | keep NPS node on failure for triage (per-product gate via Radar.CanKeepNodeOnFailure) |
| `CAUSECHAIN_ENABLED` | Jenkinsfile top-level | OPTIONAL | populate env.CAUSECHAIN for emails |
| `BUILD_RECORD_ID`, `BUILD_SHA`, `ORBIT_BUILD_NUMBER`, `ORBIT_BUILD_NUMBER_ONLY`, `ORBIT_PACKAGE_NUMBER` | auto via orbit.Store | OPTIONAL | read in downstream user steps |
| `CONSOLE_TEXT_LOGFILE_NAME`, `skipUploadConsoleTextToArtifactory` | Jenkinsfile top-level | OPTIONAL | radar.markBuildComplete behavior |
| `defaultRadarURLBase` | Jenkins folder env | CONVENTIONAL | per-product Radar links in emails |
| `DISABLEAVSCAN`, `DISABLEBULLSEYE`, `DISABLEQWIETAI` | Jenkins folder env or Radar config | OPTIONAL | skip the respective gate |
