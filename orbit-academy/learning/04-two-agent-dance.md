# Ticket 4: The Two-Agent Dance — What Happens Inside a Build

> **Prerequisites:** [00 — Foundations](00-foundations.md) (CI/CD, Jenkins agents, K8s), [01 — Orbit Universe](01-orbit-overview.md) (subsystems), [02 — Jenkins Multi-Tenancy](02-jenkins-multi-tenancy.md) (masters, shared library), [03 — Build Node Provisioning](03-build-node-provisioning.md) (NPS, orbit-provisioner, K8s routing)

---

## Layer 1 — The Foundation (explain it to a 10th grader)

### The Construction Site Analogy

Imagine you're building a house. You have two teams:

**Team 1 — The Site Manager** sits in a downtown office (the Kubernetes cluster). They have all the blueprints (pipeline logic), project tracking tools (Radar API access), and a phone to order supplies. They don't get their hands dirty — they coordinate.

**Team 2 — The Construction Crew** is at the actual building site (the build node VM). They have the power tools (compilers, SDKs), raw materials (source code), and muscle to do the physical work. They don't know about project management — they just follow instructions.

```
    ┌──────────────────────────────┐     ┌──────────────────────────────┐
    │  DOWNTOWN OFFICE             │     │  CONSTRUCTION SITE           │
    │  (pypeline K8s pod)          │     │  (build node VM)             │
    │                              │     │                              │
    │  ✓ Has blueprints            │     │  ✓ Has power tools           │
    │    (pipeline logic)          │     │    (compilers, SDKs)         │
    │  ✓ Talks to HQ              │     │  ✓ Does the actual work      │
    │    (Radar, NPS APIs)         │     │    (compile, sign, test)     │
    │  ✓ Orders supplies           │     │  ✓ Stores the finished       │
    │    (provisions nodes)        │     │    product (artifacts)       │
    │  ✗ Can't build anything      │     │  ✗ Doesn't know the         │
    │    (no build tools)          │     │    big picture               │
    │                              │     │                              │
    │     Gives orders via ───────────────▶  phone/radio                │
    │     SSH or HTTP              │     │  (network connection)        │
    └──────────────────────────────┘     └──────────────────────────────┘
```

The site manager calls the crew using different communication methods depending on the crew's language:
- **Linux/macOS crew** → phone call (SSH — a secure remote login protocol)
- **Windows crew** → walkie-talkie (HTTP listener on port 9092 — a small web server baked into every Windows VM)
- **K8s container crew** → they're already in the same office (shared workspace volume — no network hop needed)

### Why two agents and not one?

You might ask: "Why not just have one agent that both coordinates AND builds?"

Three reasons:

1. **Reliability.** The site manager runs on Kubernetes — if it crashes, K8s restarts it. Build nodes are one-off VMs that can't self-heal. Separating them means orchestration logic is always running on reliable infrastructure.

2. **Flexibility.** The site manager is the same lightweight container every time. The build node varies wildly — it could be a Windows Server 2019 VM, a macOS ARM machine, or a CentOS 7 Docker container. By separating them, you avoid coupling orchestration to OS-specific environments.

3. **Security.** The site manager has credentials to talk to Radar, NPS, and other services. You don't want those credentials scattered across hundreds of different build nodes. The manager holds the keys; the crew just builds.

### What happens during a build (simplified)

```
    1. Jenkins master says: "Run this pipeline"
    2. Site manager (pypeline pod) wakes up on Kubernetes
    3. Site manager calls NPS: "I need a Windows VM with Visual Studio"
    4. NPS creates the VM and hands back its IP address
    5. Site manager registers the VM as a Jenkins agent
    6. Site manager tells the VM: "Connect to Jenkins" (via SSH or HTTP)
    7. Jenkins pipeline stages run ON the build node
       └── prebuild → compile → packaging → signing → delivery
    8. Artifacts uploaded to Artifactory
    9. Build finishes → site manager tells NPS: "Release the VM"
   10. VM is destroyed. Clean slate for the next build.
```

---

## Layer 2 — How It Works (architecture and flows)

### The Two Agents in Detail

Every Orbit build uses **two Jenkins agents**, not one. This is the single most important architectural concept to understand about Orbit's build system.

```
  ┌─────────────────────────────────────────────────────────────────────┐
  │                     JENKINS MASTER (controller)                     │
  │                     Parses Jenkinsfile, dispatches stages            │
  └───────────┬─────────────────────────────────────────┬───────────────┘
              │                                         │
              │ Agent 1: pypeline pod                   │ Agent 2: build node
              │ (K8s, always same image)                │ (VM/container, OS-specific)
              │                                         │
  ┌───────────▼──────────────┐          ┌───────────────▼────────────────┐
  │  pypeline-XXXXX pod      │          │  Build Node VM                 │
  │  (K8s cluster)           │ ──SSH──▶ │  (GCP / vSphere / AWS / Mac)   │
  │                          │  or HTTP │                                │
  │  Contains:               │          │  Contains:                     │
  │  • orbit-pypeline CLI    │          │  • Build tools (compilers,     │
  │  • Python runtime        │          │    SDKs, signing tools)        │
  │  • SSH client            │          │  • Jenkins agent JAR           │
  │  • Radar/NPS credentials │          │  • orbit-pypeline CLI          │
  │                          │          │  • Source code (after checkout) │
  │  Runs:                   │          │                                │
  │  • Pre-build setup       │          │  Runs:                         │
  │  • Node provisioning     │          │  • All build stages            │
  │  • Radar API calls       │          │  • Compilation                 │
  │  • Node teardown         │          │  • Signing, AV scanning        │
  │                          │          │  • Artifact upload             │
  └──────────────────────────┘          └────────────────────────────────┘
```

