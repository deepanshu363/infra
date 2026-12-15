# Ticket 13: pipeline-common vars/ — Complete Reference Catalog

> **Prerequisites**: [08-pipeline-common](08-pipeline-common.md) (library overview, decorator pattern, buildProfile), [07-build-lifecycle-e2e](07-build-lifecycle-e2e.md) (when each step fires)
>
> **Purpose**: Source-code-derived reference for every step in `pipeline-common/vars/`. Use this as a lookup table when you need exact signatures, code paths, or gotchas. Unlike [08](08-pipeline-common.md) (conceptual + tutorial), this file is a spec.

---

## How to Use This Catalog

- **Find a step** → jump to its section (Ctrl+F the step name)
- **Understand the call chain** → read the `→` line in each entry
- **Copy a real call** → use the code block in each entry
- **Understand the gotcha** → bold text after each block

Steps are grouped by function category. Each entry follows the same structure:

```
### stepName.groovy
Signature: def call(...)
→ Call chain (what it calls internally)
Code example
[notable facts, line references, gotchas]
```

---

## Category 1: Orchestration — The Skeleton of Every Build

These steps create the build's structure. They provision compute, establish Radar tracking, and run user code inside a managed context.

---

### node.groovy (alias: buildnode.groovy)

**Source**: `vars/node.groovy` (319 lines) | `vars/buildnode.groovy` (7-line shim)

```groovy
// Primary entry point
def call(String label, Map options = [:], Closure body)

// buildnode.groovy delegates to node.groovy:
def call(String label, Map options = [:], Closure body) {
    node(label, options, body)
}
```

→ `call` → `config.init()` → `mapLabel(label)` → provisioning dispatch → `timeout(1, DAYS)` → `decorator(body)` → `radar()` decorator → user `body()`

**Real OS detection logic** (from `node.groovy`):

```groovy
private String getRemoteFS(String label) {
    if (label.startsWith('w'))        return 'E:\\'         // Windows
    if (label.startsWith('osxarm') || label.startsWith('osx')) return '/Users/orbit'
    return '/home/orbit'                                    // Linux (default)
}
```

**K8s vs NPS path**:

```
label in CloudTemplateDetails?
  YES → K8s path: kubernetes plugin handles pod, body runs in container('build-container')
  NO  → NPS path: orbit nps provision-node → agent.CreateNode() → verify pypeline version
```

**Docker host path** (when `options.dockerHost` set):

```groovy
docker.image(env.DOCKER_IMAGE).withRun('-v /usr/local/orbit/pypeline:/usr/local/orbit/pypeline') { c ->
    // body runs inside the container
}
```

**Hard ceiling**: `timeout([time: 1, unit: 'DAYS'])` wraps everything. No way to extend from Jenkinsfile. Source: `node.groovy` line ~175.

**Gotcha**: `mapLabel` rewrites legacy template names using Radar config values — if a template is retired, the build will fail at `mapLabel()` not at provisioning.

---

### stage.groovy

**Source**: `vars/stage.groovy` (81 lines)

```groovy
void call(String name, Map timeLimit = [time: 5, unit: 'HOURS'], String onError = 'ON_ERROR_ABORT', Closure body)
```

→ `env.current_stage = name` → `radar.markBuildStep(name, 'IN_PROGRESS')` → `timeout(timeLimit)` → `catchError(buildResult, stageResult)` → `steps.stage(name)` → `body()` → `radar.markBuildStep(name, result)`

**Error modes**:

| `onError` | `buildResult` | `stageResult` | Effect |
|---|---|---|---|
| `ON_ERROR_ABORT` | `FAILURE` | `FAILURE` | Stage fails, downstream skipped |
| `ON_ERROR_FAIL` | `FAILURE` | `FAILURE` | Stage fails, downstream still runs |
| `ON_ERROR_CONTINUE` | unchanged | `SUCCESS` | Stage thrown, build continues as if nothing happened |

**Radar tracking**: Only fires if `orbit.buildRecordId()` is non-zero (build has been registered with Radar). During early setup (before the `radar()` decorator runs), stages don't post to Radar.

---

### prebuild.groovy, compile.groovy, prepackage.groovy, packaging.groovy, delivery.groovy

All five are thin wrappers around `stage.groovy`. The only difference is `delivery.groovy` which has a default `timeLimit`:

**delivery.groovy** (the thinnest wrapper in the entire library, 21 lines):

```groovy
def call(Map timeLimit = [time: 5, unit: 'HOURS'], Closure body) {
    stage('Delivery', timeLimit, body)
}
```

**packaging.groovy** wraps stage with name `'Package'` (singular) — NOT `'Packaging'`. The Radar BuildStep name is `Package`. This mismatch has historically confused dashboards.

**All five accept `timeLimit`**:

```groovy
compile(timeLimit: [time: 12, unit: 'HOURS']) {
    sh './build-slow-product.sh'
}
```

---

### skipStage.groovy

**Source**: `vars/skipStage.groovy`

```groovy
Boolean call(String reason = null)
```

