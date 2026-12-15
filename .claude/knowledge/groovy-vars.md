# pipeline-common `vars/` Catalog

**How to update**: Re-run `/index-groovy-vars` to refresh from `repos/pipeline-common/vars/`. Manual edits to the table get overwritten — put deeper analysis in the "Notes" section below.

**Last refreshed**: 2026-06-08 — 54 files catalogued

These are the Groovy steps every team's Jenkinsfile can call via `@Library('pipeline-common')`. Quick reference instead of re-reading the lib each time.

**Tag legend**: `[fs]` writes files, `[net]` HTTP/external API, `[env]` mutates Jenkins env, `[sh]` shells out, `[secrets]` handles credentials.

---

## Steps

| Name | Signature | Tags | One-line purpose |
|---|---|---|---|
| `agent` | `(helper)` | `[env]` | Manages Jenkins agent/node configuration including creating, removing, and manipulating node labels. |
| `antivirus` | `call(List<String>, Integer)`, `call(String, Integer)`, `scanWorkspace(int, String)`, `avScanLocation(arg)` | `[net][sh][fs]` | Executes antivirus scans on specified locations and workspace, with results reported to Radar. |
| `arguments` | `call(Map)`, `call(Map, Closure)` |  | Parses and validates map arguments with type checking, default values, and mandatory parameter enforcement. |
| `artifacts` | `upload(Map)`, `download(Map)` | `[net][fs]` | Uploads to / downloads from Artifactory with checksum tracking and Radar integration. |
| `bom` | `(helper)` | `[net]` | Records build dependencies and environment details to Radar CMDB for reproducibility and traceability. |
| `buildKPIs` | `call(Map, Closure)` | `[sh][fs][net]` | Executes standard builds with optional Bullseye code coverage and QwietAI static analysis in parallel. |
| `buildnode` | `call(def, def, def)` |  | Deprecated wrapper that delegates to `node()`. |
| `bullseye` | `call(Map)`, `uploadToRadar(String, String)` | `[sh][fs][net]` | Performs Bullseye code coverage by building, testing, and capturing coverage data. |
| `cli` | `(empty)` |  | Helper file with Windows CLI string escape utilities. |
| `compile` | `call(Map, Closure)` |  | Wraps the build compilation stage with optional timeout configuration. |
| `config` | `call(String)`, `group(String)`, `array(String)` | `[net]` | Retrieves Radar configuration values by key, group, or array (with caching). |
| `coverity` | `call()` |  | Deprecated method with no effect. |
| `delivery` | `call(Map, Closure)` |  | Wraps the artifact delivery stage with optional timeout configuration. |
| `deprecated` | `call(boolean)` |  | Logs deprecation warnings for methods that are no longer recommended. |
| `ecm` | `getPackageJobDetails(arg)`, `getBuildJobDetails(arg)` | `[net][sh][fs]` | Queries eCM API for build/package job details and downloads dependencies from network shares. |
| `epo` | `createEPO2048Pkg(arg)` | `[sh][fs]` | Creates a signed ePO deployable package by signing catalog XML and zipping directory contents. |
| `execute` | `call(def)`, `call(def, def)` | `[sh]` | Executes OS-agnostic commands in the correct shell for the build node. |
| `git` | `gitMain(Map)`, `getCommitMessage(Map)` | `[net][sh]` | Clones GitHub repositories with LFS support and retrieves commit metadata with BOM reporting. |
| `global` | `(helper)` |  | Read-only configuration values (build system version, ORBIT log levels, proxy settings, tool paths). |
| `globalyzer` | `runGlobalyzer()` |  | Deprecated Globalyzer analysis. |
| `gpg` | `decryptFile(def filesToDecrypt)` |  | Deprecated GPG file decryption. |
| `gradle` | `call(Map arg)` | `[sh][env]` | Executes Gradle builds with wrapper support, enterprise repository configuration, and proxy settings. |
| `httpwrapper` | `orbitPostCurl(arg)`, `orbitCurl(def arg)` | `[net][sh]` | Deprecated HTTP wrappers for curl POST/GET with retry. |
| `jenkins` | `(helper)` |  | Helper utilities for Jenkins operations (cause chain retrieval, file attributes parsing, job config detection). |
| `jenkins_server` | `execute_command(List<String>, ...)`, `create_process(...)` | `[sh]` | Executes commands on the Jenkins master node via ProcessBuilder with timeout support. |
| `log` | `echo(Object, Closure)`, `debug(...)`, `info(...)`, `warn(...)`, `error(...)` |  | Structured logging at various levels (DEBUG/INFO/WARN/ERROR) with timestamp and trace. |
| `manifest` | `processManifestList(...)`, `processManifestSource(...)`, `processManifestMultidimensional(...)` | `[fs][sh]` | Parses manifest files using a Perl driver to extract file lists, source/dest mappings, or multidimensional data. |
| `maven` | `mavenMain(arg)`, `mavenOption(...)` | `[sh][env]` | Executes Maven builds with configurable home path, repository location, and build options. |
| `node` | `call(String label, Map options, Closure body)` | `[sh][env][net]` | Provisions Orbit build nodes with cloud/Docker support, version validation, and build record initialization. |
| `notify` | `notifyBuild(String/Map)`, `NotifyOnTriggerFailure(...)` | `[net][fs]` | Sends email notifications for build status changes and trigger failures with customizable templates. |
| `orbit` | `triggerBuild(...)`, `buildRecordId(...)`, `buildSha(...)`, `buildNumber(...)` | `[net][env]` | Triggers remote Orbit jobs and manages immutable build metadata (record ID, SHA, build number, package number). |
| `orbitDocker` | `call(Map arg)` | `[sh][net]` | Builds, tests, and publishes Docker images with tag generation and multi-registry support. |
| `packaging` | `call(Map timeLimit, Closure body)` |  | Wrapper stage for packaging artifacts with configurable timeout. |
| `prebuild` | `call(Map timeLimit, Closure body)` |  | Wrapper stage for pre-build tasks like dependency fetching. |
| `predelivery` | `call(Map timeLimit, Closure body)` |  | Deprecated pre-delivery stage wrapper. |
| `prepackage` | `call(Map timeLimit, Closure body)` |  | Wrapper stage for pre-packaging tasks (signing, analysis). |
| `pypeline` | `call()` | `[net][sh][secrets]` | Orchestrates orbit-pypeline commands for AV scanning, node provisioning, and file signing. |
| `qwietAI` | `call(Map options)` | `[net][sh]` | QwietAI static code analysis with configurable language, timeout, and error checking. |
| `radar` | `call()` | `[net][env]` | Creates Orbit build records in Radar with milestone, component, and user information from Jenkins. |
| `request` | `call(Map options)`, `get(Map)`, `post(Map)`, `put(Map)` | `[net][fs]` | HTTP requests (GET/POST/PUT) with JSON payloads, credentials, and response parsing. |
| `rethrow` | `call(Throwable e, String context, boolean notify)` |  | Re-throws caught exceptions with optional context logging and email notification to core team. |
| `secureenv` | `call(Closure body)` |  | Deprecated helper for executing closures in secure context. |
| `signing` | `call(Map args)` | `[net][sh][secrets]` | Signs files using configurable certificate, configuration, and signing type via the pypeline backend. |
| `simpleworkflow` | `call(Map arg, Closure preBuildClosure)` | `[sh]` | Wrapper around `buildKPIs` for simplified workflows with optional Bullseye and QwietAI integration. |
| `skipStage` | `call(String stageName, boolean skipIt, Closure body)` |  | Conditionally skips or executes specified pipeline stages with Radar milestone tracking. |
| `stage` | `call(String name, Map timeLimit, String onError, Closure body)` | `[env]` | Overrides Jenkins `stage` with timeout, error handling, and Radar build-step tracking. |
| `swid` | `call()` | `[fs][net]` | Generates and uploads SWID XML tag files to Artifactory for software identification compliance. |
| `symbols` | `uploadSymbols(def localSymbolsLocation)` | `[net][sh][fs]` | Uploads Windows PDB symbol files to the symbol server and transaction IDs to Radar. |
| `testing` | `call(String label, boolean failBuild, Map timeLimit, Closure body)` |  | Deprecated wrapper around `stage()` for testing with configurable failure behavior. |
| `utils` | `exponentialRetry(...)` | `[sh][fs]` | Utility collection: retry logic, file operations, drive mapping, build parameter helpers. |
| `verdir` | `runVerdir()`, `runVerdir(Map arg)` |  | Deprecated empty placeholder for version directory scanning. |
| `visualstudio` | `call(Map arg, Closure preBuildClosure)` | `[sh]` | Compiles Visual Studio solutions with configurable targets, Bullseye coverage, and QwietAI analysis. |
| `whitelisting` | `call(Map arg)` |  | Deprecated whitelisting step (redirects users to set milestones in Radar). |
| `ziputils` | `createZip(Map args)`, `unzipFile(Map args)` | `[fs][sh]` | Creates and extracts compressed archives using 7-Zip with optional password encryption. |