### Agent 1 — The Pypeline Pod

The first agent is a lightweight Kubernetes pod named `pypeline-XXXXX` (random suffix). It runs on the same K8s cluster where the Jenkins master lives. Think of it as a proxy — it receives pipeline instructions from the Jenkins master and translates them into actions: provisioning nodes, calling Radar APIs, managing credentials.

Key characteristics:
- **Identical every time.** Same Docker image, same tools, same configuration. No per-team customization.
- **Short-lived.** Created when a build starts, destroyed when it ends. Lifespan = build duration.
- **Has the credentials.** Radar auth tokens, NPS credentials, Artifactory credentials — all injected into this pod, not the build node.
- **Runs orchestration code.** The `executeOnJenkinsServer()` lane in `pypeline.groovy` runs commands here.

### Agent 2 — The Build Node

The second agent is the actual compute where user code compiles. It can be:
- A GCP Compute Engine VM (most common for Linux/Windows)
- A vSphere VM (legacy, still used)
- An AWS EC2 instance (ARM builds)
- A macOS machine via Parallels (Mac builds)
- A Kubernetes container (Docker-based builds — already on the cluster, no NPS needed)

Key characteristics:
- **OS and tool-specific.** A Windows node has Visual Studio; a Linux node has GCC; a macOS node has Xcode. Determined by the `buildNodeLabel` in the Jenkinsfile.
- **Ephemeral.** Created for one build, destroyed after. No state carries between builds.
- **Has `orbit-pypeline` CLI.** The Python CLI is pre-installed on every build node image, enabling it to call signing services, upload artifacts, and run AV scans.
- **Connected back to Jenkins.** After provisioning, the node registers as a Jenkins agent so the master can dispatch stages to it.

### Connection Flow — How the Two Agents Link Up

The pypeline pod provisions the build node, then must establish a connection so Jenkins can send work to it. The mechanism depends on the operating system:

| OS | Detection | Connection Mechanism | How It Works |
|---|---|---|---|
| **Windows** | Label starts with `w` | HTTP POST to `:9092` + JNLP inbound | Pypeline POSTs `connect-agent-to-jenkins.cmd` to the Windows VM's HTTP listener, which downloads the Jenkins agent JAR and connects back to the master via JNLP on port 50000 |
| **Linux** | Label doesn't start with `w`, `osx`, or `osxarm` | SSH on port 22 | Jenkins SSH launcher connects directly using the `orbit_node_ssh` credential (SSH key) |
| **macOS** | Label starts with `osx` or `osxarm` | SSH on port 22 | Same as Linux, plus `security unlock-keychain` for code signing certificates |
| **K8s container** | K8s pod template matches label | Sidecar exec | No network connection needed — the container runs as a sidecar in the same pod, sharing workspace via volume mount |

```
  ┌──────────────────────────────────────────────────────────────────────┐
  │                        CONNECTION FLOW                               │
  │                                                                      │
  │  pypeline pod                      Build Node                        │
  │  ───────────                       ──────────                        │
  │                                                                      │
  │  LINUX/MAC PATH:                                                     │
  │  1. NPS provisions VM ──────────────▶ VM boots with sshd running     │
  │  2. agent.groovy CreateNode()        (SSHLauncher, port 22,          │
  │     registers in Jenkins              'orbit_node_ssh' credential)   │
  │  3. Jenkins SSH launcher ───SSH───▶  Agent JAR starts automatically  │
  │  4. Agent connects back on :50000    ◀──JNLP────  to master         │
  │                                                                      │
  │  WINDOWS PATH:                                                       │
  │  1. NPS provisions VM ──────────────▶ VM boots with :9092 listener   │
  │  2. agent.groovy CreateNode()        (JNLPLauncher, no IP needed)    │
  │     registers in Jenkins                                             │
  │  3. pypeline.connectNode() ─HTTP──▶  POSTs connect-agent cmd         │
  │     POST :9092/v1.0/execute          with JNLP secret               │
  │  4. Agent connects back on :50000    ◀──JNLP────  to master         │
  │                                                                      │
  │  K8s CONTAINER PATH:                                                 │
  │  1. Pod template matches label ────▶ Container starts as sidecar     │
  │  2. No CreateNode needed             Shares workspace volume         │
  │  3. Jenkins uses exec transport      No network hop                  │
  └──────────────────────────────────────────────────────────────────────┘
```

### The Two Execution Lanes

Once both agents are running, `pypeline.groovy` provides two ways to execute commands — and understanding which runs where is critical:

| Method | Runs On | Use Case | Example |
|---|---|---|---|
| `executeOnJenkinsServer()` | Pypeline pod (K8s) | Pre-provisioning API calls, credential setup, HTTP bridge operations | Calling Radar API, setting up netrc for Artifactory |
| `executeOnNode()` | Build node (VM) | Actual build work — compilation, signing, testing, artifact upload | Running `msbuild`, `gradle build`, `orbit signing sign-file` |

This separation exists because some work must happen *before* a build node exists (like provisioning it), and some work requires the specific tools on the build node.

### The Workspace

Every build gets an isolated workspace on the build node. The path depends on the OS:

| OS | `orbit` User Home | Workspace Root |
|---|---|---|
| **Windows** | `C:\Users\Orbit` | `E:\` (separate data disk) |
| **Linux** | `/home/orbit` | `/home/orbit/workspace/<job_path>/` |
| **macOS** | `/Users/orbit` | `/Users/orbit/workspace/<job_path>/` |

Inside the workspace, there's a hidden `.orbit/` scratchpad directory for internal machinery:

```
  workspace/<job_path>/
  ├── <source code checkout>           ← your repo
  ├── .orbit/                          ← internal scratchpad
  │   ├── pypeline.log                 ← orbit CLI execution log
  │   ├── pypeline_env/                ← Python virtualenv
  │   ├── request/                     ← HTTP bridge request/response files
  │   │   ├── request.json             ← outgoing API call spec
  │   │   └── response.json            ← returned result
  │   └── .netrc                       ← Artifactory credentials
  └── <build outputs>                  ← compiled artifacts
```

### Stage Execution Flow

Once the workspace is set up and code is checked out, the build stages execute. Every Orbit build uses standardized stage wrappers from pipeline-common:

```
  ┌──────────────┐
  │   prebuild   │  ← MANDATORY: environment setup, dependency resolution
  └──────┬───────┘
         ▼
  ┌──────────────┐
  │   compile    │  ← Build the code (gradle, msbuild, cmake, etc.)
  └──────┬───────┘
         ▼
  ┌──────────────┐
  │  prepackage  │  ← Prepare artifacts for packaging
  └──────┬───────┘
         ▼
  ┌──────────────┐
  │  packaging   │  ← Assemble final deliverables, BOM, signing
  └──────┬───────┘
         ▼
  ┌──────────────┐
  │  delivery    │  ← Upload to Artifactory, AV scan, notify
  └──────────────┘

  Each stage: ─▶ Posts Radar BuildStep (IN_PROGRESS)
              ─▶ Runs the closure body on the build node
              ─▶ Posts Radar BuildStep (SUCCESS or FAILED)
              ─▶ Catches errors and records them
```

Each stage has a **default timeout of 5 hours** and the entire build has a **hard 24-hour ceiling** (enforced by `node.groovy` — unoverridable).

---

## Layer 3 — Under the Hood (expert implementation details)

### The Decorator Chain — 11 Steps from Entry to User Code

When a Jenkinsfile calls `buildnode('w2k19-vs2022') { ... }`, it triggers a deeply nested chain of wrappers in `pipeline-common`. Each wrapper adds one concern. By the time user code executes, 11 decorators have set up the environment:

```
  buildnode('w2k19-vs2022') {
    // What ACTUALLY happens (pseudocode showing the nesting):

    1. config.init(label)                    // Load Radar build profile
    2. utils.mapLabel(label)                 // Resolve label aliases
    3. getCloudTemplateDetails(label)        // Check K8s vs NPS routing
    4. timeout(24h)                          // Hard time ceiling
    5. steps.node('pypeline') {              // Claim pypeline K8s pod
         container('build-container') {
    6.     pypeline.provisionNode(label)     // NPS: create VM
    7.     agent.CreateNode(name, ip)        // Register node in Jenkins
         }
       }
    8. steps.node(provisionedNodeName) {     // Switch to build node
         git longpaths config               // Fix Windows git paths
         TimestamperBuildWrapper             // Add timestamps to logs
         AnsiColorBuildWrapper              // Support ANSI colors
    9.   pypeline.getVersion() check         // Gate: pypeline version match?
   10.   radar.createNodeRecord()            // Tell Radar about this node
   11.   SCM checkout                        // Pull source code
         body.call()                         // ◀── YOUR CODE RUNS HERE
       }
  }