Returns `true` if the current stage should be skipped based on environment variables or Radar config. Used by Jenkinsfiles to guard expensive stages:

```groovy
if (!skipStage('Skip in PR builds')) {
    prepackage() {
        signing(...)
    }
}
```

---

## Category 2: Radar Integration — The Nervous System

Every build's state flows through these steps. They are the connective tissue between Jenkins and Radar.

---

### radar.groovy

**Source**: `vars/radar.groovy` (993 lines)

The Radar API client. Most methods are called by other steps (not Jenkinsfiles directly). The step's `call()` method is a decorator:

```groovy
// The decorator — called by node.groovy, wraps the entire build
def call(Closure body)

// Direct Radar calls — usually called by other steps
void updateBuildMileStoneInRadar(Map args)
void markBuildStep(String name, String result)
void setArtifactoryUrlInRadar(String url)
void postArtifacts(List checksums)
void createNodeRecord(Map args)
void addBuildSigningInRadar(Map args)
Map getSigningConfiguration(String type, String config, String cert)
void markBuildComplete()
String getBuildSystemJobId(String product, String component, String job)
void triggerOrbitBuild(String jobId, Map args)
void setBullseyeResults(Map results)
void uploadShiftLeftScanDetails(Map results)
void updateAvScanFlag(String status)
void sendSymbolsTransactionID(String log)
```

**Complete Radar URL map** (from `global.groovy`). All keys are prefixed with `radarPostURLBase + '/'`:

| Key | Endpoint |
|---|---|
| `AddBuildLog` | `Build/BuildLog` |
| `AddBuildRecordData` | `Build/BuildRecord` |
| `AddBuildResult` | `Build/BuildResult` |
| `AddBuildSigning` | `buildsigning/create` |
| `AddBuildStepData` | `Build/BuildStep` |
| `GetSigningConfiguration` | `Signing/Config` |
| `InitBOM` | `bom/Bom` |
| `LockBOM` | `bom/LockBom` |
| `nodeRecord` | `Build/Node` |
| `triggerOrbitBuild` | `BuildSystemJob/trigger` |
| `UpdateBuildMilestone` | `Build/BuildMilestone` |
| `SetNote` | `build/note` |
| `ArtifactoryUrl` | `Build/ArtifactoryUrl` |
| `ArtifactoryDependency` | `Bom/ArtifactoryDependency` |
| `GetBuildSystemJobId` | `BuildSystemJob/GetBuildSystemJobsByProductId` |

**`markBuildComplete()`** — special: does NOT make a Radar REST call. Instead it triggers the Jenkins job `ADMIN/uploadConsoleTextToArtifactory` which uploads the console log text.

**Auth**: Every call flows through `request.groovy` which wraps in `withCredentials([usernamePassword(credentialsId: 'orbit_radar_cred', ...)])`.

---

### bom.groovy

**Source**: `vars/bom.groovy` (203 lines)

```groovy
// ALL methods are private — do not call directly from Jenkinsfile
private void initBOM()                           // Called by radar() decorator
private void scmBOM(Map args)                    // Called by buildProfile.addGIT()
private void eCMBOM(Map args)                    // Called by buildProfile.addECM()
private void orbitBOM(Map args)                  // Called by buildProfile.addOrbit()
private void artifactoryBOM(Map args)            // Called by buildProfile.addArtifactory()
void lockBOM()                                   // Called manually before RTQA promotion
```

The only public method is `lockBOM()`. Use `buildProfile.*` for all other BOM interactions.

---

### orbit.groovy — Cross-Pipeline Triggers and Build Store

**Source**: `vars/orbit.groovy` (248 lines)

Two responsibilities: (1) trigger other Orbit builds, (2) store build metadata in a synchronized singleton.

**Cross-pipeline trigger**:

```groovy
Map triggerBuild(
    String productName,
    String componentName,
    String jobName,
    String branch = null,
    Map parameters = null,
    boolean wait = false,
    int timeout = 3600    // seconds
)
```

→ `radar.getBuildSystemJobId(product, component, job)` → `radar.triggerOrbitBuild(jobId, params)` → on failure: `notify.triggerFailure(email)`

**The `orbit.Store` singleton** — the build's in-memory state store:

```groovy
final class Store {
    // Set-once fields — throw if set twice
    private static int buildRecordId = 0
    private static String buildSha = null
    private static String buildNumber = null
    private static String buildNumberOnly = null
    private static String packageNumber = null
    private static String buildNodes = null        // comma-separated

    // Each setter does two things:
    // 1. Validates it's not already set (throws on double-set)
    // 2. Mirrors the value into env.*:
    static synchronized void setBuildRecordId(def value) {
        if (this.@buildRecordId == 0) {
            this.@buildRecordId = value as int
            env.BUILD_RECORD_ID = value.toString()  // mirror to env
        } else { throw oops("build record id") }
    }
    // ... same pattern for all fields
}
```

**Access methods** (from any Jenkinsfile or step):

