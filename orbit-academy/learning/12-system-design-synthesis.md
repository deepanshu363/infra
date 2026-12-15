# Ticket 12: System Design Synthesis — The Complete Picture

> **Prerequisites**: All previous tickets (0–11). This is the capstone — it assumes you've read everything else.

---

## Layer 1 — Orbit in One Page

### The One-Sentence Version

Orbit is an internal CI/CD platform that gives each product team their own Jenkins instance, provisions temporary build machines on demand, and tracks every build from source code to signed artifact through a central web application called Radar.

### The Analogy: An Industrial Park

Imagine a massive industrial park that manufactures software:

- **The reception desk** (orbit-reverse-proxy) greets visitors and directs them to the right building
- **The central office** (Radar) tracks every order, every shipment, every worker, and every key
- **Individual factories** (Jenkins instances) — each product team has their own factory with their own assembly lines
- **A temp agency** (NPS + K8s) that supplies workers (build nodes) for exactly one shift, then they leave
- **A shared operations manual** (pipeline-common) that every factory follows — same safety procedures, same quality checks, same shipping process
- **A construction company** (orbit-provisioner) that builds new factories when a new team moves in
- **A maintenance crew** (orbit-delivery via Ansible) that keeps the central office and reception desk running
- **A key vault** (AWS Secrets Manager via Radar) where each team stores their passwords and certificates

The park has three separate campuses (dev, QA, prod) that don't talk to each other. If you break something in dev, QA and prod keep running.

### For a Job Interview

> "Orbit is a multi-tenant Jenkins-based CI/CD platform serving 100+ product teams. Each team gets an isolated Jenkins controller VM provisioned automatically in GCP. Builds execute on ephemeral compute — either Kubernetes pods for Linux/ARM workloads (seconds to start) or NPS-provisioned VMs for Windows/macOS (minutes). A shared Groovy library standardizes build, signing, scanning, and artifact delivery across all teams. Radar, an ASP.NET Core application, serves as the system of record for products, builds, credentials, and infrastructure state. The platform deploys itself using Ansible to 6 GCP VMs running Docker containers managed by systemd."

---

## Layer 2 — The Complete Architecture

### Master Architecture Diagram

```mermaid
flowchart TB
    subgraph External["External Systems"]
        GHE["GitHub Enterprise<br/>(github.trellix.com)"]
        AF["Artifactory<br/>(artifact storage)"]
        CDA["CDA<br/>(deployment API)"]
        AWS_SM["AWS Secrets Manager<br/>(credential vault)"]
        SIGN["Signing Service<br/>(code signing)"]
        AV["AVScan<br/>(antivirus)"]
        OKTA["Okta SSO"]
        MSSQL["SQL Server<br/>(Radar DB)"]
    end

    subgraph ControlPlane["Control Plane (6 GCP VMs)"]
        subgraph RadarServer["Radar Server (per env)"]
            RB["radar-backend<br/>(ASP.NET Core)"]
            RC["radar-client<br/>(React UI)"]
            OP["orbit-provisioner<br/>(C# .NET 8)"]
            RMQ["RabbitMQ<br/>(message broker)"]
            RP["radar-proxy<br/>(nginx)"]
        end
        subgraph ProxyServer["Proxy Server (per env)"]
            ORP["orbit-reverse-proxy<br/>(OpenResty + Lua)"]
            MC["memcached<br/>(routing cache)"]
        end
    end

    subgraph JenkinsMasters["Jenkins Masters (GCP VMs, one per product)"]
        JM1["Product A Jenkins"]
        JM2["Product B Jenkins"]
        JM3["Product C Jenkins"]
        JMN["...100+ more"]
    end

    subgraph K8s["K8s Clusters (hybrid vSphere + AWS)"]
        PP["pypeline pods<br/>(orchestrators)"]
        BP["build pods<br/>(Linux/ARM containers)"]
    end

    subgraph NPS_Fleet["NPS Build Nodes (ephemeral VMs)"]
        WN["Windows VMs"]
        MN["macOS VMs"]
        LN["Linux VMs"]
    end

    subgraph SharedCode["Shared Code (FSSCM-mounted)"]
        PC["pipeline-common<br/>(54 Groovy steps)"]
    end

    %% User traffic
    USER["User Browser"] --> ORP
    ORP --> MC
    ORP -->|"/product/<team>/"| JM1
    ORP -->|"/product/<team>/"| JM2
    USER --> RP
    RP -->|"/api/"| RB
    RP -->|"/"| RC

    %% Jenkins ↔ Radar
    JM1 & JM2 & JM3 -->|"REST (JWT)"| RB

    %% Provisioning
    RB -->|"AMQP"| RMQ
    RMQ -->|"async"| OP
    OP -->|"GCP API"| JM1

    %% Build node provisioning
    JM1 --> PP
    PP -->|"K8s label match"| BP
    PP -->|"NPS (no K8s match)"| WN
    PP -->|"NPS"| MN

    %% External integrations
    JM1 --> GHE
    JM1 --> AF
    RB --> AWS_SM
    RB --> MSSQL
    PP --> SIGN
    PP --> AV
    RB --> OKTA
    BP --> AF
    WN --> AF
    RB -->|"milestone notify"| CDA

    %% Shared library
    PC -.->|"FSSCM mount"| JM1
    PC -.->|"FSSCM mount"| JM2
    PC -.->|"FSSCM mount"| JM3
```

