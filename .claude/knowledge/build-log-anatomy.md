# Build Log Anatomy — How to Read an Orbit Jenkins Console Log

**Source of truth**: annotated from the live QA console log of `ProTeTo/NPS_Tests/debian11` build #1 (K8s path, 2026-07-20). Corroborated against `repos/pipeline-common/vars/*.groovy` and [[orbit-lifecycle]]. When this file conflicts with a live log, the live log wins.

**How to update**: When pipeline-common changes the log output sequence (new steps, changed messages), or when a new provisioning path appears, update the relevant phase.

Cross-refs: [[orbit-lifecycle]] for the conceptual flow, [[orbit-node-execution]] for the two-agent dance, [[orbit-jenkinsfile-anatomy]] for the Jenkinsfile structure.

---

## Why this file exists

Jenkins console logs are the primary debugging artifact in Orbit. Understanding what each section means — and what's normal vs. alarming — is essential for validation. This file maps every phase of the log to its pipeline-common step, the Radar API calls it triggers, and the gotchas to watch for.

---

## Phase map (13 phases in a typical build)

```
Phase 1: Trigger & Library Load          ← who kicked it off, which Jenkinsfile, FSSCM load
Phase 2: BuildProfile Init               ← orbitbuild() instantiation, CPS warnings
Phase 3: Master-Side Config Fetch        ← GET BuildConfiguration/GetValues, GithubInstance/getAll
Phase 4: Node Acquisition                ← K8s pod schedule OR NPS provisioning
Phase 5: Radar Build Record Creation     ← POST Build/BuildRecord → BuildRecordID
Phase 6: BOM Init + Milestone Advance    ← POST bom/Bom, POST Build/BuildMilestone
Phase 7: Notification Check              ← notify.notifyBuild('started') → usually "DO NOT NOTIFY"
Phase 8: pypeline Bootstrap on Node      ← pip upgrade + orbit_pypeline install from Artifactory
Phase 9: Node Registration in Radar      ← POST Build/Node
Phase 10: Environment Dump               ← full env var listing (if debuglevel ≥ 4)
Phase 11: SCM Checkout(s)                ← OrbitTempCheckoutDirectory + actual product checkout
Phase 12: User Pipeline Body             ← stages (compile → test → package → sign → deliver)
Phase 13: Teardown & Notification        ← node release, final notify
```

---

## Phase 1: Trigger & Library Load

**What you see:**
```
Started by upstream project "ProTeTo/NPS_Tests/load_main_job" build number 1
originally caused by:
 Started by user svc-pdsval-test
Obtained NPS/npsbuild.txt from git git@github.trellix.com:trellix-utilities/orbit-validation.git
Loading library orbit@development
FSSCM.checkout /var/jenkins_config/pipeline-common to /var/lib/jenkins/workspace/...@libs/...
Processed 112 files (112 new, 0 modified, 0 deleted)
FSSCM.check completed in 17 milliseconds
```

**What it means:**
- **Trigger chain**: `load_main_job` (the fanout orchestrator from `trigger_master_builds.py`) triggered this specific label job. The root cause is `svc-pdsval-test` (the validation service account).
- **Jenkinsfile source**: `NPS/npsbuild.txt` from `orbit-validation.git` — the Jenkinsfile path is configured in Radar's `ScmScriptPath` for this job.
- **Library loading**: `orbit@development` is the shared pipeline-common library. Loaded via FSSCM (FileSystem SCM), NOT `@Library`. The library is pre-mounted at `/var/jenkins_config/pipeline-common` on every Jenkins controller. The `@libs/` suffix is Jenkins' automatic namespace for libraries.
- **112 files**: the entire `vars/` + `src/` tree of pipeline-common. Loaded once per build, takes <20ms.

**What to watch for:**
- `Loading library orbit@<branch>` — confirms which pipeline-common branch is active (should be `development` in QA, `master` in PROD).
- If it says `@Library('pipeline-common')` instead of `orbit@development`, the Jenkinsfile is wrong — see [[orbit-jenkinsfile-anatomy]].

---

## Phase 2: BuildProfile Init

