# Ticket 14: pipeline-common — The Backing Classes (src/ Deep Dive)

> **Prerequisites**: [08-pipeline-common](08-pipeline-common.md) (vars/ layer, step catalog, lifecycle), [13-pipeline-vars-deepdive](13-pipeline-vars-deepdive.md) (T13 source annotations for vars/)

---

## Overview: Two APIs, One Library

`pipeline-common/src/` contains two completely separate class hierarchies written in different eras and styles:

| Package | Era | Style | Instantiated as |
|---|---|---|---|
| `com.mcafee.orbit.*` | Modern | OOP — typed classes, generics, annotations | `Build` object (returned by vars/orbit.groovy helpers) |
| `org.mcafee.*` | Legacy | Script-style Groovy, `@Field` globals | `buildProfile = new org.mcafee.orbitbuild()` |

Both are shipped in the same library and actively used. The modern API wraps the older one conceptually, but they share no inheritance relationship. Teams may use either, but new Jenkinsfiles are encouraged toward the modern `Build` API.

---

## Layer 1 — The Modern API: `com.mcafee.orbit`

### The Facade: `Build.groovy`

`Build` is the public entry point. Teams that use the modern API create a `Build` instance and get everything through it:

```groovy
import com.mcafee.orbit.Build
import com.mcafee.orbit.Configuration

def b = new Build(this, new Configuration(BUILD_VERSION: env.BUILDVERSION))
b.getLog().info("Starting build")
b.getConfig()     // returns Map copy of configuration
b.getArtifacts()  // returns BuildArtifacts facade
```

**Critically**: `Build` deliberately blocks access to its internals:

```groovy
final class Build {
    private BuildInternals internals

    // This throws — no escape hatch from the public API
    BuildInternals getInternals() {
        throw new IllegalAccessException("Build internals are not accessible.")
    }
}
```

This is a hard encapsulation boundary. Calling code can never directly touch the state container.

### The State Container: `BuildInternals`

`BuildInternals` is private to the `Build/` sub-package. It's the real object — it holds all state and wires the dependency graph together.

**Constructor assembly order** (must be preserved — each depends on prior):

```groovy
BuildInternals(def script, Configuration userConfig) {
    // 1. Env — reads raw Jenkins env vars
    env     = new Environment(script)
    // 2. Context — wraps 'script' to expose Jenkins steps
    context = new Context(script)
    // 3. Logger — needs context to print, needs env for DEBUGLEVEL
    log     = new Logger(context)
    // 4. BuildConfiguration — needs env (reads BUILDVERSION, JOB_NAME, etc.)
    config  = new BuildConfiguration(script, userConfig)
    // 5. AgentToolbox — needs context (to unpack the groovy script)
    toolbox = new AgentToolbox(context)
    // (artifacts is lazy — created on first getArtifacts() call)
}
```

**Field inventory:**

| Field | Type | Purpose |
|---|---|---|
| `log` | `Logger` | Level-gated timestamped logger |
| `env` | `Environment` | Typed accessors for Jenkins env vars |
| `context` | `Context` | Bridge back to `vars/` steps (sh, stash, Artifactory, etc.) |
| `config` | `BuildConfiguration` | Processed Jenkins env + user config |
| `toolbox` | `AgentToolbox` | Manages the orbit-agent-toolbox script |
| `artifacts` | `BuildArtifacts` | Lazy artifact coordinator (created on first access) |

---

## Layer 2 — Configuration Objects

### User input: `Configuration`

The Jenkinsfile-facing DTO. Uses `@TupleConstructor` so it accepts a Map:

```groovy
@TupleConstructor
final class Configuration {
    String  BUILD_VERSION                 // required — version string
    boolean DISABLE_BULLSEYE = false      // optional — skip coverage
}
```

`@TupleConstructor` means `new Configuration(BUILD_VERSION: '19.5.0')` works automatically — Groovy synthesizes the Map constructor.

### Processed config: `BuildConfiguration extends Mappable`

`BuildConfiguration` reads Jenkins environment variables and applies them along with user input:

```groovy
BuildConfiguration(def script, Configuration userConfig) {
    if (!userConfig.BUILD_VERSION) {
        script.error("BUILD_VERSION is required")
    }
    BUILD_VERSION     = userConfig.BUILD_VERSION       // deprecated — use HIERARCHY
    JOB_NAME          = script.env.JOB_NAME
    HIERARCHY         = new BuildHierarchy(script, this)
    ORBIT_BUILD_ENV   = script.env.ORBIT_BUILD_ENV     // DEV / QA / PROD
    ORBIT_JOB_TYPE    = script.env.ORBIT_JOB_TYPE
    ARTIFACTORY_URL   = script.env.ARTIFACTORY_URL

    // Side effect: writes BUILDVERSION into Jenkins env (for legacy steps)
    script.env.BUILDVERSION = BUILD_VERSION
}
```