```

The order matters. Credentials must be available before workspace setup. The node must be provisioned before it can be connected. SCM checkout must happen after the node is registered. Each layer wraps the next using Groovy closures.

### node.groovy — The Provisioning Brain

File: `pipeline-common/vars/node.groovy` (319 lines)

This is the heart of the two-agent dance. Here's how the key decisions are made:

**OS detection by label prefix** (lines 48-71):

```groovy
// Simplified from actual code
if (label.startsWith('w')) {
    osType = 'Windows'
    remoteFS = 'E:\\'
} else if (label.startsWith('osxarm')) {
    osType = 'OSXARM'
    remoteFS = '/Users/orbit'
} else if (label.startsWith('osx')) {
    osType = 'OSX'
    remoteFS = '/Users/orbit'
} else {
    osType = 'Linux'
    remoteFS = '/home/orbit'
}
```

The label prefix determines everything downstream: which provisioning path, which connection mechanism, which remote filesystem root.

**K8s vs NPS routing:**

Before calling NPS, `node.groovy` checks if a Kubernetes pod template matches the requested label. If yes, the build runs in a K8s container (fast, no NPS involved). If no, NPS provisions a VM (slower, but supports any OS).

```groovy
// Conceptual flow
def cloudDetails = utils.getCloudTemplateDetails(label)
if (cloudDetails.isKubernetes) {
    // K8s path — skip NPS entirely
    steps.node(label) { body.call() }
} else {
    // NPS path — provision VM, connect, then run
    steps.node('pypeline') {
        container('build-container') {
            provisionAndConnect(label, osType, ...)
        }
    }
    steps.node(provisionedNodeName) {
        body.call()
    }
}
```

**Inside the provisioned node** (lines 72-133):

After the build node is connected, `node.groovy` runs setup steps before handing off to user code:

1. `git config core.longpaths true` — Windows fix for paths >260 characters
2. Check for `REUSE_LABEL` — if this is a K8s reuse scenario, relabel the pod
3. `TimestamperBuildWrapper` — prepend timestamps to every log line
4. `AnsiColorBuildWrapper` — enable colored terminal output
5. **Pypeline version gate** — if the CLI version on the node doesn't match the expected version, **fail the build immediately.** This prevents stale node images from causing silent failures.
6. `radar.createNodeRecord()` — tell Radar which node this build is using
7. SCM checkout — pull the source code repository onto the node

**The decorator function** (lines 259-318):

The `decorator(Closure body)` function wraps the entire build with Radar lifecycle tracking:

```groovy
def decorator(Closure body) {
    def newRecord = radar()  // Create BuildRecord in Radar
    radar.postBuildMilestone("Build started")
    notify("Build started")
    utils.defineBuildParameters()

    try {
        body.call(newRecord)
        radar.postBuildMilestone("Build passed")
    } catch (e) {
        radar.postBuildMilestone("Build failed")
        throw e
    } finally {
        notify("Build ${currentBuild.result}")
        radar.postBuildResult()
        radar.markBuildComplete()
    }
}
```

### agent.groovy — Jenkins Node Registration

File: `pipeline-common/vars/agent.groovy` (137 lines)

This file handles the low-level Jenkins API calls to register and deregister build nodes. It operates at the Jenkins controller level using `@NonCPS` methods (non-serializable — runs immediately, not checkpointed).

**CreateNode** (lines 74-98):

Creates a Jenkins node object with the correct launcher based on OS:

```groovy
private void CreateNode(def name, def remoteFS, String javaPath, def ip = null) {
    def launcher = new JNLPLauncher()      // Default: JNLP (Windows)
    if (ip) {                               // Linux/Mac: SSH
        launcher = new SSHLauncher(ip, 22, 'orbit_node_ssh')
        launcher.setSshHostKeyVerificationStrategy(
            new NonVerifyingKeyVerificationStrategy()
        )
        launcher.setJavaPath(javaPath)
    }
    def node = new DumbSlave(name, remoteFS, launcher)
    node.setLabelString(name)
    node.setNodeDescription('Dynamic node provisioned via NPS.')
    node.setNumExecutors(1)
    node.setMode(Node.Mode.NORMAL)
    node.setRetentionStrategy(new RetentionStrategy.Always())
    Jenkins.instance.addNode(node)
    Jenkins.instance.save()
}
```

Key detail: Windows nodes use `JNLPLauncher` (no IP address needed — the node connects back to Jenkins). Linux/Mac nodes use `SSHLauncher` (Jenkins initiates the connection TO the node).

**GetJnlpSecretForNode** (lines 110-117):

For Windows nodes, Jenkins generates a unique JNLP secret that the node must present when connecting back. This secret is retrieved after `CreateNode` and passed to `pypeline.connectNode()`.

**RemoveNode** (lines 129-136):

Called during teardown — removes the node object from Jenkins, disconnecting the agent.

### pypeline.groovy — The CLI Bridge

File: `pipeline-common/vars/pypeline.groovy` (489 lines)

This is the bridge between Jenkins (Groovy) and the orbit-pypeline Python CLI. Every orbit CLI call goes through this file.

**provisionNode** (line 123):

Wraps `orbit nps provision-node`. Injects credentials (CDA username/password, Radar auth, SSH public key) and build metadata into the CLI call:

```groovy
def provisionNode(label, osType, machineAttributes) {
    def result = executeOnJenkinsServer(
        "orbit nps provision-node " +
        "--label ${label} " +
        "--os-type ${osType} " +
        "--orbit-node-public-ssh '${env.ORBIT_NODE_PUBLIC_SSH}'",
        [
            "CDA_USERNAME=${env.CDA_USERNAME}",
            "CDA_PASSWORD=${env.CDA_PASSWORD}",
            "ORBIT_RADAR_AUTH_TOKEN=${env.RADAR_TOKEN}",
            // ... more env vars
        ]
    )
    return readJSON(text: result)  // Returns {JobGuid, IpAddress, NodeName}
}
```

Returns a JSON object with the provisioned node's `JobGuid` (for lease tracking), `IpAddress` (for connection), and `NodeName` (for Jenkins registration).

**connectNode** (line 175):

For Windows nodes only. Wraps `orbit nps connect-node` — sends the JNLP secret to the Windows VM's `:9092` HTTP listener:

```groovy
def connectNode(name, ip) {
    def secret = agent.GetJnlpSecretForNode(name)
    executeOnJenkinsServer(
        "orbit nps connect-node " +
        "--name ${name} " +
        "--ip ${ip} " +
        "--jnlp-secret ${secret}"
    )
}
```

Under the hood, the Python CLI POSTs to `http://<ip>:9092/v1.0/execute` with a command that:
1. Downloads the Jenkins agent JAR from the master
2. Runs `java -jar agent.jar -jnlpUrl <master>/computer/<name>/slave-agent.jnlp -secret <secret>`
3. The agent connects back to the master on port 50000