---

## Notes

### Deprecated steps (avoid using in new Jenkinsfiles)

`buildnode`, `coverity`, `globalyzer`, `gpg`, `httpwrapper`, `predelivery`, `secureenv`, `testing`, `verdir`, `whitelisting`. The lib keeps them as no-ops or thin redirects for backward compat — flag them when reviewing PRs.

### High-value steps to know cold

- **`node`** — every Jenkinsfile starts here; controls Orbit node provisioning, cloud/Docker, version pin.
- **`buildKPIs`** / **`simpleworkflow`** — the two "do a build" wrappers that include coverage + static analysis.
- **`stage`** — overrides Jenkins's native `stage` to add timeout + error handling + Radar tracking. Always preferred.
- **`signing`** — the canonical entry for all code-signing flows. Used heavily by ProTeTo/AllSigningJob.
- **`orbit.triggerBuild`** — the cross-pipeline trigger that's central to Orbit's choreography.
- **`radar`** + **`bom`** + **`config`** — Radar integration trio: create the build record, log the BOM, fetch config.

### Side-effect hotspots

Any step tagged `[secrets]` (`pypeline`, `signing`) needs credential-handling review. `[net][fs]` steps (`artifacts`, `request`, `symbols`) are where most build failures appear — they touch the network and disk both.