### Job name parser: `BuildHierarchy`

Splits the Jenkins `JOB_NAME` (`PRODUCT/COMPONENT/JobName`) to extract the canonical product and component:

```groovy
class BuildHierarchy {
    String PRODUCT           // splitFullJobName[0]
    String COMPONENT         // splitFullJobName[1]
    String COMPONENT_VERSION // from BuildConfiguration

    BuildHierarchy(def script, BuildConfiguration config) {
        def parts = script.env.JOB_NAME.split('/')
        PRODUCT           = parts[0]
        COMPONENT         = parts[1]
        COMPONENT_VERSION = config.BUILD_VERSION
    }
}
```

This is why the Radar product/component on a BuildRecord matches the Jenkins folder structure exactly — `BuildHierarchy` derives them from the job path.

### Mappable base

Both `BuildConfiguration` and `Parameters` extend `Mappable`, which provides a single method:

```groovy
class Mappable {
    Map toMap() {
        // Iterates metaClass.properties, excludes 'class'
        properties.keySet()
            .findAll { it != 'class' }
            .collectEntries { [it, this."${it}"] }
    }
}
```

---

## Layer 3 — The Context Bridge

### `Context.groovy` — The CPS Seam

`Context` is the most architecturally important class. It solves a fundamental problem: Groovy classes in `src/` can't directly call Jenkins pipeline steps (which are CPS-transformed closures in `vars/`). `Context` captures the `SerializableScript` reference at construction time and delegates everything through it:

```groovy
class Context {
    private final def script
    private final def artifactory  // captured once — Artifactory plugin object

    Context(def script) {
        this.script      = script
        this.artifactory = script.Artifactory
    }

    // Jenkins pipeline steps — every call goes through 'script'
    void sh(Map args)                  { script.sh(args) }
    void bat(Map args)                 { script.bat(args) }
    void stash(Map args)               { script.stash(args) }
    void unstash(String name)          { script.unstash(name) }
    void dir(String path, Closure body){ script.dir(path, body) }
    boolean isUnix()                   { script.isUnix() }
    void writeFile(Map args)           { script.writeFile(args) }
    String libraryResource(String path){ script.libraryResource(path) }
    void withCredentials(List b, Closure c){ script.withCredentials(b, c) }
    void withEnv(List env, Closure c)  { script.withEnv(env, c) }
    def  usernamePassword(Map args)    { script.usernamePassword(args) }

    // Dispatch sh or bat based on OS
    void execute(String command) {
        if (isUnix()) sh([script: command])
        else          bat([script: command])
    }

    // Bridge to vars/ steps — these return the step objects
    def getArtifacts() { script.artifacts }
    def getBom()       { script.bom }
    def getEcm()       { script.ecm }
    def getGit()       { script.git }
    def getRadar()     { script.radar }
    def getUtils()     { script.utils }
}
```

**The key insight**: `src/` classes hold a `Context`, and when they need to call `sh`, `stash`, or any `vars/` step, they go through `context.sh(...)` / `context.getArtifacts()`. This is how strongly-typed `src/` code participates in the `vars/` step ecosystem without depending on it at compile time.

### `Environment.groovy` — Typed Env Vars

Typed accessors for Jenkins env vars that are numeric or structured. Converts raw strings to the correct type at construction:

```groovy
class Environment {
    final String  WORKSPACE
    final Integer BUILD_RECORD_ID       // Integer.parseInt(script.env.BUILD_RECORD_ID)
    final String  ORBIT_BUILD_NUMBER    // "19.5.0-42"
    final Integer ORBIT_BUILD_NUMBER_ONLY  // just "42"
    final Integer ORBIT_PACKAGE_NUMBER
    final String  STAGE_NAME
}
```

---

## Layer 4 — Logging

### `LogLevel.groovy` — Comparable Levels

```groovy
class LogLevel implements Comparable<LogLevel> {
    final String name
    final int    value

    int compareTo(LogLevel other) { this.value <=> other.value }
}

// Canned instances in LogLevels.groovy:
//   DEBUG=4, INFO=3, WARN=2, ERROR=1, FATAL=0
```

Higher value = more verbose. The `>=` comparison gates what gets printed.

### `Logger.groovy` — Timestamped Level-Gated Output