**releaseNode** (line 195):

Wraps `orbit nps release-node` — tells NPS to reclaim the VM. Runs on the Jenkins server (not the node, since the node is about to be destroyed):

```groovy
def releaseNode(jobGuid) {
    executeOnJenkinsServer(
        "orbit nps release-node --job-guid ${jobGuid}"
    )
}
```

**The two execution lanes** (lines 263 and 300):

`executeOnJenkinsServer(command, environment, workingDirectory, stdin)` — line 263:
- Runs in the **pypeline K8s container**
- Sets up proxy environment, netrc for Artifactory
- Calls `jenkins_server.execute_command()` (a helper that runs shell commands)
- Throws `RuntimeException` on non-zero exit code
- Used for: Radar API calls, NPS provisioning, credential setup

`executeOnNode(command, returnType)` — line 300:
- Runs on the **build node**
- Creates the `.orbit/` scratchpad directory
- Writes `.netrc` for Artifactory authentication
- Calls `sh` (Linux/Mac) or `bat` (Windows) with the orbit CLI wrapper
- Used for: compilation, signing, AV scanning, artifact upload

**signing** (line 378):

The `signing()` method wraps `orbit signing sign-file`. Notable complexity: Windows has an 8191-character command-line limit. When signing hundreds of files, `splitCommand()` breaks the command into multiple invocations that each stay under the limit.

### orbit-pypeline — The Python CLI

The `orbit-pypeline` package is a Python CLI installed on every build node and every pypeline pod. It's the universal tool for interacting with Orbit services from build-time.

**Entry point:** `orbit_pypeline/__main__.py` → `main.main()` → argparse dispatches to 6 subcommands:

| Subcommand | Purpose | Key Sub-subcommands |
|---|---|---|
| `nps` | Node Provisioning Service | `provision-node`, `connect-node`, `release-node`, `create-pod`, `destroy-pod` |
| `radar` | Radar API operations | `create-build-step`, `post-milestone`, `create-node-record`, `post-bom`, `post-test-result` |
| `signing` | Code signing | `sign-file` (delegates to fs_client modules per platform) |
| `avscan` | Antivirus scanning | `scan-location`, `scan-workspace`, `scan-build` |
| `http` | HTTP bridge | `execute` (JSON-spec-driven HTTP calls with auth injection) |
| `version` | Version reporting | Prints installed pypeline version |

**NPS subcommand internals:**

`lib/nps/provision_node.py`:
1. `create_pod()` — POSTs to CDA API (`CDAAPI/createPod`) with PBJ (Pod Build JSON)
2. `wait_for_node()` — Polls `getJobStatus` until the VM is ready (or timeout)
3. `get_node_info()` — Parses the double-JSON-encoded PBJ response to extract IP, hostname, OS details
4. Returns JSON to stdout → consumed by `pypeline.groovy`

`lib/nps/connect_node.py`:
```
POST http://<ip>:9092/v1.0/execute
Body: connect-agent-to-jenkins.cmd <jenkins_url> <node_name> <jnlp_secret>
```

This HTTP listener on port 9092 is a **pre-installed Windows service** on every Orbit Windows build VM. It accepts arbitrary command execution — no authentication. This is safe because build VMs are ephemeral, short-lived, and on an internal network.

`lib/nps/helpers.py` — `release_node()`:
```
GET CDAAPI/freeLease?jobGuid=<guid>
```
Notifies CDA that the VM lease is no longer needed. CDA either destroys the VM or returns it to the HotSpare pool.

**HTTP bridge** (`lib/http/helpers.py`):

A clever indirection layer. Instead of embedding HTTP client logic in Groovy (which has poor HTTP support), builds write a JSON request specification to `.orbit/request/request.json`:

```json
{
  "method": "POST",
  "url": "https://radar.orbit.corp.entsec.com/api/Build/CreateBuildStep",
  "headers": {"Content-Type": "application/json"},
  "body": {"name": "compile", "status": "IN_PROGRESS"}
}
```