```groovy
orbit.buildRecordId()      // → int (0 if not set)
orbit.buildSha()           // → String
orbit.buildNumber()        // → String (e.g. "19.5.0-42")
orbit.buildNumberOnly()    // → String (e.g. "42")
orbit.packageNumber()      // → String
orbit.buildNodes()         // → String (comma-separated node names)
```

**Gotcha**: If `orbit.buildRecordId()` is called before the radar decorator runs, it returns `0`. This is how `stage.groovy` detects whether to post Radar BuildStep events.

---

### config.groovy

**Source**: `vars/config.groovy` (92 lines)

```groovy
String call(String key)                  // Get one config value (calls init() if needed)
void init()                              // One-time initialization
```

**Cache mechanism**:

```groovy
// Internal static cache (set once per build)
private static class Cache {
    static List values = []              // BuildConfiguration key-value pairs
                                         // + GithubInstance list appended
}

private void init() {
    if (Cache.values.isEmpty()) {
        // 1. Fetch all product config values
        Cache.values = request.get(url: "${env.RADAR_API}/BuildConfiguration/GetValues", master: true)
        // 2. Fetch GitHub instances, append to cache
        def instances = request.get(url: "${env.RADAR_API}/GithubInstance/getAll", master: true)
        Cache.values.addAll(instances)
        // 3. Inject into env vars WHERE CURRENTLY NULL
        injectEnvVars()
    }
}
```

**Radar key → env var mapping**:

| Radar Key | Env Var Set |
|---|---|
| `ARTIFACTORY_INSTANCE` | `ARTIFACTORY_INSTANCE` |
| `ARTIFACTORY_TIMEOUT` | `ARTIFACTORY_TIMEOUT` |
| `ARTIFACTORY_URL` | `ARTIFACTORY_URL` |
| `DEBUGLEVEL` | `DEBUGLEVEL` |
| `GIT_CLONE_TIMEOUT` | `GIT_CLONE_TIMEOUT` |
| `ORBIT_BUILD_ENV` | `ORBIT_BUILD_ENV` |
| `ORBIT_BUILD_ENV_OC` | `ORBIT_BUILD_ENV_OC` |
| `linux_signing_server` | `FS_LINUX_SIGNING_SERVER_URL` |
| `mac_signing_server` | `FS_MAC_SIGNING_SERVER_URL` |
| `windows_signing_server` | `FS_WINDOWS_SIGNING_SERVER_URL` |
| `RadarEnvironment` | `RADAR_ENVIRONMENT` |
| `skipECM` | `SKIP_ECM` |

**Null-only injection**: `env[key] = call(key)` only runs when `env[key] == null`. Top-level `env.ARTIFACTORY_URL = 'custom'` in a Jenkinsfile will NOT be overwritten.

---

### request.groovy

**Source**: `vars/request.groovy` (210 lines)

```groovy
def call(Map options)    // POST / GET / PUT / DELETE via orbit http CLI
def get(Map options)     // Convenience wrapper for GET
def post(Map options)    // Convenience wrapper for POST
```

**The file-based HTTP bridge** — this is NOT direct HTTP. It serializes through disk:

```
1. Write options to JSON file: /tmp/http-{n}-request.json  (master:true)
                            OR: $WORKSPACE/.orbit/http-{n}-request.json (master:false)
2. Call: orbit http --request-file <request> --response-file <response>
         via pypeline.executeOnJenkinsServer()  (master:true)
              OR pypeline.executeOnNode()        (master:false)
3. Read response JSON from <response>
4. Call fixNullInObject() on parsed response (handles JSONNull from Groovy parser)
```

**Retry logic**:

```groovy
withCredentials([usernamePassword(credentialsId: 'orbit_radar_cred', ...)]) {
    retry(3) {
        timeout(time: 3, unit: 'MINUTES') {
            // file write + orbit http + file read
        }
    }
}
```

**File naming**: uses `paddedRandomNumber()` — 10-digit zero-padded random number. Avoids collisions on concurrent calls within the same build.

**`fixNullInObject()`**: Groovy's JSON parser returns `net.sf.json.JSONNull` for JSON `null`. This method walks the parsed object recursively and replaces `JSONNull` instances with Groovy `null`. Without this, `== null` checks on response fields fail.

**When to use `master: true`**: Only for calls that happen BEFORE a build node is allocated (provisioning phase). After `buildnode()` allocates a node, always use default `master: false`.

---

## Category 3: Global Constants

### global.groovy

**Source**: `vars/global.groovy` (139 lines)

```groovy
// NOT a callable step. Accessed as a singleton CpsScript with read-only properties.
// Used via: global.RadarUrl, global.WIN_GIT, global.ORBIT_INFO, etc.
```

**Build system version**:

```groovy
String BuildSystemVersion = '2.11.0'
```

**Log level constants**:

```groovy
int ORBIT_DEBUG = 4
int ORBIT_INFO  = 3
int ORBIT_WARN  = 2
int ORBIT_ERROR = 1
int ORBIT_FATAL = 0
```

**Proxy**:

```groovy
String HTTPS_PROXY = 'proxy.ess.gslb.entsec.com:9090'
```

**Drive letters** (Windows):