```groovy
class Logger {
    private LogLevel level

    Logger(Context context) {
        level = LogLevels.INFO   // default level 3
        context.script.env.DEBUGLEVEL = '3'  // legacy env var compatibility
    }

    void setLevel(LogLevel newLevel) {
        level = newLevel
        script.env.DEBUGLEVEL = newLevel.value.toString()  // keeps legacy in sync
    }

    void info(String msg)  { if (level >= LogLevels.INFO)  echo("[${getDateTime()}] INFO  $msg") }
    void debug(String msg) { if (level >= LogLevels.DEBUG) echo("[${getDateTime()}] DEBUG $msg") }
    void warn(String msg)  { if (level >= LogLevels.WARN)  echo("[${getDateTime()}] WARN  $msg") }
    void error(String msg) { echo("[${getDateTime()}] ERROR $msg") }  // always shown
    void echo(String msg)  { echo("[${getDateTime()}] $msg") }        // bypass level gate

    @NonCPS   // ← @NonCPS required — new Date() is not CPS-serializable
    private String getDateTime() {
        new Date().format('HH:mm:ss.SSS')
    }
}
```

The `@NonCPS` annotation on `getDateTime()` is required because `new Date()` creates a non-serializable Java object. Without it, Jenkins would try to checkpoint the date object through CPS and fail. `@NonCPS` opts that specific method out of CPS transformation — it runs atomically and can't be paused/resumed.

---

## Layer 5 — Credentials

### `CredentialStore.groovy` — The Complete Catalog

All Jenkins credential IDs used by pipeline-common, in one place:

```groovy
class CredentialStore {
    // Network share access (build/package master drives)
    static final String CREDENTIAL_FOR_BUILDMASTER_DRIVE_MAPPING   = 'bmpm_cred'
    static final String CREDENTIAL_FOR_PACKAGEMASTER_DRIVE_MAPPING = 'bmpm_cred'  // same ID

    // Artifactory
    static final String CREDENTIAL_FOR_INTEL_ARTIFACTORY_AUTHENTICATION = 'art_intel_cred'
    static final String CREDENTIAL_FOR_ARTIFACTORY_AUTHENTICATION       = 'artifactory_trellix_cred'
    static final String ARTIFACTORY_API_TOKEN                           = 'artifactory_api_token'

    // Internal services
    static final String CREDENTIAL_FOR_ECM_API_AUTHENTICATION    = 'ecm_local_cred'
    static final String CREDENTIAL_FOR_RADAR_TOKEN_AUTHENTICATION = 'orbit_radar_cred'
    static final String CREDENTIAL_FOR_CDA_AUTHENTICATION         = 'cda_cred'

    // Signing
    static final String CREDENTIAL_FOR_TRELLIX_SIGNING_SERVER = 'trellix_signing_server'
    static final String CREDENTIAL_FOR_SIGNING_SERVICE         = 'signing_service_credential'  // AWS signing

    // Node SSH
    static final String ORBIT_NODE_PUBLIC_SSH = 'orbit_node_public_ssh'  // sent to ePortal/NPS
}
```

Note that `bmpm_cred` appears twice under different constant names — build master and package master actually share the same credential ID.

---

## Layer 6 — The Parameters System

### The Problem

Step callers may pass arguments as a `Map`, a `Closure` (DSL style), or an already-constructed typed object. The Parameters system provides a single base class that handles all three input styles with reflection-based validation.

### `Parameters.groovy` — Reflection-Driven Validation

```groovy
abstract class Parameters extends Mappable {

    // Hydrate from a Map
    T fromMap(Map source) {
        source.each { key, value ->
            // Skip @Internal fields
            if (!isOptional(key.toString()) || !isNullOrEmpty(value)) {
                this."${key}" = typeCheck(key, value)   // type-coerce + reject empty strings
            }
        }
        return this as T
    }

    // Hydrate from a DSL closure
    T fromClosure(Closure dsl) {
        Map delegate = [:]
        dsl.delegate = delegate
        dsl.resolveStrategy = Closure.DELEGATE_FIRST
        dsl()
        return fromMap(delegate)
    }

    // Validate all non-optional fields are populated
    void validate() {
        this.class.declaredFields.each { field ->
            if (!isOptional(field.name) && isNullOrEmpty(this."${field.name}")) {
                throw new Exception("Required parameter '${field.name}' is missing")
            }
        }
    }

    // A field is optional if annotated @AllowEmpty or @Internal
    boolean isOptional(String fieldName) {
        def field = this.class.getDeclaredField(fieldName)
        field.isAnnotationPresent(AllowEmpty) || field.isAnnotationPresent(Internal)
    }
}
```

### Annotations