**What you see:**
```
[Pipeline] newBuildInfo
Did you forget the `def` keyword? WorkflowScript seems to be setting a field named buildProfile
(to a value of type orbitbuild) which could lead to memory leaks or other issues.
[Pipeline] properties
```

**What it means:**
- `newBuildInfo()` initializes the `buildProfile` object (type `orbitbuild`), which holds per-build state throughout the pipeline.
- The CPS warning about the missing `def` keyword is **harmless and expected**. It appears in every Orbit build because scripted pipelines set `buildProfile` as a script-level field rather than a local variable. Jenkins CPS (Continuation Passing Style) serialization flags this as a potential memory leak, but in practice the object is small and short-lived.

**What to watch for:**
- This warning is normal. Ignore it unless you see it for unexpected variable names (which might indicate a script bug).

---

## Phase 3: Master-Side Config Fetch

**What you see:**
```
[11:18:50.602] INFO [request()] Performing HTTP GET request to '.../BuildConfiguration/GetValues'.
...
DEBUG:orbit-pypeline:HTTP request options: {"url": "...", "master": true, "method": "GET", ...}
DEBUG:urllib3.connectionpool:https://radar-qa...:8080 "GET /v1/api/BuildConfiguration/GetValues HTTP/1.1" 200 None

[11:18:51.428] INFO [request()] Performing HTTP GET request to '.../GithubInstance/getAll'.
...
```

**What it means:**
- These calls run on the Jenkins controller (inside the `pypeline` container agent) via `pypeline.executeOnJenkinsServer()`.
- `BuildConfiguration/GetValues` fetches the entire Orbit config (signing server URLs, Artifactory URL, Radar API base, pypeline version, etc.). This populates all the `env.*` vars that the build uses.
- `GithubInstance/getAll` enumerates the GitHub Enterprise instances configured in Radar — needed to resolve SCM URLs later.
- The `"master": true` flag in the HTTP options JSON indicates this is a master-side call. Node-side calls show `"master": false`.

**What to watch for:**
- Non-200 responses here are fatal — the build can't proceed without config.
- Timeout is 3 minutes per call (`retry` + `timeout` blocks visible in the log).
- If you see `Starting new HTTPS connection` repeatedly, it means connection reuse isn't happening — each call opens a fresh TLS connection to Radar.

---

## Phase 4: Node Acquisition

**What you see (K8s path):**
```
[Pipeline] timeout
Timeout set to expire in 1 day 0 hr
[Pipeline] node
Still waiting to schedule task
Waiting for next available executor on 'debian11-debian11-latest-xxm96'
Agent debian11-debian11-latest-xxm96 is provisioned from template debian11 debian11_latest
Running on debian11-debian11-latest-xxm96 in /home/jenkins/agent/workspace/ProTeTo/NPS_Tests/debian11
[Pipeline] {
[Pipeline] container
```

**What it means:**
- The 1-day timeout is the outer bound for the entire `node()` block (hardcoded in `node.groovy` — see [[orbit-node-execution]]).
- **K8s pod naming convention**: `{label}-{label}-latest-{random5}` → `debian11-debian11-latest-xxm96`. The `latest` suffix comes from the pod template name `debian11_latest`.
- **Pod template naming**: `{label} {label}_latest` → `debian11 debian11_latest`. The first part is the label, the second is the template name in JCASC.
- `[Pipeline] container` — enters a specific container within the K8s pod. For K8s builds, the Jenkins agent runs in a JNLP sidecar, and user code executes in the designated build container.
- No NPS/ePortal calls appear for K8s-path builds — the Kubernetes plugin handles provisioning directly.

**For NPS path (Windows/OSX VMs)**, you'd instead see:
```
pypeline.executeOnJenkinsServer(): orbit nps provision-node ...
POST eportal.../CDAAPI/createPod
poll getJobStatus ... (repeated until ready)
agent.CreateNode(...)
pypeline.connectNode(...)
```