Then call `orbit http execute`. The CLI reads the spec, injects the appropriate auth token (Bearer for Radar, Basic for Artifactory), makes the HTTP call, and writes the response to `.orbit/request/response.json`. The Groovy pipeline reads the response. This pattern bridges Groovy's limited HTTP capabilities with Python's robust `requests` library.

### orbit-pypeline: Master-Side vs Node-Side Python Code Paths

The Python CLI doesn't know which machine it's on — it simply executes wherever it's called. The routing lives entirely in Groovy (`executeOnJenkinsServer` vs `executeOnNode`). But we can trace exactly which Python modules fire on each side:

**Pypeline pod (master side) — called by `executeOnJenkinsServer`:**

| orbit command | Python module | What it does |
|---|---|---|
| `orbit nps provision-node` | `lib/nps/provision_node.py` | POSTs createPod to CDA, polls getJobStatus, returns IP/hostname JSON |
| `orbit nps connect-node` | `lib/nps/connect_node.py` | POSTs bootstrap cmd to `:9092` on Windows VM |
| `orbit nps release-node` | `lib/nps/release_node.py` | GETs `freeLease?jobGuid=` to CDA |
| `orbit radar *` | `lib/radar/build/`, `lib/radar/bom/`, ... | Creates/updates Radar build records, BOMs, milestones |
| `orbit http <req> <resp>` | `lib/http/helpers.py` | Executes a JSON-spec HTTP call with auth injection |

**Build node (node side) — called by `executeOnNode`:**

| orbit command | Python module | What it does |
|---|---|---|
| `orbit signing sign-file` | `lib/signing/signers/sign_file.py` | Routes to cloud or on-prem signer; applies bsdiff4 patch |
| `orbit avscan scan-workspace` | `lib/avscan/scanners/scan_workspace.py` | Downloads DAT, runs scanner, uploads log, reports to Radar |
| `orbit avscan scan-build` | `lib/avscan/scanners/scan_build.py` | Targeted scan on build artifacts only |

**The env var gates — what must be set for Python to run at all:**

```python
# Gate 1: ORBIT_PYPELINE_VERSION (shell wrapper, before Python starts)
# orbit (bash) / orbit.cmd (Windows):
if [ -z "$ORBIT_PYPELINE_VERSION" ]; then
    echo "ORBIT_PYPELINE_VERSION is not set"; exit 1
fi
# Missing → the entire CLI exits before Python even imports.
# Set by Jenkins via the Radar environment config (build-time injection).

# Gate 2: WORKSPACE (orbit_pypeline/main.py, inside Python)
orbit_folder = os.path.join(os.getenv('WORKSPACE', temp_folder), '.orbit')
# If WORKSPACE is unset, logs fall to /tmp (Linux) or C:\Windows\TEMP (Windows).
# On the pypeline pod: WORKSPACE = /home/orbit/workspace/<job>
# On the build node:   WORKSPACE = /home/orbit/workspace/<job> (same structure)

# Gate 3: -E / --environment (every subcommand except version and http)
if 'environment' in args:
    if args.environment == 'prd':
        args.environment = 'prod'   # normalise alias
    env.setenv(args.environment)    # sets global that all Radar/CDA calls use
# Missing -E on a radar/nps/signing command → argparse error before any network call.
# The Groovy wrapper always injects this from env.ORBIT_ENV.
```

**The Python dispatch chain (how a call like `orbit nps provision-node` becomes executing Python):**

```
shell: orbit nps provision-node -E prod --label debian11-x64 --os linux ...
          │
          ▼
orbit (bash wrapper): sets VENV, runs python -m orbit_pypeline nps provision-node ...
          │
          ▼
orbit_pypeline/__init__.py: temp_folder detect + os.environ['NETRC'] = ''
          │
          ▼
orbit_pypeline/main.py — main():
  parser.parse_args()
  → args.environment = 'prod'; env.setenv('prod'); del args.environment
  → func = args.func           (set by nps.add_parser → parser.set_defaults(func=main))
  → func(vars(args))           (payload dict: {label, os, ...})
          │
          ▼
orbit_pypeline/lib/nps/provision_node.py — main(payload):
  get_payload(payload)         → builds CDA createPod dict
  create_pod(cda_payload)      → POST CDAAPI/createPod → returns JobGuid
  wait_for_node(job_guid)      → polls getJobStatus every CDA_POLLING_WAIT sec
  get_node_info(status)        → parses double-JSON-encoded PBJ
  print(json.dumps({JobGuid, IpAddress, NodeName}))  → stdout → Groovy readJSON()
```

**Why the CLI prints to stdout:** `executeOnJenkinsServer` captures stdout as a string, then `pypeline.groovy` calls `readJSON(text: result)`. The CLI must never print anything else to stdout (only stderr/log file) or JSON parsing breaks.

### The Windows :9092 HTTP Executor — A Closer Look

The `:9092` listener deserves special attention because it's one of the more surprising pieces of the architecture.

Every Orbit Windows build VM image comes with a pre-installed HTTP server listening on port 9092. This server has a single endpoint: `POST /v1.0/execute`, which accepts a command string in the request body and executes it on the VM.