```groovy
List<String> PERMITTED_DRIVES = ['C', 'D', 'E', 'T', 'X', 'Z']
List<String> SCRATCH_DRIVES = ['T', 'X']
```

**Windows tool paths** (selected, all on `E:\Tools\`):

```groovy
String WIN_7ZIP   = 'E:\\Tools\\7-zip\\7z.exe'
String WIN_GIT    = 'E:\\Tools\\git\\bin\\git.exe'
String WIN_PERL   = 'E:\\Tools\\strawberry\\perl\\bin\\perl.exe'
String WIN_PYTHON = 'E:\\Tools\\Python39\\python.exe'
String WIN_CMAKE  = 'E:\\Tools\\CMake\\bin\\cmake.exe'
String WIN_SIGNTOOL = 'E:\\Tools\\Windows Kits\\10\\bin\\x64\\signtool.exe'
```

**Unix tool paths** (selected):

```groovy
String UNIX_GIT       = '/usr/bin/git'
String UNIX_PYTHON    = '/usr/bin/python3'
String UNIX_7ZIP      = '/usr/bin/7za'
String UNIX_RPMBUILD  = '/usr/bin/rpmbuild'
```

**Immutability enforcement**: `global.groovy` extends CpsScript and overrides `setProperty` to throw `MissingPropertyException`. Any attempt to assign `global.ANYTHING = value` fails at runtime. This prevents accidental mutation of shared constants.

**How to read**: Access as `global()` (which returns the step object) then access fields: `global().WIN_GIT`, `global().RadarUrl.AddBuildLog`.

---

## Category 4: Infrastructure — Node and Process Management

### pypeline.groovy

**Source**: `vars/pypeline.groovy` (489 lines)

```groovy
void executeOnNode(List<String> command, Map options = [:])
void executeOnJenkinsServer(List<String> command, Map options = [:])
void connectNode(String name, String ip, String os, Map options = [:])
void disconnectNode(String name)
Boolean checkVersion(String expected)
void runAvScan(List<String> locations, String logPath)
// ... many more subcommand wrappers
```

All public methods build a command list and delegate to either `executeOnNode` or `executeOnJenkinsServer`. The command list is always `['orbit', subcommand, arg1, arg2, ...]`.

**Two execution lanes**:

```
executeOnJenkinsServer(cmd, env)
  → calls Java Process directly (new ProcessBuilder(cmd))
  → runs IN the pypeline container on the Jenkins controller
  → used for: provisioning, pre-node API calls, config fetch

executeOnNode(cmd)
  → calls sh/bat on the build node
  → used for: everything that happens after node is allocated
  → on Windows: bat; on Linux/Mac: sh
```

**`connectNode(name, ip, os)`**:

- Linux: calls `agent.CreateNode(name, '/home/orbit', javaPath, ip)` then waits for SSH connection
- Windows: calls `agent.CreateNode(name, 'E:\\')` (no IP — JNLP pull model), returns JNLP secret via `agent.GetJnlpSecretForNode(name)`, calls `orbit nps connect-node --jnlp-secret <secret>`

---

### agent.groovy

**Source**: `vars/agent.groovy` (137 lines)

All methods are `@NonCPS` (no Groovy CPS transformation — required for Jenkins Java API calls).

```groovy
@NonCPS void CreateNode(String name, String remoteFS, String javaPath, String ip = null)
@NonCPS String GetJnlpSecretForNode(String name)
@NonCPS void RemoveNode(String name)
@NonCPS Boolean NodeExists(String name)
@NonCPS Boolean IsDockerNode(String name)
```

**`CreateNode` — the exact Jenkins API sequence**:

```groovy
@NonCPS
private void CreateNode(def name, def remoteFS, String javaPath, def ip = null) {
    def launcher = new JNLPLauncher()                    // Windows (no IP)
    if (ip) {                                            // Linux/Mac (has IP)
        launcher = new SSHLauncher(ip, 22, 'orbit_node_ssh')
        launcher.setSshHostKeyVerificationStrategy(new NonVerifyingKeyVerificationStrategy())
        launcher.setJavaPath(javaPath)
    }
    def node = new DumbSlave(name, remoteFS, launcher)
    node.setLabelString(name)                            // label = name
    node.setNodeDescription('Dynamic node provisioned via NPS.')
    node.setNumExecutors(1)                              // always 1 executor
    node.setMode(Node.Mode.NORMAL)
    node.setRetentionStrategy(new RetentionStrategy.Always())
    Jenkins.instance.addNode(node)
    Jenkins.instance.save()
}
```

**`GetJnlpSecretForNode`**:

```groovy
@NonCPS
String GetJnlpSecretForNode(def name) {
    return Jenkins.instance.getComputer(name).getJnlpMac()
}
```

**`RemoveNode`**:

```groovy
@NonCPS
void RemoveNode(def name) {
    Jenkins.instance.nodes.find { it.name == name }?.getComputer().doDoDelete()
    Jenkins.instance.save()
}
```

**`IsDockerNode`**: checks if node description contains `'Docker Node'` OR if label contains `'kubernetes_agent'`.

**Gotcha**: All methods use Jenkins Java API — they cannot run inside a CPS context. Always call from `@NonCPS` code or via `pypeline` wrappers which handle the CPS boundary.

---

## Category 5: Signing and Security

### signing.groovy

**Source**: `vars/signing.groovy` (1075 lines)

```groovy
def call(Map args)    // main entry — dispatches to type-specific handler
```

**Type dispatch table** (from `call()`):

| `args.type` | Handler | Platform |
|---|---|---|
| `sha2` / `dual` | `SHA2Signing(args)` | Linux/Windows/Mac |
| `sha1` | `SHA1Signing(args)` | Windows |
| `rpm` | `RPMSigning(args)` | Linux |
| `mac` | `MACSign(args)` | Mac |
| `mac-notarize` | `MACNotarize(args)` | Mac |
| `evcode` | `EVCodeSign(args)` | Windows |
| `kernel` | `KernelSign(args)` | Linux |
| `hlk` | `HLKSign(args)` | Windows |
| `gpg-repo` | `GPGRepoSign(args)` | Linux |
| `linux-file` | `ServerSignFiles(args)` | Linux |

**Per-type parameter differences**:

Mac signing (`type: 'mac'`):

```groovy
signing(
    files: ['build/output/MyApp.app'],
    type: 'mac',
    customCert: 'fireeye',      // required for Mac — NOT present in linux_kernel
    configuration: 'CURRENT'    // 'CURRENT' or 'LEGACY'
)
```

Linux kernel signing (drops `customCert`):

```groovy
signing(
    files: ['build/output/module.ko'],
    type: 'kernel'
    // NO customCert parameter
)
```

**Radar integration**: Every signing operation calls:

1. `radar.getSigningConfiguration(type, config, cert)` → GET Radar for config
2. Execute signing via pypeline
3. `radar.addBuildSigningInRadar(args)` → POST result to Radar

**Deprecated shims** (20+ methods, all delegate to `call()`):

```groovy
def dualSigning(args)     { call(args + [type: 'sha2']) }
def MASigning(args)       { call(args + [type: 'mac']) }
def signRPM(args)         { call(args + [type: 'rpm']) }
def EVSign(args)          { call(args + [type: 'evcode']) }
def HLKSign(args)         { call(args + [type: 'hlk']) }
// ... 15 more
```

**Methods that throw** (never call these):

```groovy
def gpgSign(args)          { error("Use type: 'gpg-repo' instead") }
def serverSignFiles(args)  { error("Use type: 'linux-file' instead") }
```

---

### antivirus.groovy

**Source**: `vars/antivirus.groovy`

```groovy
void call(List<String> locations, Integer nodeID = null)
void scanWorkspace()    // scans $WORKSPACE by default
```

→ `pypeline.runAvScan(locations, logLocation)` → upload log → check exit code

**AV exit codes**:

| Exit Code | Meaning | Action |
|---|---|---|
| `0` | Clean | Continue build |
| `42` | **Malware detected** | Send alert email, `radar.updateAvScanFlag('POSITIVE')`, set milestone 0, `Jenkins.instance.doExit(null, null)` — **kills the JVM** |
| Other | Scan error | Fail the build stage |

**Exit code 42 action** — this is the only place in pipeline-common that calls `Jenkins.instance.doExit()`. When triggered, the entire Jenkins controller JVM exits — not just the build.

---

### buildKPIs.groovy

**Source**: `vars/buildKPIs.groovy` (392 lines)

```groovy
int call(Map args)    // Returns QwietAI exit code (0=pass, non-zero=fail)
```

**Parallel block structure**:

```groovy
parallel(
    'buildKPIs Standard Build': {
        // Runs build artifact size, compile time, test metrics
    },
    'buildKPIs Bullseye Build': {
        if (runBullseye) {
            node(utils.getNodeVar('REUSE_LABEL')) {    // must be inside node{}
                bullseye(args)
            }
        }
    },
    failFast: true
)
// Sequential after parallel completes:
return qwietAI(args)
```

**`REUSE_LABEL` requirement**: Bullseye builds on `node(utils.getNodeVar('REUSE_LABEL'))`. This requires `REUSE_LABEL` env var to be set BEFORE calling `buildKPIs()`. Must be called inside an existing `node{}` block.

**Auto-disable via Radar config**:

- `config('DISABLEBULLSEYE') == 'true'` → `runBullseye = false`
- `config('DISABLEQWIETAI') == 'true'` → skips QwietAI

**Return value**: The return value of `qwietAI(args)` — its exit code (0=clean, non-zero=findings that exceed threshold).

---

## Category 6: Artifacts and Delivery

### artifacts.groovy

**Source**: `vars/artifacts.groovy` (547 lines)

```groovy
Map upload(Map arg)      // Upload to Artifactory
Map download(Map arg)    // Download from Artifactory
Map properties(Map arg)  // Get artifact properties
```

**Upload call chain**:

```groovy
Map upload(Map arg) {
    assert (arg && arg.files): "ERROR: artifacts.upload : arg.files not provided"
    global()
    Boolean skipScan = config('DISABLEAVSCAN').toBoolean()
    // ...
    if (!skipScan) antivirus(locations)
    setArtifactoryUrlInRadar()                     // idempotent: calls once per build
    def newBuildInfo = artifactoryServer.upload(uploadSpec, buildInfo)
    def checksums = getChecksums(newBuildInfo.artifacts, target)
    radar.postArtifacts(checksums)
    return newBuildInfo
}
```

**ArtifactoryState singleton** (guards `setArtifactoryUrlInRadar`):

```groovy
private static class ArtifactoryState {
    static boolean isUrlSetInRadar = false    // set-once flag
}

private void setArtifactoryUrlInRadar() {
    if (!ArtifactoryState.isUrlSetInRadar) {
        ArtifactoryState.isUrlSetInRadar = true
        radar.setArtifactoryUrlInRadar(env.ARTIFACTORY_URL)
    }
}
```

**Repository path convention**:

```
<component>-local/<component>_<version>/b<buildNumber>/
```

Override with `env.ARTIFACTORY_REPOSITORY_OVERRIDE`.

**Upload retry**: wrapped in `utils.exponentialRetry(5, env.ARTIFACTORY_TIMEOUT)`.

**Checksums**: `getChecksums()` computes SHA-256 for each uploaded artifact, then passes to `radar.postArtifacts(checksums)`.

**AV scan gating**:

1. `DISABLEAVSCAN` env var is `'true'` → skip
2. `config('DISABLEAVSCAN')` Radar config is `'true'` → skip
3. Otherwise → run `antivirus(locations)` before upload

---

### orbitDocker.groovy

```groovy
def call(Map args)    // Build + push Docker image to multiple registries
```

**Args**: `dockerfilePath`, `imageName`, `tags`, `registries` (list), `buildArgs`.

Wraps `docker.build()` + `docker.withRegistry()` + `docker.push()` for each registry. Handles multi-registry publishing in one call.

---

### symbols.groovy

```groovy
def call(Map args)    // Upload Windows PDB symbols to symbol server
```

→ `pypeline.uploadSymbols(args)` → `radar.sendSymbolsTransactionID(log)`.

**Radar call**: `POST Build/SymbolsTransactionID` with the transaction log from the symbol server.

---

## Category 7: Source Control and Dependencies

### git.groovy

**Source**: `vars/git.groovy` (237 lines)

```groovy
def checkout(Map args)
def clone(Map args)
def lfsClone(Map args)         // LFS-aware clone (for large binary repos)
def sparse(Map args)           // Sparse checkout (subset of paths)
String getCommitSha(String dir = '.')
String getCommitMessage(String dir = '.')
```

**LFS detection**: `lfsClone` checks `git lfs ls-files` count. If 0 LFS files, falls back to regular clone (avoids LFS bandwidth cost).

**GHE auth**: injects `GIT_ASKPASS` script via `withCredentials` using credential ID from `config('GITHUB_INSTANCES')` for the `instance` key specified in args.

**Clone timeout**: from `env.GIT_CLONE_TIMEOUT` (set by `config.init()`).

---

### ecm.groovy

```groovy
def call(Map args)    // Download eCM packages
```

Uses ECM API to resolve and download versioned packages. Triggers `bom.eCMBOM()` for BOM tracking.

---

## Category 8: Utilities

### utils.groovy

**Source**: `vars/utils.groovy`

```groovy
// Retry with exponential backoff
void exponentialRetry(int retries, int timeoutMinutes, Closure body)

// String checks
Boolean isNullOrEmptyString(String s)   // true if null, "null", whitespace, or empty

// Environment
String getNodeVar(String name)          // env[name] with error if missing
String getPlatform()                    // 'windows', 'linux', or 'mac'

// Misc
String generateTimestamp()
void archiveArtifacts(String pattern)
```

**`exponentialRetry` implementation**:

```groovy
void exponentialRetry(int retries, int timeoutMinutes, Closure body) {
    timeout(time: timeoutMinutes, unit: 'MINUTES') {
        retry(retries) {
            def count = 0
            sleep(time: sleepTime * Math.pow(2, count), unit: 'SECONDS')
            count++
            body()
        }
    }
}
```

**`isNullOrEmptyString`** checks four conditions: `s == null`, `s == "null"` (string literal), `s.trim().isEmpty()`, `s.isEmpty()`.

---

### log.groovy

```groovy
void debug(String message)
void info(String message)
void warn(String message)
void error(String message)
void fatal(String message)
```

Each method checks `env.DEBUGLEVEL?.toInteger() >= global.ORBIT_{LEVEL}` before printing. If `DEBUGLEVEL` is null or unset, defaults to `ORBIT_ERROR (1)` — only error and fatal messages appear.

---

### execute.groovy

```groovy
def call(String command, Map options = [:])    // OS-agnostic command executor
```

Detects OS via `utils.getPlatform()`, then calls `sh command` (Linux/Mac) or `bat command` (Windows). Handles `returnStdout`, `returnStatus`, `encoding` options transparently.

---

### ziputils.groovy

```groovy
void createZip(Map args)     // Create a zip archive
void extractZip(Map args)    // Extract a zip archive
void extractTar(Map args)    // Extract a tar archive
```

Uses `global.WIN_7ZIP` on Windows, native `zip`/`tar` on Linux. Args: `fileName`, `input` (source path), `output` (destination path).

---

### arguments.groovy

```groovy
def call(Map args, List<String> required, Map defaults = [:])
```

Parameter validation DSL. Checks that all `required` keys are present in `args`, applies `defaults` for missing optional keys, throws on missing required params.

```groovy
// Usage:
def params = arguments(args, ['files', 'type'], [configuration: 'CURRENT', wait: false])
```

---

### rethrow.groovy

```groovy
void call(Exception e, String context = null)
```

Wraps exception re-throwing with consistent log formatting. Used inside `catch` blocks when a step wants to add context before propagating the error.

---

### manifest.groovy

```groovy
def call(Map args)    // Generate a build manifest (file listing with checksums)
```

Uses the Perl manifest driver from `resources/org/mcafee/manifest/` via `libraryResource()`. Produces a manifest file with SHA-256 checksums for all files in a directory.

---

### jenkins.groovy, jenkins_server.groovy

```groovy
// jenkins.groovy
def call(String method, Map args)         // Jenkins REST API wrapper
def getJob(String jobPath)
def getBuild(String jobPath, int num)

// jenkins_server.groovy  
def call(Map args)                        // Execute via Jenkins server (controller)
```

These wrap the Jenkins REST API (XML/JSON) for job inspection. Used by `node.groovy` during provisioning to check NPS job status.

---

### cli.groovy

```groovy
def call(List<String> command, Map options = [:])   // Raw orbit CLI wrapper
```

Base-level CLI caller. All other step CLI calls ultimately flow through here. Handles `returnStdout`, `returnStatus`, logging via `log.debug`.

---

## Category 9: Deprecated Steps

These exist in `vars/` but should not be used in new Jenkinsfiles.

| Step | Status | Replacement |
|---|---|---|
| `buildnode` | Soft-deprecated (delegates to `node`) | Use `node()` directly |
| `coverity` | Removed | No direct replacement |
| `globalyzer` | Removed | No direct replacement |
| `gpg` | Throws `error()` | Use `signing(type: 'gpg-repo')` |
| `httpwrapper` | Replaced | Use `request.groovy` |
| `predelivery` | Removed | Use `delivery()` |
| `secureenv` | Removed | Use `withCredentials` directly |
| `testing` | Removed | No direct replacement |
| `verdir` | Removed | No direct replacement |
| `whitelisting` | Removed | No direct replacement |

**Deprecated signing shims** inside `signing.groovy` (do not use, use `signing(type: '...')` instead):

`dualSigning`, `MASigning`, `signRPM`, `EVSign`, `HLKSign`, `linuxKernelSign`, `gpgRepoSign`, `serverSign`, `serverSignFiles`, `macNotarize`, `macSign`, `sha1Sign`, `sha2Sign`

---

## Category 10: Quality — Bullseye and QwietAI

### bullseye.groovy

```groovy
int call(Map args)    // Run Bullseye code coverage analysis
```

Args: `language`, `pathToCode`, `threshold`. Returns exit code.

→ `pypeline.runBullseye(args)` → parse coverage report → `radar.setBullseyeResults(results)` → return pass/fail code.

**Auto-disable**: `config('DISABLEBULLSEYE') == 'true'` → skip immediately.

---

### qwietAI.groovy

```groovy
int call(Map args)    // Run QwietAI SAST scan
```

Args: `language`, `pathToCode`, `threshold`. Returns exit code (0=pass, non-zero=findings exceed threshold).

→ `pypeline.runQwietAI(args)` → parse findings → `radar.uploadShiftLeftScanDetails(results)` → return exit code.

**Auto-disable**: `config('DISABLEQWIETAI') == 'true'` → skip immediately.

**Return value**: `buildKPIs.groovy` returns this exit code as its own return value.

---

## Quick Reference Table

Complete step inventory (54 steps):

| Step | Category | Called From | Key Output |
|---|---|---|---|
| `agent` | Infrastructure | `pypeline` | Registers Jenkins slave node |
| `antivirus` | Security | `artifacts`, direct | Scans files; exit 42 kills JVM |
| `arguments` | Utility | Any step | Validated + defaulted args map |
| `artifacts` | Delivery | `buildProfile`, direct | Upload/download Artifactory |
| `bom` | Radar | `radar`, `buildProfile` | BOM records in Radar |
| `buildKPIs` | Quality | Jenkinsfile | Returns QwietAI exit code |
| `buildnode` | Orchestration | Jenkinsfile | Delegates to `node` |
| `bullseye` | Quality | `buildKPIs` | Coverage report + Radar post |
| `cli` | Infrastructure | All steps | Raw orbit CLI executor |
| `compile` | Orchestration | Jenkinsfile | Stage wrapper → `stage('Compile')` |
| `config` | Configuration | `node`, any step | Radar config cache |
| `delivery` | Orchestration | Jenkinsfile | Stage wrapper → `stage('Delivery')` |
| `ecm` | Dependencies | Jenkinsfile | eCM package download + BOM |
| `epo` | Delivery | Jenkinsfile | EPO product delivery |
| `execute` | Utility | Any step | OS-agnostic sh/bat |
| `git` | SCM | `buildProfile` | Git clone + SHA extraction |
| `global` | Configuration | All steps | Read-only constants singleton |
| `gradle` | Build Tools | Jenkinsfile | Gradle build wrapper |
| `jenkins` | Infrastructure | `node` | Jenkins REST API client |
| `jenkins_server` | Infrastructure | `node` | Jenkins controller executor |
| `log` | Utility | All steps | Level-gated logging |
| `manifest` | Delivery | Jenkinsfile | File manifest with checksums |
| `maven` | Build Tools | Jenkinsfile | Maven build wrapper |
| `node` | Orchestration | Jenkinsfile | Main decorator + provisioner |
| `notify` | Integration | `radar`, direct | HTML email sender |
| `orbit` | Radar | Jenkinsfile | Cross-pipeline trigger + Store |
| `orbitDocker` | Delivery | Jenkinsfile | Docker image build + push |
| `packaging` | Orchestration | Jenkinsfile | Stage wrapper → `stage('Package')` |
| `prebuild` | Orchestration | Jenkinsfile | Stage wrapper → `stage('Prebuild')` |
| `prepackage` | Orchestration | Jenkinsfile | Stage wrapper → `stage('Prepackage')` |
| `pypeline` | Infrastructure | All steps | orbit CLI executor, both lanes |
| `qwietAI` | Quality | `buildKPIs` | SAST scan + Radar post |
| `radar` | Radar | All steps | Radar REST API client (993 lines) |
| `request` | Infrastructure | `radar`, `config` | File-based HTTP bridge |
| `rethrow` | Utility | Error handlers | Exception re-throw with context |
| `signing` | Security | Jenkinsfile | Code signing dispatcher |
| `simpleworkflow` | Build Tools | Jenkinsfile | Generic build wrapper |
| `skipStage` | Orchestration | Jenkinsfile | Conditional stage skip |
| `stage` | Orchestration | All lifecycle steps | Stage + timeout + error + Radar |
| `swid` | Delivery | Jenkinsfile | SWID tag generation |
| `symbols` | Delivery | Jenkinsfile | Windows symbol server upload |
| `utils` | Utility | All steps | Retry, platform detection |
| `visualstudio` | Build Tools | Jenkinsfile | MSBuild/VS build wrapper |
| `ziputils` | Utility | Jenkinsfile | Zip/unzip cross-platform |
| `buildnode` _(deprecated)_ | Orchestration | Legacy | Delegates to `node` |
| `coverity` _(deprecated)_ | Quality | Legacy | Removed |
| `globalyzer` _(deprecated)_ | Quality | Legacy | Removed |
| `gpg` _(deprecated)_ | Security | Legacy | Throws error |
| `httpwrapper` _(deprecated)_ | Infrastructure | Legacy | Use `request` |
| `predelivery` _(deprecated)_ | Orchestration | Legacy | Removed |
| `secureenv` _(deprecated)_ | Security | Legacy | Removed |
| `testing` _(deprecated)_ | Quality | Legacy | Removed |
| `verdir` _(deprecated)_ | Utility | Legacy | Removed |
| `whitelisting` _(deprecated)_ | Security | Legacy | Removed |

---

## Cross-Reference: Which Step Calls Which

```
Jenkinsfile
  └── buildnode / node
        ├── config.init()
        ├── [NPS path] pypeline.executeOnJenkinsServer() → request.get() → orbit http
        ├── [K8s path] kubernetes plugin (transparent)
        ├── agent.CreateNode() / agent.GetJnlpSecretForNode()
        └── radar() decorator
              ├── bom.initBOM()
              ├── radar.updateBuildMileStoneInRadar("Build started")
              ├── notify.send("STARTED")
              └── [user body]
                    ├── prebuild / compile / prepackage / packaging / delivery
                    │     └── stage()
                    │           ├── radar.markBuildStep(IN_PROGRESS)
                    │           └── radar.markBuildStep(SUCCESS/FAILED)
                    ├── signing()
                    │     ├── radar.getSigningConfiguration()
                    │     └── radar.addBuildSigningInRadar()
                    ├── artifacts.upload()
                    │     ├── antivirus() → pypeline.runAvScan()
                    │     ├── [JFrog upload]
                    │     └── radar.postArtifacts()
                    └── buildKPIs()
                          ├── [parallel] bullseye() → radar.setBullseyeResults()
                          └── [sequential] qwietAI() → radar.uploadShiftLeftScanDetails()

All Radar calls → request.call() → file write → pypeline.executeOn*() → orbit http → file read
```

---

*Source: `repos/pipeline-common/vars/` (as of BuildSystemVersion 2.11.0). Refresh via `/index-groovy-vars` if steps are added.*