**What to watch for:**
- `Still waiting to schedule task` — if this persists, the K8s cluster may be at capacity (pod pending, no available nodes).
- `JENKINS-30600: special launcher ... will be ignored` — this warning appears on K8s builds because the Kubernetes plugin's `ContainerExecDecorator` doesn't propagate to git operations. Git runs outside the designated container as a result. **Harmless** but visually noisy. Appears once per git operation.
- The underlying GKE node hostname is visible in JNLP connection details: `gke-orbit-qa-cluster-primary-node-poo-<hash>.us-central1-a.c.svc-orbit-dev-11.internal` — confirms cluster `orbit-qa-cluster`, project `svc-orbit-dev-11`, zone `us-central1-a`.

---

## Phase 5: Radar Build Record Creation

**What you see:**
```
[11:19:30.949] DEBUG [radar()] Creating the build record in Radar...
[11:19:30.973] WARN [radar()] Could not find the user info, and it will not be updated in radar.
[11:19:31.023] DEBUG [utils.mapReporter()]
Branch (java.lang.String): master
BuildMilestone (java.lang.String): Queued
BuildSystemJobName (java.lang.String): debian11
...
Parameters (null): [debuglevel:4, payload:, EnableQwietAI:false, buildNodeLabel:debian11, stageRetryCount:3]
Product (java.lang.String): ProTeTo
...

[11:19:31.087] INFO [request()] Performing HTTP POST request to '.../Build/BuildRecord'.
DEBUG:orbit-pypeline:HTTP request options: {"url": "...", "json": {"Branch": "master", "BuildMilestone": "Queued", ...}, ...}
..."POST /v1/api/Build/BuildRecord HTTP/1.1" 200 None
```

**What it means:**
- `radar()` is the `vars/radar.groovy` entry point. Creates the build record that threads through everything.
- The `WARN` about user info: service-account triggers (`svc-pdsval-test`) have no Okta mapping, so `UserInfo` is empty.
- `utils.mapReporter()` dumps the full payload before sending — useful for debugging misattributed builds.
- The POST returns `BuildRecordID` (e.g. `2104680`) — this ID appears in every subsequent Radar call.
- `BuildMilestone: Queued` is the initial state (numeric 1).
- `Parameters` captures the build params: `debuglevel`, `buildNodeLabel`, `stageRetryCount`, `EnableQwietAI`.

**What to watch for:**
- If `Product` or `Component` is wrong, the build record ends up in the wrong Radar hierarchy.
- `ComponentVersion: 0.0.1` is the default for test/smoke jobs; real product builds have meaningful versions.

---

## Phase 6: BOM Init + Milestone Advance

**What you see:**
```
[11:19:32.076] INFO [radar()] Creating CMDB BOM record
[11:19:32.128] INFO [bom.initBOM()] Initializing BOM for the build.
...POST .../bom/Bom... {"BuildRecordId": 2104680, "BomType": "BuildSystem Environment", "BuildSystem": "Orbit", "BuildSystemVersion": "development"}
..."POST /v1/api/bom/Bom HTTP/1.1" 204 0

...POST .../Build/BuildMilestone... {"BuildRecordID": 2104680, "BuildMilestone": "Build started", "Username": "svcacct-orbit-build", "Comment": "Build has started"}
..."POST /v1/api/Build/BuildMilestone HTTP/1.1" 200 None
```

**What it means:**
- `bom.initBOM()` creates the Bill of Materials record with `BomType: BuildSystem Environment` — captures what build infrastructure was used.
- `BuildSystemVersion: development` reflects the pipeline-common branch.
- The milestone advance to `Build started` (numeric 5) is the first automatic milestone. Everything after this is either automatic (per-stage BuildStep) or manual (team calls `updateBuildMileStoneInRadar`).
- `svcacct-orbit-build` is the system identity used for milestone updates — not the triggering user.

---

## Phase 7: Notification Check

**What you see:**
```
[11:19:33.873] DEBUG [notify.notifyBuild()] Args passed to notifyBuild :
[buildStatus:started]
[11:19:33.889] DEBUG [notify.notifyBuild()] Using default templateLocation
[11:19:33.909] DEBUG [notify.notifyBuild()] email_DL: null
[11:19:33.926] DEBUG [notify.notifyBuild()] email_DL: null
[11:19:33.940] DEBUG [notify.notifyBuild()] DO NOT NOTIFY
```