The connection flow for Windows:
1. NPS provisions the VM → VM boots → `:9092` listener starts automatically
2. Pypeline pod calls `agent.CreateNode(name, remoteFS, javaPath)` — no IP passed, so Jenkins creates a JNLP launcher (node must connect BACK to Jenkins, not the other way)
3. Pypeline pod retrieves the JNLP secret: `agent.GetJnlpSecretForNode(name)`
4. Pypeline pod POSTs to `http://<vm_ip>:9092/v1.0/execute` with the command:
   ```
   connect-agent-to-jenkins.cmd https://jenkins.orbit.corp.entsec.com <name> <secret>
   ```
5. The command downloads the Jenkins agent JAR and launches it with the JNLP secret
6. The agent connects outbound to Jenkins master on port 50000

Why this design? Windows VMs don't have SSH by default (unlike Linux). Rather than installing and configuring OpenSSH on every Windows image, Orbit uses a simpler approach: a lightweight HTTP listener that can receive bootstrap commands. Once the Jenkins agent connects via JNLP, all subsequent communication goes through Jenkins' own agent protocol — the `:9092` listener is only used for the initial bootstrap.

### The `orbit` User

Every build node has a standardized user named `orbit` (case varies by OS convention):

| OS | Username | Home Directory | Why It Matters |
|---|---|---|---|
| Windows | `Orbit` | `C:\Users\Orbit` | All build processes run as this user. Has admin rights for tool installation. |
| Linux | `orbit` | `/home/orbit` | Non-root user with sudo. SSH key authorized for `orbit_node_ssh` credential. |
| macOS | `orbit` | `/Users/orbit` | Same as Linux. Keychain access configured for code signing certificates. |

The `orbit` user is created during VM image baking (by Packer + Ansible). It ensures every build runs with the same identity and permissions regardless of the underlying platform. Jenkins agent processes, workspace directories, and tool installations all belong to this user.

### Node Teardown and KeepFailedNode

When a build completes (success or failure), the teardown sequence runs:

```
  BUILD COMPLETES
       │
       ▼
  Is currentBuild.result == FAILURE?
       │
       ├── NO ──▶ Normal teardown
       │          • pypeline.releaseNode(jobGuid)
       │          • agent.RemoveNode(name)
       │          • NPS destroys or recycles the VM
       │
       └── YES ─▶ Check KeepFailedNode
                  │
                  ├── env.KeepFailedNode != "true"
                  │   └──▶ Normal teardown (same as success)
                  │
                  └── env.KeepFailedNode == "true"
                      │
                      ▼
                  Check product permission:
                  radar.getProductByShortName()
                  .CanKeepNodeOnFailure == true?
                      │
                      ├── NO ──▶ Normal teardown + warning log
                      │
                      └── YES ─▶ Node preserved!
                                • Agent labels stripped (prevents reuse)
                                • VM stays alive for debugging
                                • DevOps can SSH in to investigate
                                • Manual cleanup required later
```

`KeepFailedNode` requires BOTH conditions:
1. `env.KeepFailedNode == "true"` — set in the Jenkinsfile or as a build parameter
2. The product's `CanKeepNodeOnFailure` flag is enabled in Radar

This double-gate prevents build nodes from accumulating (each one costs money on the cloud provider). When kept, the node's labels are stripped so it can't accidentally receive another build — but the VM stays running for manual investigation.

**Lease leak risk:** If teardown fails (network issue, NPS outage, Jenkins crash), the VM lease might not be released. NPS has a hard 24-hour ceiling on all leases (enforced in `node.groovy`), so leaked nodes are eventually reclaimed. But during those 24 hours, the cloud provider bills for the idle VM.

### Known Failure Modes

| Failure | Root Cause | What Happens | Fix |
|---|---|---|---|
| "pypeline version mismatch" | Node image has old orbit-pypeline | Build fails immediately at step 9 of decorator chain | Re-bake the node image with updated pypeline |
| `:9092 connection refused` | Windows VM booted but listener not started yet | `connectNode()` fails, build aborts | Usually transient — retry. Persistent = broken image. |
| "Node did not come online" | JNLP connection blocked by firewall or port 50000 not open | Timeout waiting for agent | Check network routes between build node and Jenkins master |
| SSH auth failure | `orbit_node_ssh` credential rotated but node image has old key | Linux/Mac builds fail at connection | Update SSH public key in node images and re-bake |
| "No cloud template found" | Requested label has no K8s template AND no NPS mapping | Build can't provision any node | Add the label to NPS or create a K8s pod template |
| Build exceeds 24h | Long-running compilation or stuck test | node.groovy hard timeout kills the build | Split into smaller stages, fix stuck tests |
| Lease not released | NPS unreachable during teardown | VM runs until 24h ceiling, wastes money | NPS 24h hard ceiling is the safety net. Manual release possible via CDA API. |
| Workspace disk full | Build artifacts exceed disk capacity | `sh`/`bat` commands fail with "no space left" | Use larger disk template or clean up during stages |

### Design Decisions and Trade-offs

**Why two agents instead of one?**