### All Communication Paths

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                        INTER-SERVICE COMMUNICATION MAP                      │
├────────────────────┬──────────────┬───────────┬──────────┬─────────────────┤
│ Source             │ Destination  │ Protocol  │ Sync?    │ Auth            │
├────────────────────┼──────────────┼───────────┼──────────┼─────────────────┤
│ Jenkins controller │ radar-backend│ REST/HTTPS│ sync     │ JWT             │
│ Jenkins controller │ GHE          │ git/SSH   │ sync     │ SSH key         │
│ Jenkins controller │ Artifactory  │ HTTPS     │ sync     │ basic auth      │
│ Jenkins controller │ build node   │ SSH/HTTP  │ sync     │ SSH key / JNLP  │
│ Jenkins controller │ ePortal/CDA  │ REST      │ sync poll│ basic auth      │
│ pipeline-common    │ orbit-pypeline│ file bridge│ sync    │ env vars        │
│ orbit-pypeline     │ radar-backend│ REST      │ sync     │ JWT             │
│ orbit-pypeline     │ ePortal/CDA  │ REST      │ sync poll│ basic auth      │
│ orbit-pypeline     │ Signing svc  │ REST      │ sync     │ LDAP/token      │
│ orbit-pypeline     │ AVScan       │ REST      │ sync     │ env vars        │
│ radar-backend      │ MSSQL        │ TDS/1433  │ sync     │ SQL login       │
│ radar-backend      │ AWS SM       │ SDK/HTTPS │ sync     │ IAM role        │
│ radar-backend      │ RabbitMQ     │ AMQP/5672 │ ASYNC    │ basic auth      │
│ orbit-provisioner  │ RabbitMQ     │ AMQP/5672 │ ASYNC    │ basic auth      │
│ orbit-provisioner  │ radar-backend│ REST      │ sync     │ JWT             │
│ orbit-provisioner  │ GCP Compute  │ gRPC      │ sync     │ SA key          │
│ orbit-provisioner  │ Jenkins VM   │ SSH       │ sync     │ SSH key         │
│ radar-client       │ radar-backend│ REST      │ sync     │ JWT (cookie)    │
│ CDA (downstream)   │ radar-backend│ REST poll │ sync     │ service token   │
│ Validation suite   │ radar-backend│ REST      │ sync     │ service token   │
├────────────────────┴──────────────┴───────────┴──────────┴─────────────────┤
│ Only ONE async hop exists: radar-backend → RabbitMQ → orbit-provisioner    │
│ Everything else is synchronous request-response                            │
└─────────────────────────────────────────────────────────────────────────────┘
```

### Infrastructure Layer Stack

```
Layer 7 ─ Application     Radar UI │ Jenkins UI │ Artifactory UI
                          ─────────┼────────────┼──────────────