```groovy
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
@interface AllowEmpty {}    // null/empty String is acceptable

@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
@interface Internal {}      // internal bookkeeping — skip validation entirely
```

### Example: `BuildArtifactsStashParameters`

```groovy
class BuildArtifactsStashParameters extends Parameters {
    String includes                 // required — glob for files to stash

    boolean catchFail = false       // required — fail silently?

    @AllowEmpty
    String target                   // optional — target directory

    @AllowEmpty
    String artifactType             // optional — filters which stashes to upload

    @Internal
    String name                     // set by BuildArtifactsHandler.getNextStashName()

    @Internal
    boolean removeFlag = false      // set to true after unstash during upload
}
```

**The `@Internal` pattern**: `name` and `removeFlag` are fields on the parameter object, but they're managed by the handler — not by the caller. `@Internal` excludes them from both validation and fromMap population.

---

## Layer 7 — The Runner Pattern

### `RunnerWithParameters<T extends Parameters>`

The generic runner is what makes the `BuildArtifacts*` classes work uniformly:

```groovy
abstract class RunnerWithParameters<T extends Parameters> {

    // Naming-convention discovery: "BuildArtifactsUpload" -> loads "BuildArtifactsUploadParameters"
    private T getParametersInstance() {
        String paramClassName = this.class.name + 'Parameters'
        Class  paramClass     = new GroovyClassLoader().loadClass(paramClassName)
        return paramClass.newInstance() as T
    }

    // Three run() overloads — all converge on validate() + call()
    def run(T args) {
        args.validate()
        return call(args)
    }

    def run(Map args) {
        T params = getParametersInstance().fromMap(args)
        return run(params)
    }

    def run(Closure args) {
        T params = getParametersInstance().fromClosure(args)
        return run(params)
    }

    // Subclasses implement this — receives a fully validated T
    abstract def call(T args)
}
```

**The naming contract**: `BuildArtifactsStash` + `"Parameters"` = `BuildArtifactsStashParameters`. Both must be in the same package for `GroovyClassLoader` to find the latter. Breaking the naming convention means the runner silently fails to find the parameters class at runtime.

**Usage** from `BuildArtifactsHandler`:

```groovy
// All three are equivalent — RunnerWithParameters handles the conversion
stasher.run([includes: '**/*.zip', catchFail: true])
stasher.run { includes = '**/*.zip'; catchFail = true }
stasher.run(new BuildArtifactsStashParameters(includes: '**/*.zip'))
```

---

## Layer 8 — Artifact Management

### The Handler Chain

```
BuildArtifacts (facade)
    └── BuildArtifactsHandler (coordinator)
            ├── stashList: List<BuildArtifactsStashParameters>
            ├── buildInfo: Artifactory.newBuildInfo()
            ├── stashNumber: int (auto-increments)
            │
            ├── BuildArtifactsStash    (RunnerWithParameters<StashParameters>)
            ├── BuildArtifactsUpload   (RunnerWithParameters<UploadParameters>)
            ├── BuildArtifactsDownload (RunnerWithParameters<DownloadParameters>)
            ├── BuildArtifactsArbitraryDownload (RunnerWithParameters<ArbitraryDownloadParameters>)
            └── BuildArtifactsPublish  (implements Runnable)
```

### Stash ↔ Upload lifecycle

```groovy
// 1. During the build — stash files for later upload
artifacts.stashForUpload([includes: '**/*.zip', artifactType: 'binaries'])
// ↑ calls BuildArtifactsStash.call() which:
//    - normalizes path separators
//    - calls handler.getNextStashName() → "stash1", "stash2", ...
//    - calls context.stash(name: "stash1", includes: "**/*.zip")
//    - appends to handler.stashList[]

// 2. During delivery — upload everything at once
artifacts.uploadStash([type: 'binaries'])
// ↑ calls BuildArtifactsUpload.call() which:
//    - creates dir "artifactory_upload_${ORBIT_BUILD_NUMBER}"
//    - for each stash in stashList (filtered by artifactType):
//        context.unstash(name)
//        marks stashParams.removeFlag = true
//    - calls context.artifacts.upload(files: '**', flat: false, recursive: true)
//    - appends upload results to handler.buildInfo

// 3. At end of build — publish JFrog build metadata
artifacts.publishBuildInfo()
// ↑ calls context.artifacts.publishBuildInfo(handler.buildInfo)
```

The `buildInfo` field accumulates across all upload calls (appended on each). This means the final `publishBuildInfo()` captures all artifacts from all upload operations in one JFrog build record.

---

## Layer 9 — Process: ShellRunner

`ShellRunner` wraps shell commands with named arguments using env-var indirection. This avoids shell injection — argument values never appear directly in the command string:

```groovy
// Usage:
new ShellRunner(context)
    .setDescription('Run signing tool')
    .setCommand('orbit signing sign-file')
    .addArgs([files: ['binary.exe', 'driver.sys'], cert: 'skyhigh', type: 'sha2'])
    .run()

// Generated env vars:
// P0=binary.exe   P1=driver.sys   P2=skyhigh   P3=sha2

// Generated Unix command string:
// orbit signing sign-file --files="$P0" --files="$P1" --cert="$P2" --type="$P3"

// Generated Windows command string:
// orbit signing sign-file --files="%P0%" --files="%P1%" --cert="%P2%" --type="%P3%"
```

`run()` wraps the full command in `context.withEnv(["P0=binary.exe", "P1=driver.sys", ...])` before executing. Values are only expanded by the shell at execution time — the command string itself never contains the actual values.

For list arguments, each value gets its own `--flag=` repetition.

### `StringUtils.splitCommandByFlag` — Windows 8191-char limit workaround

Windows `cmd.exe` has an 8,191-character command-line limit. For signing operations with very long file lists, this is hit in practice:

```groovy
// Splits a signing command at flag boundaries so each chunk is under 'limit' chars
List<String> splitCommandByFlag(List<String> baseCmd, String flag, List<String> values, int limit=8191)
// Returns a List<String> of commands, each safe to run independently on Windows
```

---

## Layer 10 — Utilities

### `AgentToolbox.groovy` — The orbit-agent-toolbox Script

The toolbox is a Groovy script bundled as a library resource. `AgentToolbox` unpacks it once per workspace:

```groovy
class AgentToolbox {
    private static String lastWorkspace = null
    private static String script        = null

    private void unpack() {
        String ws = build.env.WORKSPACE
        if (ws != lastWorkspace) {              // only unpack if workspace changed
            String content = build.context.libraryResource('org/mcafee/toolbox/orbit.groovy')
            build.context.writeFile(file: "${ws}/orbit.groovy", text: content)
            script        = "${ws}/orbit.groovy"
            lastWorkspace = ws
        }
    }

    String getCommand(String subcommand) {
        unpack()
        return "groovy ${script} ${subcommand}"
    }
}
```

So `toolbox.getCommand('provision')` returns something like `"groovy /workspace/orbit.groovy provision"`.

### `StringUtils`

```groovy
static boolean isNullOrEmpty(def val) {
    val == null || val.toString().trim().isEmpty()
}

// Safe Integer parse — returns null on failure
static Integer nullableInteger(def val) {
    try { Integer.parseInt(val.toString()) } catch (e) { null }
}

// Safe Integer parse with default
static int asInteger(def val, int defaultValue = 0) {
    nullableInteger(val) ?: defaultValue
}

// Zero-padded 6-digit random number — used for temp file naming
static String getPaddedRandomNumber() {
    String.format('%06d', new Random().nextInt(1000000))
}
```

### `PathUtils.expandFileList` — AV Scanner Glob Expansion

The AV scanner step needs a concrete list of paths. `expandFileList` converts glob patterns into their real forms:

```groovy
// Input: "src/**,lib/foo.dll,target/*.exe"
// Output: [".", "lib/foo.dll", "target/lib"]  (** collapses to ., globs truncated to parent)

static List<String> expandFileList(String locations) {
    locations.split(',').collect { loc ->
        loc = loc.trim()
        if      (loc == '*')    return loc          // pass-through
        else if (loc == '**')   return '.'          // scan everything
        else if (!loc.contains('*')) return loc     // literal path
        else    return truncateGlob(loc)            // glob → nearest concrete parent
    }.flatten()
}

private static String truncateGlob(String glob) {
    // "target/bin/*.exe" → "target/bin"
    // "src/**/*.groovy"  → "src"
    glob.split('/').takeWhile { !it.contains('*') }.join('/')
}
```

### `EmailUtils.reformatEmails`

Normalizes email addresses from the McAfee era to Trellix:

```groovy
// "user@mcafee.com,dl_team@mcafee.com" → "user@trellix.com;DL_TEAM@trellix.com"
// DLs: underscore → dot, uppercased prefix
// Personal: domain swap only
static String reformatEmails(String emails) { ... }
```

---

## Layer 11 — The Legacy API: `org.mcafee`

### `orbitbuild.groovy` — Script-Style Build Profile

`orbitbuild` (note: lowercase, no class keyword) is a Groovy script in `src/org/mcafee/`, not a class. The entire file is evaluated as a script:

```groovy
package org.mcafee

@Grab(group='...') // removed in modern versions
import org.mcafee.orbit.*

@Field int stashNumber = 0
@Field List stashList  = []
@Field def  buildInfo  = Artifactory.newBuildInfo()
```

`@Field` is required in Groovy scripts to create persistent instance state. Without it, `stashNumber` would be a local variable in the script's `run()` method and reset on every method call.

**Usage pattern:**

```groovy
// The 'new' keyword triggers Groovy's script-as-class mechanism
buildProfile = new org.mcafee.orbitbuild()
```

### Key Methods

#### `addGIT(Map args)` — Git Dependency

```groovy
def addGIT(Map args) {
    // Applies defaults
    def a = arguments([
        instance: [type: 'string', default: 'trellix'],
        project:  [type: 'string', mandatory: true],
        branch:   [type: 'string', default: 'master'],
        target:   [type: 'string', default: ''],
        lfs:      [type: 'boolean', default: false],
    ]).parse(args)

    git.gitMain(instance: a.instance, project: a.project, branch: a.branch, target: a.target, lfs: a.lfs)
    // git.gitMain internally calls bom.scmBOM(...)
}
```

#### `addECM(Map args)` — eCM Dependency

The most complex `add*` method. Full sequence:

```groovy
def addECM(Map args) {
    // 1. Fetch dependency metadata from eCM
    def details = ecm.getBuildOrPackageJobDetails(args)

    // 2. If caller wants to override the build number, update it
    if (args.buildOverride) {
        details.buildNumber = args.buildOverride
    }

    // 3. Download from build master or package master share
    ecm.downloadDependencyFromBuildMasterOrPackageMaster(
        project:     details.project,
        buildNumber: details.buildNumber,
        target:      args.target ?: 'dependencies'
    )

    // 4. Record in BOM
    bom.eCMBOM(details)
}
```

#### `addOrbit(Map args)` — Orbit Component Dependency

Fetches a previously-built Orbit artifact from Artifactory:

```groovy
def addOrbit(Map args) {
    // 1. Search Radar for the latest passing build matching criteria
    Map buildInfo = radar.buildSearch(
        component:   args.component,
        version:     args.version,
        buildNumber: args.buildNumber,
        environment: args.environment ?: env.ORBIT_BUILD_ENV
    )

    // 2. Download from Artifactory
    def result = downloadFromArtifactory(
        component:   args.component,
        version:     buildInfo.VERSION,
        buildNumber: buildInfo.BUILDNUMBER,
        files:       args.files ?: ['**'],
        target:      args.target ?: 'dependencies'
    )

    // 3. Record dependency in BOM
    bom.orbitBOM(buildInfo)

    // 4. Return build metadata to caller (so they can correlate versions)
    return [
        BUILDNUMBER:   buildInfo.BUILDNUMBER,
        VERSION:       buildInfo.VERSION,
        PACKAGENUMBER: buildInfo.PACKAGENUMBER
    ]
}
```

The returned Map is commonly used to inject the dependency's version into the current build's environment or packaging metadata.

#### `stashForUpload(Map args)` — Queue Files for Upload

```groovy
def stashForUpload(Map args) {
    stashNumber++
    String name = "stash${stashNumber}"
    stash(name: name, includes: args.includes, allowEmpty: args.allowEmpty ?: false)
    stashList << [name: name, type: args.artifactType ?: null, removeFlag: false]
}
```

#### `uploadToArtifactory(Map args)` / `uploadToArtifactoryByType(String type)` — Ship the Cart

```groovy
def uploadToArtifactory(Map args = [:]) {
    String uploadDir = "artifactory_upload_${env.ORBIT_BUILD_NUMBER}"
    dir(uploadDir) {
        stashList.each { entry ->
            if (!entry.removeFlag) {
                unstash(entry.name)
                entry.removeFlag = true
            }
        }
        buildInfo << artifacts.upload(files: '**', flat: false, recursive: true)
    }
}

def uploadToArtifactoryByType(String artifactType) {
    // Same but filtered to stashList entries with matching .type
}
```

### `ArgumentHandler.groovy` — Fluent Parameter Validator

Used internally by `orbitbuild` and by `arguments.groovy` (the `vars/` step):

```groovy
new ArgumentHandler(script)
    .addString('component', mandatory: true)
    .addBoolean('flatten',  default: false)
    .addList('files',       default: ['**'])
    .addInteger('timeout',  mandatory: false)
    .parse(args)   // validates + coerces, calls script.error() on failures
```

### `CauseChain.groovy` — Build Lineage Traversal

Walks the Jenkins upstream-build chain to produce an HTML tree for email reports:

```groovy
// org.mcafee.orbit.CauseChain.CauseChain

@NonCPS
void init() {
    root = getBuildInfo(currentBuild.rawBuild)
}

@NonCPS
private ChainLink getBuildInfo(def rawBuild) {
    List causes = rawBuild.getCauses()
    ChainLink link = new ChainLink(
        name:    rawBuild.fullDisplayName,
        url:     rawBuild.absoluteUrl,
        result:  rawBuild.result?.toString() ?: 'RUNNING',
        commits: getCommits(rawBuild),     // git changesets
        causes:  causes.collect { c ->
            new Cause(
                description: c.shortDescription,
                parent: c instanceof UpstreamCause ? getBuildInfo(c.upstreamRun) : null
            )
        }
    )
    return link
}

@NonCPS
String format() { root.format() }   // delegates to ChainLink.format() → HTML ul/li tree
```

`@NonCPS` is required throughout because `rawBuild` objects (Jenkins Java API) are not CPS-serializable. The entire traversal must complete atomically — it cannot be checkpointed.

---

## Layer 12 — `@NonCPS` in Practice

Jenkins' CPS transformation instruments every Groovy method so the pipeline can pause/resume (survive Jenkins restarts mid-build). This works by serializing the entire call stack to disk. The problem: many objects can't be serialized.

`@NonCPS` opts a single method out of CPS transformation. The method runs atomically — it can't be paused, but it can use non-serializable objects freely.

**Required when using:**
- `new Date()` — not `Serializable`
- Jenkins Java API objects (`rawBuild`, `currentBuild.rawBuild`, `causes`, etc.)
- `XmlSlurper` output objects
- Any Java class not implementing `Serializable`

**What you give up:**
- The method cannot call any CPS-transformed method (no pipeline steps inside `@NonCPS`)
- The method cannot `sleep()` or `echo()` (pipeline steps) — use `println()` instead
- The method's stack frame is not checkpointed — if Jenkins restarts mid-method, the method restarts from the top

**In pipeline-common `src/`**, `@NonCPS` appears on:
- `Logger.getDateTime()` — `new Date()`
- `Bullseye.parse()` — `XmlSlurper`
- All `CauseChain.*` methods — Jenkins Java API

---

## Class Relationship Diagram

```
com.mcafee.orbit
│
├── Build                          ← Jenkinsfile entry point
│       ├── Configuration          ← user input DTO (@TupleConstructor)
│       └── BuildInternals         ← state container (private)
│               ├── Environment    ← typed env var accessors
│               ├── Context        ← wraps SerializableScript + bridges to vars/
│               ├── Logger         ← level-gated output (uses LogLevel)
│               ├── BuildConfiguration (extends Mappable)
│               │       └── BuildHierarchy  ← parses JOB_NAME → PRODUCT/COMPONENT
│               ├── AgentToolbox   ← unpacks orbit-agent-toolbox Groovy script
│               └── BuildArtifacts ← facade (lazy-init)
│                       └── BuildArtifactsHandler
│                               ├── BuildArtifactsStash    (RunnerWithParameters<StashParameters>)
│                               ├── BuildArtifactsUpload   (RunnerWithParameters<UploadParameters>)
│                               ├── BuildArtifactsDownload (RunnerWithParameters<DownloadParameters>)
│                               ├── BuildArtifactsArbitraryDownload (RunnerWithParameters<...>)
│                               └── BuildArtifactsPublish  (Runnable)
│
├── Runner.RunnerWithParameters<T> ← generic: run(T|Map|Closure) → validate → call(T)
│       └── [naming contract]: ClassName + "Parameters" loaded via GroovyClassLoader
│
├── Parameters.Parameters (extends Mappable)
│       ├── fromMap(Map) / fromClosure(Closure) / validate()
│       ├── @AllowEmpty  ← field annotation: null/empty OK
│       └── @Internal    ← field annotation: skip validation
│
├── Log.Logger / Log.LogLevel / LogLevels
├── Credentials.CredentialStore    ← static final credential ID constants
├── Pipeline.Context               ← SerializableScript wrapper + vars/ bridge
├── Pipeline.Environment           ← typed env var reader
├── Process.ShellRunner            ← env-var indirection pattern for shell args
├── Coverage.Bullseye              ← @NonCPS XmlSlurper for coverage XML
└── Utils.*                        ← Mappable, StringUtils, PathUtils, EmailUtils, AgentToolbox

org.mcafee
│
├── orbitbuild                     ← legacy script-style build profile (@Field state)
│       ├── addGIT / addMVN        ← git clone + bom.scmBOM
│       ├── addECM                 ← eCM download + bom.eCMBOM
│       ├── addOrbit               ← Radar search → Artifactory download → bom.orbitBOM
│       ├── addArtifactory         ← direct Artifactory download
│       ├── stashForUpload         ← queue files (increments stashNumber)
│       ├── uploadToArtifactory    ← unstash all + artifacts.upload + append buildInfo
│       └── publishBuildInfo       ← JFrog build record publish
│
└── orbit.*
        ├── ArgumentHandler        ← fluent Map parameter validator (used by vars/arguments.groovy)
        └── CauseChain.*
                ├── CauseChain     ← @NonCPS rawBuild chain walker
                ├── ChainLink      ← build node (name, url, result, commits, causes)
                ├── Cause          ← trigger source (description + parent ChainLink)
                └── Commit         ← git commit (type, author, revision)
```