Alternative: Run everything (orchestration + build) on the build node directly. This is how most CI systems work (GitHub Actions, GitLab CI runners).

Orbit chose two agents because:
- **Credential isolation.** Infrastructure credentials (Radar, NPS, Artifactory tokens) never touch build nodes. Only build-specific credentials are injected.
- **Orchestration reliability.** The pypeline pod runs on K8s with auto-restart. Build nodes are one-off VMs that can crash, lose network, or run out of disk. By keeping orchestration on K8s, pipeline logic survives node failures.
- **Version independence.** Pypeline pod and build node can run different versions of orbit-pypeline. This allows gradual rollouts without re-baking every node image simultaneously.

Trade-off: Added complexity. Developers must understand two execution contexts, and debugging requires checking logs on both the pypeline pod and the build node.

**Why `:9092` HTTP listener instead of SSH on Windows?**

Alternative: Install OpenSSH on Windows VMs, use SSH everywhere.

Orbit chose the HTTP listener because:
- Historical: when Orbit was created, OpenSSH on Windows was immature
- Simpler image baking: no SSH key management, no sshd configuration
- The listener only serves one purpose (bootstrap the Jenkins agent), then is never used again

Trade-off: The `:9092` endpoint has no authentication. This is acceptable because build VMs are ephemeral, on an internal network, and destroyed after each build. But it does mean any host on the same network could theoretically send commands to a running build VM.

**Why 24-hour hard ceiling?**

Alternative: Let builds run as long as needed, or let teams configure their own timeouts.

Orbit chose a hard ceiling because:
- Prevents leaked VMs from running forever (cloud cost protection)
- Forces teams to design builds that complete in reasonable time
- Per-stage timeout (5 hours) catches individual stuck stages, while the overall ceiling catches cascading delays

Trade-off: Legitimate builds that need >24 hours (rare, but they exist) cannot run on Orbit without restructuring into smaller pieces.

---

## Quick Reference

### The Build in 30 Seconds

```
  Developer pushes code
       │
       ▼
  GHE webhook → Jenkins master → parses Jenkinsfile
       │
       ▼
  Pypeline pod starts on K8s (Agent 1)
       │
       ▼
  NPS provisions build node VM (Agent 2)
       │
       ▼
  Two agents connect (SSH or HTTP+JNLP)
       │
       ▼
  11-step decorator chain sets up environment
       │
       ▼
  Stages run on build node: prebuild → compile → packaging → delivery
       │                                    │
       │                        Radar BuildSteps posted per stage
       │                        Artifacts uploaded to Artifactory
       │                        Code signed, AV scanned
       ▼
  Build completes → node destroyed → BuildRecord finalized in Radar
```

### Key Files

| File | Purpose |
|---|---|
| `pipeline-common/vars/node.groovy` | Provisioning brain — OS routing, decorator chain, KeepFailedNode |
| `pipeline-common/vars/pypeline.groovy` | CLI bridge — executeOnJenkinsServer, executeOnNode, provisionNode/connectNode/releaseNode |
| `pipeline-common/vars/agent.groovy` | Jenkins node CRUD — CreateNode (SSH/JNLP), RemoveNode, GetJnlpSecretForNode |
| `pipeline-common/vars/buildnode.groovy` | Deprecated wrapper — just calls `node()` |
| `pipeline-common/vars/stage.groovy` | Stage wrapper — posts Radar BuildSteps, enforces per-stage timeout |
| `orbit-pypeline/__main__.py` | CLI entry point → argparse → 6 subcommands |
| `orbit-pypeline/lib/nps/` | NPS subcommand: provision_node, connect_node, release_node |
| `orbit-pypeline/lib/http/helpers.py` | HTTP bridge — JSON-spec-driven REST calls with auth injection |

### Glossary (terms introduced in this ticket)

| Term | Meaning |
|---|---|
| **Pypeline pod** | The lightweight K8s agent (Agent 1) that orchestrates a build without executing user code |
| **Build node** | The OS-specific VM/container (Agent 2) where code actually compiles |
| **Two-agent dance** | The pattern of using two separate Jenkins agents per build — one for orchestration, one for execution |
| **`:9092` listener** | Pre-installed HTTP server on Windows build VMs for bootstrap command execution |
| **JNLP** | Java Network Launch Protocol — how Windows agents connect back to Jenkins master |
| **`orbit_node_ssh`** | Jenkins SSH credential used to connect to Linux/macOS build nodes |
| **`executeOnJenkinsServer`** | Pypeline.groovy method — runs on the pypeline pod (K8s) |
| **`executeOnNode`** | Pypeline.groovy method — runs on the build node (VM) |
| **HTTP bridge** | JSON-file-based pattern for making REST calls from builds via orbit-pypeline |
| **Decorator chain** | The 11-step nested wrapper pattern from `buildnode()` entry to user code execution |
| **KeepFailedNode** | Feature to preserve failed build nodes for debugging (requires Radar product permission) |
| **PBJ** | Pod Build JSON — the request payload describing what VM/container to provision |

---

*Next: [05 — Networking](05-networking.md) — How traffic flows through the Orbit platform, from DNS to reverse proxy to build nodes.*