**What it means:**
- `notify.notifyBuild('started')` checks for a configured email distribution list.
- `email_DL: null` → no DL configured for this product/component → `DO NOT NOTIFY`.
- Most test/smoke jobs don't have email configured. Real product builds may have DLs.

---

## Phase 8: pypeline Bootstrap on Node

**What you see:**
```
[11:19:34.759] INFO [pypeline.executeOnNode()] Executing orbit pypeline: [version]
...
+ /usr/local/orbit/pypeline/orbit -L DEBUG version
Looking in indexes: https://artifactory.trellix.com/.../pds-pypi-virtual/simple
...
Collecting pip
  Downloading .../pip-26.0.1-py3-none-any.whl (1.8 MB)
...
Successfully installed pip-26.0.1
...
Collecting orbit_pypeline==2.15.0.1
...
Successfully installed boto3-1.34.159 ... orbit_pypeline-2.15.0.1 ... urllib3-1.26.20
[11:19:55.520] INFO [node()] Orbit pypeline has been successfully installed on the node.
```

**What it means:**
- First call on the node is `orbit version` — this triggers the pypeline bootstrap.
- The `/usr/local/orbit/pypeline/orbit` entrypoint is a shell wrapper that detects the target version (`env.ORBIT_PYPELINE_VERSION`), creates a venv at `.orbit/venvs/<version>/`, upgrades pip, then installs `orbit_pypeline==<version>` from Artifactory's `pds-pypi-virtual` index.
- **The bootstrap takes ~25 seconds** (11:19:30 → 11:19:55) — mostly pip download time. On nodes with cached venvs (KeepFailedNode retries), it's near-instant.
- Dependencies installed: `boto3` (AWS SDK for signing), `bsdiff4` (binary diff), `requests`, `setuptools`.
- After install: version verification happens (must match `env.ORBIT_PYPELINE_VERSION`; mismatch = fatal).

**What to watch for:**
- Artifactory timeouts during pip install → build fails before user code runs.
- Version mismatch → "Unexpected version of orbit-pypeline installed on the build node."
- `urllib3` version pinned to 1.x (not 2.x) for compatibility — if you see urllib3 2.x, something's wrong.

---

## Phase 9: Node Registration in Radar

**What you see:**
```
[11:19:55.580] INFO [request()] Performing HTTP POST request to '.../Build/Node'.
...
{"url": "...Build/Node", "json": {"buildRecordID": 2104680, "nodeName": "debian11-debian11-latest-xxm96",
 "jobGuid": null, "nodeLabel": "debian11", "guestNodeLabel": null, "guestImage": null}, "master": false}
..."POST /v1/api/Build/Node HTTP/1.1" 200 None
```