---

## State Flow: From Jenkinsfile Call to Artifact in Artifactory

Tracing how a `buildProfile.addOrbit([component: 'SharedLibs'])` call travels through the class hierarchy:

```
Jenkinsfile
  buildProfile.addOrbit([component: 'SharedLibs'])
    │
    └── org.mcafee.orbitbuild.addOrbit(Map args)
            │  calls: radar.buildSearch(component: 'SharedLibs', ...)
            │  → vars/radar.groovy.buildSearch()
            │      → vars/request.groovy.get(url: "${RADAR_API}/Build/...")
            │          → pypeline.executeOnNode(['orbit', 'http', ...])
            │  ← returns { BUILDNUMBER: '42', VERSION: '19.5.0', PACKAGENUMBER: '7' }
            │
            └── orbitbuild.downloadFromArtifactory(component, version, buildNumber, files, target)
                    │  calls: context.artifacts.download(...)
                    │  → vars/artifacts.groovy.download()
                    │      → Artifactory plugin: download spec to target/
                    │  ← files now on disk at target/
                    │
                    └── bom.orbitBOM(buildInfo)
                            │  → vars/bom.groovy.orbitBOM()
                            │      → vars/request.groovy.post(url: "${RADAR_API}/Bom/...")
                            │  ← BOM entry created in Radar
                            │
                            └── return { BUILDNUMBER: '42', VERSION: '19.5.0', PACKAGENUMBER: '7' }
                                ← back to Jenkinsfile
```

Every step in this chain is reachable via the call stack, but each layer only knows about the one below it. `orbitbuild` calls `vars/` steps via the Groovy dynamic dispatch (it has access to the Jenkins pipeline scope because it was instantiated inside a `node {}` closure).

---

## Key Design Patterns Summary

| Pattern | Where | Purpose |
|---|---|---|
| **Facade** | `Build` over `BuildInternals`; `BuildArtifacts` over `BuildArtifactsHandler` | Stable public API that hides mutable internals |
| **Constructor DI** | `BuildInternals` assembles all components | Dependency graph is explicit — no implicit wiring |
| **Context bridge** | `Context` wraps `SerializableScript` | Lets `src/` classes call `vars/` steps and Artifactory plugin |
| **Naming-convention DI** | `RunnerWithParameters.getParametersInstance()` | ClassName+"Parameters" found via GroovyClassLoader |
| **Reflection-based validation** | `Parameters.validate()` + `fromMap()` | One validation path for all parameter DTOs |
| **@NonCPS boundary** | `Logger.getDateTime()`, `CauseChain`, `Bullseye.parse()` | Non-serializable objects stay in atomic methods |
| **Env-var indirection** | `ShellRunner` | Prevents shell injection — values never in command string |
| **Lazy init** | `BuildArtifacts` in `BuildInternals` | Artifact system only created if the build uses it |
| **Singleton accumulation** | `BuildArtifactsHandler.buildInfo`, `orbitbuild.buildInfo` | All upload operations contribute to one JFrog build record |
| **@Field for script state** | `org.mcafee.orbitbuild` | Groovy scripts need `@Field` for instance-level persistence |

---

## Cross-References

- **The 54 vars/ steps that call into this src/ layer**: [08-pipeline-common](08-pipeline-common.md), [13-pipeline-vars-deepdive](13-pipeline-vars-deepdive.md)
- **Credential IDs from CredentialStore in their Jenkins context**: [09-credentials-security](09-credentials-security.md)
- **How Artifactory upload fits into the BOM / Radar lifecycle**: [07-build-lifecycle-e2e](07-build-lifecycle-e2e.md)
- **The orbit-agent-toolbox script that AgentToolbox unpacks**: [15-orbit-pypeline](15-orbit-pypeline.md) (next)
- **Radar buildSearch / ArtifactoryUrl calls made by orbitbuild**: [06-radar-backend](06-radar-backend.md)