Layer 6 ─ API             Radar REST API │ Jenkins API │ GHE API
                          ───────────────┼─────────────┼─────────
Layer 5 ─ Reverse Proxy   orbit-reverse-proxy (Lua+memcached) │ radar-proxy (nginx)
                          ──────────────────────────────────────┼──────────────
Layer 4 ─ Containers      Docker on systemd (control plane) │ K8s pods (build agents)
                          ──────────────────────────────────┼────────────────────
Layer 3 ─ Compute         6 GCP VMs (control) │ N Jenkins VMs │ K8s workers │ NPS VMs
                          ─────────────────────┼───────────────┼─────────────┼──────
Layer 2 ─ IaC             Ansible (deploy) │ Terraform (K8s) │ Packer (images) │ JCasC
                          ─────────────────┼──────────────────┼─────────────────┼─────
Layer 1 ─ Cloud           GCP (primary) │ AWS (ARM + secrets + signing) │ vSphere (K8s masters)
                          ──────────────┼──────────────────────────────────┼──────────────────
Layer 0 ─ Network         Corp DNS │ VLAN3700 │ 10.17.182-183.0/24 │ VPN (AWS↔on-prem)
```

---

## Layer 3 — System Design Analysis

### End-to-End Scenario 1: "New Product Team Onboards to Orbit"

What happens when a new product team wants to use Orbit for CI/CD:

```
1. RADAR UI                 Team admin creates Product in Radar
                            → Product, Component, ComponentConfig entities created in MSSQL
                            → Product ID assigned (e.g., 365)

2. RADAR → RabbitMQ         Admin clicks "Provision Jenkins Server"
                            → Radar POSTs MachineProvisionRequest to 'provision' queue

3. ORBIT-PROVISIONER        Consumes message from RabbitMQ
                            → Fetches GCE Instance Template "jenkins-master-4.19.0"
                            → google.cloud.compute.v1.InstancesClient.Insert()
                            → 10-min timeout waiting for GCP

4. GCP COMPUTE              VM created from golden image (Packer-baked)
                            → CentOS + JDK + Jenkins WAR + plugins + JCasC templates
                            → VM gets private IP (e.g., 10.17.182.42)

5. ORBIT-PROVISIONER        SSH into new VM
                            → Uploads payload.json (credentials bundle)
                            → Executes /home/orbit/configure.py

6. CONFIGURE.PY             On the new Jenkins VM:
                            → Queries Radar API for product config
                            → Renders JCasC YAML (auth, K8s clouds, shared library)
                            → Creates folder structure for product
                            → Registers GitHub webhooks
                            → Mounts pipeline-common via FSSCM

7. ORBIT-PROVISIONER        Reports success to Radar
                            → POST /Provisioning/Success {IP, Status=Ready}

8. RADAR                    Updates JenkinsServer entity
                            → Maps Product → Jenkins IP
                            → Now when users browse to jenkins.orbit.corp.entsec.com/product/<team>/
                              the reverse proxy routes to 10.17.182.42

9. REVERSE PROXY            product→IP mapping cached in memcached (4-hour TTL)
                            → Team can now access their Jenkins instance

10. TEAM SETUP              Team creates BuildSystemJob entries in Radar
                            → Points to their GitHub repo + Jenkinsfile path
                            → Adds credentials to their Vault (BYOC)
                            → First push triggers first build
```

**Total time:** ~15-20 minutes (dominated by GCP VM creation + configure.py)

### End-to-End Scenario 2: "Developer Pushes Code → Signed Artifact Delivered"

Every system touched, every API call, every handoff:

```
PHASE 1: TRIGGER (seconds)
─────────────────────────────
Developer pushes to github.trellix.com
  → GHE fires webhook to Jenkins master
  → Jenkins matches branch filter → starts pipeline
  → Reads Jenkinsfile from repo