**What it means:**
- Registers the actual node name and label with Radar, linking it to the BuildRecord.
- `jobGuid: null` for K8s builds (no NPS job GUID). NPS builds would have the ePortal GUID here.
- `"master": false` confirms this call runs on the node, not the controller.
- `guestNodeLabel` and `guestImage` are null for non-nested builds (they're used when a build spawns sub-nodes).

---

## Phase 10: Environment Dump

**What you see:**
```
[11:19:57.319] DEBUG [utils.mapReporter()]
ARTIFACTORY_INSTANCE (java.lang.String): TRELLIX_PROD
ARTIFACTORY_URL (java.lang.String): https://artifactory.trellix.com/artifactory/
...
BUILD_RECORD_ID (java.lang.String): 2104680
BUILDVERSION (java.lang.String): 0.0.1
...
ORBIT_BUILD_ENV (java.lang.String): staging
ORBIT_BUILD_ENV_OC (java.lang.String): QA
ORBIT_BUILD_NUMBER (java.lang.String): 182120
ORBIT_PYPELINE_VERSION (java.lang.String): 2.15.0.1
ORBIT_TEST_JOB (java.lang.String): true
RADAR_API (java.lang.String): https://radar-qa.orbit.corp.entsec.com:8080/v1/api
RadarEnvironment (java.lang.String): qa
...
```

**What it means:**
- `utils.mapReporter()` dumps the full environment at `debuglevel ≥ 4`.
- This is the definitive reference for what env vars are available during a build.

**Key env vars and their sources:**

| Variable | Source | Meaning |
|---|---|---|
| `BUILD_RECORD_ID` | Radar POST response | The universal join key for this build |
| `BUILDVERSION` | Radar config or Jenkinsfile | Semantic version (0.0.1 for test jobs) |
| `ORBIT_BUILD_NUMBER` | Radar BuildRecord response | Sequential Orbit-wide build number |
| `ORBIT_BUILD_ENV` | Radar config | `staging` (QA) or `production` (PROD) |
| `ORBIT_BUILD_ENV_OC` | Radar config | Human-readable env: `QA`, `PROD` |
| `RadarEnvironment` | Radar config | `qa` or `prod` — used by pypeline for API routing |
| `ORBIT_PYPELINE_VERSION` | Radar config | Target pypeline version (node must match) |
| `ORBIT_TEST_JOB` | Job config | `true` for test/validation jobs; omitted or `false` for real product builds |
| `ORBIT_JOB_TYPE` | Job config | `Default`, `BUILD`, `PACKAGE`, `BUILDANDPACKAGE` |
| `skipECM` | Job config | `true` skips ECM (Export Compliance) checks |
| `EMAILONLYONFAILURE` | Job config | `true` = only email on failure, not success |
| `CAUSECHAIN` | pipeline-common | Disabled by default; set `env.CAUSECHAIN_ENABLED = 'true'` to enable |
| `library.orbit.version` | FSSCM | Which pipeline-common branch is loaded |
| `DEBUGLEVEL` | Build param | 0-4; higher = more verbose logging |
| `linux_signing_server` | Radar config | Signing service URL per platform |
| `defaultRadarURLBase` | Radar config | Radar hostname (without port/path) |

---

## Phase 11: SCM Checkout(s)

**Two-checkout pattern** (for non-inline-script jobs):

### Checkout 1: Build Script (OrbitTempCheckoutDirectory)
```
[11:19:57.639] DEBUG [jenkins.isInlineScript()] Checking if the job is using an inline script...
[11:19:57.694] INFO [jenkins.isInlineScript()] INFO: This job is using an SCM script
[Pipeline] dir
Running in .../OrbitTempCheckoutDirectory
[Pipeline] checkout
Cloning repository git@github.trellix.com:trellix-utilities/orbit-validation.git
...
Checking out Revision 18a9eb6... (origin/master)
```

- `jenkins.isInlineScript()` determines if the Jenkinsfile is embedded in the job config or in a separate SCM repo.
- For SCM scripts: clones the build-script repo (here `orbit-validation.git`) into `OrbitTempCheckoutDirectory` to access the Jenkinsfile and any supporting scripts.
- After checkout: `rm -rf OrbitTempCheckoutDirectory OrbitTempCheckoutDirectory@tmp` — cleaned up immediately.
- **BOM CodeExport** follows: `POST bom/CodeExport` records the SCM provenance (commit, branch, URL) in Radar.

### Checkout 2: Product Source (actual workspace)
```
[11:20:13.221] INFO [orbitbuild.addGIT()] Using git branch: 2f5abcf...
[11:20:13.309] DEBUG [utils.formatPathForOS()] checking path OS compatibility...
...
Cloning repository git@github.trellix.com:trellix-utilities/secret-cm.git
...
Checking out Revision 2f5abcf... (detached)
```

- `addGIT()` resolves the actual product source repo from Radar's job configuration.
- The product code is cloned directly into the workspace (no subdirectory).
- Uses `ghe_trellix_ssh` credential for GHE access.
- Git LFS pull runs after checkout (`git lfs pull origin`).

**What to watch for:**
- `Warning: JENKINS-30600` during git operations on K8s builds — the Kubernetes plugin's `ContainerExecDecorator` doesn't propagate to git. **Harmless** but appears once per git checkout.
- `Enabling Git LFS pull` — if LFS is configured but the server is unreachable, this can timeout (default 90s).
- For inline-script jobs (Jenkinsfile embedded in the job config), only Checkout 2 happens; Checkout 1 is skipped.

---

## Phase 12: User Pipeline Body

Not shown in the NPS_Tests smoke build (the log was captured mid-checkout), but the typical structure is:

```
stage('Compile')      → radar.markBuildStep('Compile', 'IN_PROGRESS') → user code → SUCCESS/FAILED
stage('Test')         → same pattern → publish test results
stage('Packaging')    → create artifacts
stage('Pre-Delivery') → AV scan
stage('Signing')      → code signing (platform-specific)
stage('Delivery')     → upload to Artifactory
```

Each stage is wrapped by `stage.groovy` with automatic BuildStep tracking and a 5-hour default timeout. See [[orbit-lifecycle#key-orchestration-steps]] for details.

---

## Phase 13: Teardown & Notification

Not shown in this log, but the `finally` block in `node.groovy`:

```
pypeline.releaseNode(jobGuid)     → POST eportal.../freeLease (NPS) or K8s pod destruction
agent.RemoveNode(nodeName)        → deregister from Jenkins
notify.notifyBuild('SUCCESSFUL' | 'FAILED')
radar.updateBuildMileStoneInRadar(...)   → only if Jenkinsfile explicitly calls it
```

---

## Radar API Call Sequence (complete, as observed)

| # | Timing | Where | Method | Endpoint | Purpose |
|---|---|---|---|---|---|
| 1 | 11:18:50 | Master | GET | `BuildConfiguration/GetValues` | Load env config |
| 2 | 11:18:51 | Master | GET | `GithubInstance/getAll` | Enumerate SCM servers |
| 3 | 11:19:31 | Node | POST | `Build/BuildRecord` | Create build record → returns `BuildRecordID` |
| 4 | 11:19:32 | Node | POST | `bom/Bom` | Initialize BOM (BuildSystem Environment) |
| 5 | 11:19:33 | Node | POST | `Build/BuildMilestone` | Advance to "Build started" |
| 6 | 11:19:55 | Node | POST | `Build/Node` | Register node info |
| 7 | 11:20:10 | Node | POST | `bom/CodeExport` | Record SCM provenance |
| ... | ... | Node | POST | `Build/BuildStep` | Per-stage IN_PROGRESS/SUCCESS (in user body) |

**Time budget**: Master config fetch (~1s) → Node acquisition (~40s for K8s, 2-10min for NPS) → Radar registration (~3s) → pypeline bootstrap (~25s) → SCM checkout (~15s) → user body.

---

## Common log patterns and what they mean

| Pattern | Meaning | Action |
|---|---|---|
| `Did you forget the 'def' keyword?` | CPS warning for script-level variables. Harmless. | Ignore |
| `JENKINS-30600: special launcher ... will be ignored` | K8s plugin limitation with git. | Ignore |
| `Still waiting to schedule task` | K8s cluster at capacity or label mismatch. | Check cluster/node pool capacity |
| `DO NOT NOTIFY` | No email DL configured. | Normal for test jobs |
| `Could not find the user info` | Service-account trigger has no Okta mapping. | Normal for automated builds |
| `"master": true` in HTTP debug | Call runs on Jenkins controller. | Informational |
| `"master": false` in HTTP debug | Call runs on build node. | Informational |
| `Masking supported pattern matches of $REQUEST_TOKEN` | withCredentials() injecting Radar auth. | Normal |
| `Avoid second fetch` | Jenkins git plugin optimization — skips redundant fetch. | Normal |
| `Enabling Git LFS pull` | Git LFS is configured for this repo. | Watch for LFS timeouts |

---

## Source pointers

- pipeline-common phases map to: [vars/node.groovy](../../repos/pipeline-common/vars/node.groovy), [vars/radar.groovy](../../repos/pipeline-common/vars/radar.groovy), [vars/pypeline.groovy](../../repos/pipeline-common/vars/pypeline.groovy), [vars/bom.groovy](../../repos/pipeline-common/vars/bom.groovy), [vars/notify.groovy](../../repos/pipeline-common/vars/notify.groovy)
- pypeline bootstrap: [orbit_pypeline/__init__.py](../../repos/orbit-pypeline/orbit_pypeline/__init__.py)
- K8s template config: see [[orbit-jenkins-masters]] for JCASC kubernetes.yaml rendering