PHASE 2: SETUP (seconds)
─────────────────────────────
Jenkinsfile: env.BUILDVERSION = "X.Y.Z.BUILD_NUMBER"
  → buildProfile = new org.mcafee.orbitbuild()
  → buildnode('rhel81_latest') {  ← label triggers node.groovy

node.groovy decision:
  → utils.getCloudTemplateDetails('rhel81_latest')
  → Found in K8s cloud → schedule K8s pod (skip NPS entirely)
  → Pod scheduled: init-container copies pypeline tools
  → build-container starts (sleep 9999999)
  → jnlp sidecar connects to Jenkins master

PHASE 3: BUILD RECORDING (seconds)
─────────────────────────────
radar.groovy:
  → POST /v1/api/Build/BuildRecord  → BuildRecordID assigned
  → POST /v1/api/bom/Bom           → BOM envelope created
  → POST /v1/api/Build/BuildMilestone "Build started"
  → POST /v1/api/Build/Node         → node info recorded

config.groovy:
  → GET /v1/api/BuildConfiguration/GetValues
  → Injects 14+ env vars (RADAR_TOKEN, BUILD_VERSION, etc.)
  → Static JVM cache — subsequent calls hit memory, not Radar

PHASE 4: SOURCE CHECKOUT (seconds)
─────────────────────────────
git.groovy:
  → checkout scm (via SSH key ghe_trellix_ssh)
  → buildProfile.addGIT(url, branch, commit)
  → POST /v1/api/bom/CodeExport (SCM metadata to BOM)

PHASE 5: COMPILE (minutes)
─────────────────────────────
Team's Jenkinsfile stages:
  → gradle/maven/msbuild/cmake (wrapped by pipeline-common steps)
  → buildKPIs may run Bullseye + QwietAI in parallel
  → Compile output → workspace

PHASE 6: PACKAGING (minutes)
─────────────────────────────
artifacts.groovy:
  → buildProfile.stashForUpload(path, name)
  → Files staged for Artifactory upload

PHASE 7: SIGNING (minutes)
─────────────────────────────
signing.groovy:
  → orbit signing sign-file --type <platform>
  → Calls AWS-hosted signing service
  → Per-platform cert resolution (SHA2/Mac/Linux kernel)
  → POST /v1/api/Build/CodeSign (recorded in Radar)

PHASE 8: AV SCAN (minutes)
─────────────────────────────
antivirus.groovy:
  → orbit avscan submit --file <artifact>
  → AWS-hosted scan → exit code 0=clean, 42=infected (kills JVM)
  → POST /v1/api/Build/AvScan (recorded in Radar)

PHASE 9: DELIVERY (minutes)
─────────────────────────────
artifacts.groovy:
  → buildProfile.uploadToArtifactory()
  → exponentialRetry(5) for resilience
  → buildProfile.publishBuildInfo() → POST build metadata to Artifactory

radar.groovy:
  → POST /v1/api/Build/BuildMilestone "Build passed" (state=20)
  → POST /v1/api/Build/Artifact (artifact URLs in Radar)

PHASE 10: MILESTONE ADVANCEMENT (varies)
─────────────────────────────
radar.groovy:
  → POST /v1/api/Build/BuildMilestone "RTQA" (state=100)
  → CDA polls Radar, detects new RTQA build
  → CDA pulls artifacts from Artifactory → downstream deployment

PHASE 11: CLEANUP (seconds)
─────────────────────────────
node.groovy:
  → K8s pod deleted (or NPS lease released + VM destroyed)
  → Workspace cleaned
  → Jenkins marks build complete
```

### End-to-End Scenario 3: "Platform Team Deploys New Orbit Version"

```
1. PREPARATION
   → Update version numbers in orbit-delivery group_vars (e.g., radar-backend: 4.41.0.1)
   → Merge to main branch
   → New Docker images already built and pushed to Artifactory by their respective CI pipelines

2. TRIGGER
   → Trigger orbit-delivery Jenkins pipeline
   → Parameter: --limit qa (deploy to QA first)

3. ANSIBLE EXECUTION (Play 1: all hosts)
   → system role: set hostname
   → docker role: install Docker, docker login to Artifactory, create orbit_network
   → ssl role: copy TLS certs

4. ANSIBLE EXECUTION (Play 2: radar servers)
   → agent role: install GCP Ops Agent
   → Pull new Docker images from Artifactory
   → provisioner role: start provisioner + RabbitMQ (ensure-rabbitmq.sh gates startup)
   → radar role: start backend + client, run DB migration (EF Core efbundle)
   → radar-proxy role: start nginx

5. ANSIBLE EXECUTION (Play 3: proxy servers)
   → agent role: install GCP Ops Agent
   → Pull new Docker images
   → orbit-proxy role: start reverse-proxy + memcached

6. ANSIBLE EXECUTION (Play 4: all hosts)
   → cleanup role: docker system prune (removes ALL old images — no rollback!)

7. VALIDATION
   → Manual smoke test on QA
   → If QA passes → re-run pipeline with --limit prod
   → PROD deployment requires explicit human approval (QA/PROD write policy)

8. NO ROLLBACK
   → If bad: change version numbers back → re-run pipeline
   → Old images are pruned, so re-pull from Artifactory is required
```

### End-to-End Scenario 4: "Build Node Runs Out of Disk Mid-Build"

Error handling and recovery — what happens when things break:

```
1. SYMPTOM
   → Build step fails with "No space left on device"
   → Groovy stack trace captured by pipeline-common's error handler

2. ERROR PROPAGATION
   stage.groovy error mode determines behavior:
   → ABORT: entire pipeline dies immediately
   → FAIL:  current stage fails, subsequent stages still run
   → CONTINUE: stage marked unstable, pipeline continues

3. RADAR NOTIFICATION
   → radar.groovy POSTs BuildMilestone "Build failed" (state=10)
   → notify.groovy sends email (if configured per product)
   → rethrow.groovy captures the full error chain for logging

4. NODE CLEANUP
   If KeepFailedNode = false (default):
     → K8s: pod deleted automatically (activeDeadline or explicit delete)
     → NPS VM: lease released, VM destroyed by CDA
   If KeepFailedNode = true:
     → Node preserved for SSH debugging
     → 24-hour hard ceiling (node.groovy timeout) eventually kills it
     → NPS lease still expires at 24h regardless

5. RECOVERY
   → Developer checks console log in Jenkins (or via Radar UI proxy)
   → Common fix: increase disk in the pod template (ephemeral-storage limit)
     or switch to a VM label with more disk
   → Re-trigger build

6. WHAT'S NOT AUTOMATED
   → No alert fires (no alerting system exists)
   → No auto-retry (pipeline-common has no global retry)
   → No disk monitoring on K8s workers (no node-level alerts)
   → Discovery is manual — user notices the failed build
```

### Dependency Graph — What Breaks When Something Goes Down

```
                    CRITICAL PATH (builds stop immediately)
                    ════════════════════════════════════════

                           ┌──────────────┐
                           │ radar-backend │
                           │              │
                    ┌──────┴──────┐       │
                    │ AWS Secrets │       │
                    │ Manager    │       │
                    └─────────────┘       │
                           │              │
              ┌────────────┼──────────────┤
              ▼            ▼              ▼
        ┌──────────┐ ┌──────────┐ ┌──────────────┐
        │ MSSQL DB │ │ Jenkins  │ │ Artifactory  │
        │          │ │ masters  │ │              │
        └──────────┘ └──────────┘ └──────────────┘


                    DEGRADED (specific stages fail)
                    ═══════════════════════════════

        ┌──────────────┐ ┌──────────────┐ ┌──────────────┐
        │ Signing svc  │ │ AVScan svc   │ │ ePortal/CDA  │
        │ (signing     │ │ (AV scan     │ │ (NPS VMs     │
        │  stage only) │ │  stage only) │ │  only — K8s  │
        └──────────────┘ └──────────────┘ │  unaffected) │
                                          └──────────────┘


                    NON-CRITICAL (builds unaffected)
                    ════════════════════════════════

        ┌──────────────┐ ┌──────────────┐ ┌──────────────┐
        │ radar-client │ │ RabbitMQ     │ │ memcached    │
        │ (UI only —   │ │ (new server  │ │ (cache miss  │
        │  API works)  │ │  provisioning│ │  → Radar API │
        └──────────────┘ │  only)       │ │  fallback)   │
                         └──────────────┘ └──────────────┘
```

**Single points of failure:**
1. **radar-backend** — every build's first action is a Radar API call. No fallback, no circuit breaker, no cache.
2. **AWS Secrets Manager** — every credential read is live. No caching. Outage = builds can't authenticate to anything.
3. **Artifactory** — orbit-pypeline self-installs from here on every fresh node. Also the destination for all artifacts.
4. **MSSQL** — Radar's sole data store. No read replica, no failover mentioned in code.

### Technical Debt Inventory

| Category | Item | Severity | Why It Matters |
|---|---|---|---|
| **Security** | 10-year JWT tokens | High | Token theft = decade of unauthorized access |
| **Security** | payload.json not auto-shredded | High | Jenkins VM credentials persist on disk indefinitely |
| **Security** | No audit logging for credential access | High | Can't detect unauthorized secret reads |
| **Security** | No secret scanning in pipelines | Medium | Secrets could be printed to console logs |
| **Security** | No credential rotation automation | Medium | Manual rotation = credentials stay expired longer |
| **Reliability** | No circuit breaker on Radar | High | Single Radar hiccup cascades to every active build |
| **Reliability** | No rollback mechanism | Medium | Bad deployment → manual re-deploy with previous version |
| **Reliability** | cleanup role prunes old images | Medium | Can't quickly roll back — must re-pull from Artifactory |
| **Observability** | No dashboards anywhere | High | System health = "nobody's complaining" |
| **Observability** | No alerting anywhere | Critical | Outages discovered by users, not automation |
| **Observability** | Jenkins monitoring plugins unconfigured | Medium | 5 plugins installed, 0 connected — wasted potential |
| **Observability** | No distributed tracing | Medium | Cross-service debugging is manual log correlation |
| **Scale** | No K8s autoscaling | Medium | Burst builds queue silently; manual add-node.sh |
| **Scale** | No pod resource quotas | Low | Runaway build could starve an entire worker node |
| **Infra** | vSphere Terraform provider v1.14.0 | Low | Very outdated; missing bug fixes |
| **Infra** | K8s upgrade runbook doesn't exist | Medium | Version bumps are undocumented manual operations |
| **Code** | File-bridge between Groovy and Python | Medium | Fragile — disk full or permissions issue hangs builds |
| **Code** | Two argument validation systems in pipeline-common | Low | `arguments.groovy` vs `ArgumentHandler.groovy` — confusion |
| **Code** | 20+ deprecated shims in signing.groovy | Low | 1075 lines, most dead weight |

### Scale Characteristics

| Dimension | Current Scale | Bottleneck |
|---|---|---|
| Product teams | 100+ | Radar DB capacity, Jenkins VM count |
| Concurrent builds | ~50-100 (estimate) | K8s worker count (11 PROD), NPS VM pool |
| Build node labels | 43 | Each needs a maintained template/image |
| Docker images | 49 OS variants | orbit-docker repo maintenance burden |
| Jenkins plugins | 86 per master | Plugin compatibility matrix |
| Radar API controllers | 36 | Single instance, no horizontal scaling |
| Artifacts per day | Hundreds (estimate) | Artifactory storage and bandwidth |

**What breaks first under load:**
1. K8s worker saturation — builds queue with no autoscaler to respond
2. Radar API — single instance serving all Jenkins masters, all UI users, all validation scripts
3. ePortal/CDA — NPS VM provisioning is sync-polling; high concurrency = long waits
4. Artifactory — upload/download bandwidth during peak build windows

### Security Posture Summary

| Area | Status | Details |
|---|---|---|
| **Authentication** | Good | Okta SSO for users, JWT for service-to-service, SSH keys for nodes |
| **Authorization** | Adequate | Radar role-based access, Jenkins orbit-auth plugin, per-product credential scoping |
| **Credential storage** | Good | AWS Secrets Manager (encrypted at rest), no local caching |
| **Credential delivery** | Weak | payload.json persists on Jenkins VMs, no shredding |
| **Token lifecycle** | Poor | 10-year JWT tokens, no rotation automation |
| **Audit logging** | Missing | No record of who accessed which credential |
| **Secret scanning** | Missing | No automated detection of secrets in console output |
| **Network isolation** | Adequate | Per-environment GCP projects, separate VLANs |
| **Build isolation** | Good | Ephemeral nodes (fresh per build), K8s pod isolation |
| **Code signing** | Good | HSM-backed, per-platform certs, dedicated signing service |
| **Privileged containers** | Acceptable risk | Required for Docker-in-Docker; mitigated by ephemeral lifetime and internal-only builds |

### Design Decisions — Why This Architecture

| Decision | Why | Alternatives Considered | Trade-Off Accepted |
|---|---|---|---|
| **Path-multiplexed Jenkins** (one hostname, many instances) | Single TLS cert, single ingress, simpler DNS | Subdomain per team | All instances share one API token |
| **One Jenkins per product** (not shared multi-folder) | Full isolation — one team's bad plugin can't affect another | Shared Jenkins with folder RBAC | 100+ JVMs to manage |
| **FSSCM for shared library** (not @Library) | Instant updates — change file, all masters see it | @Library with version pinning | No version pinning — breaking changes are immediate |
| **Scripted pipeline** (not declarative) | Full Groovy power, complex conditional logic | Declarative pipeline | Harder to read, harder to lint, CPS pitfalls |
| **systemd for control plane** (not K8s) | Avoids dependency loop (K8s managing K8s manager) | K8s for everything | No auto-healing, no rolling updates |
| **Forward-only deployment** (no rollback) | Simplicity — fewer moving parts | Blue-green, canary | Bad deploy requires manual version revert + re-deploy |
| **Ephemeral build nodes** (not static agents) | Clean slate per build — no contamination | Persistent agents | Slower (provision time), more infra complexity |
| **NPS for VMs, K8s for containers** (dual system) | Right tool for each — VMs for Windows/Mac, pods for Linux speed | All-VM or all-K8s | Two provisioning systems to maintain and understand |
| **Radar as system of record** (not Jenkins) | Centralized metadata survives Jenkins rebuilds | Jenkins as source of truth | Single point of failure, every build depends on Radar |
| **BYOC** (Bring Your Own Credentials) | Teams own their secrets, Orbit has no liability | Centralized credential management | IT has no record of team service accounts |
| **Numeric promotion states** (0–525) | Machine-readable, stable API, fine-grained gates | Named states only | Magic numbers — need the lookup table |
| **Ansible for self-deployment** | Idempotent, good for "configure existing VMs" | Terraform, K8s operators | No drift detection, slower than container orchestration |

---

## The Complete Orbit Ecosystem at a Glance

```
┌───────────────────────────────────────────────────────────────────────────┐
│                          ORBIT PLATFORM                                   │
│                                                                           │
│  ┌─── CONTROL PLANE ──────────────────────────────────────────────────┐   │
│  │  Radar (API+UI) │ orbit-provisioner │ RabbitMQ │ reverse-proxy     │   │
│  │  6 GCP VMs, Docker+systemd, deployed by Ansible (orbit-delivery)  │   │
│  └────────────────────────────────────────────────────────────────────┘   │
│                                                                           │
│  ┌─── COMPUTE LAYER ─────────────────────────────────────────────────┐   │
│  │  Jenkins Masters: ~100 GCP VMs (one per product team)              │   │
│  │  K8s Clusters: 3 hybrid clusters (vSphere masters + AWS workers)  │   │
│  │  NPS Build Nodes: ephemeral VMs (Windows, macOS, Linux)           │   │
│  └────────────────────────────────────────────────────────────────────┘   │
│                                                                           │
│  ┌─── SHARED CODE ───────────────────────────────────────────────────┐   │
│  │  pipeline-common: 54 steps, FSSCM-mounted, implicit library       │   │
│  │  orbit-pypeline: Python CLI for NPS, signing, AV, Radar, HTTP     │   │
│  │  orbit-docker: 49 Docker images (base→slave→customer layering)    │   │
│  └────────────────────────────────────────────────────────────────────┘   │
│                                                                           │
│  ┌─── IaC LAYER ─────────────────────────────────────────────────────┐   │
│  │  Packer: golden images (Jenkins masters, VM templates)             │   │
│  │  Terraform: K8s cluster infrastructure                             │   │
│  │  Ansible: control-plane deploy, master config, K8s bootstrap      │   │
│  │  JCasC: Jenkins configuration (auth, clouds, plugins, library)    │   │
│  └────────────────────────────────────────────────────────────────────┘   │
│                                                                           │
│  ┌─── EXTERNAL SERVICES ────────────────────────────────────────────┐    │
│  │  AWS: Secrets Manager, Signing, AVScan                             │   │
│  │  GCP: Compute Engine (VMs), Cloud Ops (logging)                   │   │
│  │  Artifactory: artifact storage (Trellix + Skyhigh)                │   │
│  │  CDA: downstream deployment API                                    │   │
│  │  GitHub Enterprise: source code                                    │   │
│  │  Okta: SSO authentication                                          │   │
│  │  MSSQL: Radar database                                             │   │
│  └────────────────────────────────────────────────────────────────────┘   │
│                                                                           │
│  ┌─── OBSERVABILITY (thin) ──────────────────────────────────────────┐   │
│  │  GCP Ops Agent (host metrics + logs) │ Serilog (structured logs)  │   │
│  │  NPS Splunk │ AppDynamics (Windows nodes) │ No dashboards/alerts  │   │
│  └────────────────────────────────────────────────────────────────────┘   │
└───────────────────────────────────────────────────────────────────────────┘
```

### The Lifecycle of an Orbit Artifact — Complete Timeline

```mermaid
timeline
    title From Code Push to Customer Delivery
    section Trigger
        Code pushed to GHE : GHE webhook fires
        Jenkins pipeline starts : Jenkinsfile parsed
    section Provision
        node.groovy routes label : K8s pod or NPS VM
        Build node ready : pypeline tools installed
    section Build
        Source checkout : git clone via SSH
        Compile : gradle/maven/msbuild
        Test : unit tests, Bullseye, QwietAI
    section Quality
        Code signing : AWS signing service
        AV scan : AWS antivirus
        BOM finalized : all components recorded
    section Deliver
        Upload to Artifactory : exponentialRetry(5)
        BuildRecord updated : milestone = 20 (passed)
    section Promote
        RTQA (100) : validation team tests
        BVT (200) : automated verification
        RC (420) : release candidate
        RTS/RTM (500-525) : shipped to customers
    section Deploy
        CDA detects RTQA : pulls artifacts
        Downstream deployment : customer delivery
```

---

## Reading Order Recommendation

If you're starting from zero, read in this order:

| Order | Ticket | Why This Order |
|---|---|---|
| 1st | [00 — Foundations](00-foundations.md) | Concepts everything else builds on |
| 2nd | [01 — Orbit Overview](01-orbit-overview.md) | The 10,000-foot view |
| 3rd | [07 — Build Lifecycle](07-build-lifecycle-e2e.md) | The main story — what Orbit actually does |
| 4th | [06 — Radar](06-radar-backend.md) | The brain — understand this and everything connects |
| 5th | [02 — Jenkins Multi-Tenancy](02-jenkins-multi-tenancy.md) | How the factories are set up |
| 6th | [08 — pipeline-common](08-pipeline-common.md) | The code that runs in every build |
| 7th | [03 — Build Nodes](03-build-node-provisioning.md) | How compute appears and disappears |
| 8th | [04 — Two-Agent Dance](04-two-agent-dance.md) | What happens inside a build |
| 9th | [11 — Kubernetes](11-kubernetes.md) | The container fast-path |
| 10th | [05 — Networking](05-networking.md) | How traffic flows |
| 11th | [09 — Credentials](09-credentials-security.md) | How secrets are managed |
| 12th | [10 — Self-Deployment](10-self-deployment.md) | How Orbit maintains itself |
| Last | [12 — This Document](12-system-design-synthesis.md) | The complete picture |
