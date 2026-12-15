# Ticket 1: The Orbit Universe — What Is This Platform?

> **Prerequisites**: You should understand the concepts from [Ticket 0: Foundations](00-foundations.md) — CI/CD, Jenkins, VMs, containers, Docker, K8s, IaC, networking, APIs, message queues, cloud providers, artifact repositories, code signing, and secrets management.

---

## Layer 1 — The Industrial Park Analogy

### What Is Orbit?

Imagine a cybersecurity company called Trellix. It makes antivirus software, firewalls, email scanners, endpoint protection — over **100 products**. Each product has its own development team, its own release schedule, and its own build requirements (different operating systems, compilers, signing certificates).

Now imagine each team needs to:
- Compile their code on 5 different operating systems
- Run 200 tests after every code change
- Digitally sign the resulting software
- Scan it for viruses
- Upload it to a warehouse for customers to download
- Track exactly what went into every build (for auditing and compliance)

If every team set up their own build system, you'd have 100 teams each maintaining their own servers, their own scripts, their own tools. That's chaos — 100 teams reinventing the same wheel.

**Orbit solves this.** It's a shared platform that gives every product team:
- Their own **private factory** (a dedicated Jenkins instance) — so teams can't interfere with each other
- A **shared recipe book** (pipeline-common) — so every team builds, signs, and delivers the same way
- **On-demand workers** (build nodes) — fresh computers that appear when a build starts and disappear when it finishes
- A **control tower** (Radar) — tracking every build, every artifact, every credential, every server
- **Automatic setup** — a new team can get a fully working build system in minutes, not weeks

### The Industrial Park Analogy

```
┌─────────────────────────── ORBIT (the industrial park) ───────────────────────────┐
│                                                                                    │
│   ┌──────────┐  ┌──────────┐  ┌──────────┐        ┌──────────────────────────┐    │
│   │ Factory  │  │ Factory  │  │ Factory  │  ...   │  100+ more factories     │    │
│   │ (Jenkins │  │ (Jenkins │  │ (Jenkins │  ...   │  (one per product team)  │    │
│   │ for      │  │ for      │  │ for      │        │                          │    │
│   │ Product  │  │ Product  │  │ Product  │        │                          │    │
│   │ A)       │  │ B)       │  │ C)       │        │                          │    │
│   └──────────┘  └──────────┘  └──────────┘        └──────────────────────────┘    │
│                                                                                    │
│   Shared Services:                                                                 │
│   ┌─────────────────────────────────────────────────────────────────────┐          │
│   │  🏗  Construction Company (NPS + orbit-provisioner)                 │          │
│   │     → Builds new factories and hires temporary workers on demand   │          │
│   │  📖 Standard Recipes (pipeline-common)                             │          │
│   │     → Every factory uses the same build/sign/deliver procedures    │          │
│   │  🗼 Control Tower (Radar)                                          │          │
│   │     → Knows every product, every build, every credential           │          │
│   │  🔑 Key Management (Vault + AWS Secrets Manager)                   │          │
│   │     → Every team's passwords/certificates stored securely          │          │
│   │  📦 Warehouse (Artifactory)                                        │          │
│   │     → All built software stored here for customers                 │          │
│   └─────────────────────────────────────────────────────────────────────┘          │
│                                                                                    │
│   Roads (networking):                                                              │
│   ┌─────────────────────────────────────────────────────────────────────┐          │
│   │  🚦 Reception Desk (reverse proxy)                                 │          │
│   │     → One entrance for visitors, routes them to the right factory  │          │
│   │  📬 Internal Mail (RabbitMQ)                                       │          │
│   │     → Factories and services communicate asynchronously            │          │
│   └─────────────────────────────────────────────────────────────────────┘          │
└────────────────────────────────────────────────────────────────────────────────────┘
```

**Key insight:** Every product team experiences Orbit as "my own Jenkins" — they log in to their own dashboard, see their own jobs, use their own credentials. Behind the scenes, they're all running on shared infrastructure managed by the Orbit platform team (PDS — Product Development Services).

---

## Layer 2 — The Platform Architecture

### The 5 Major Subsystems

Orbit has five major subsystems. Every action in the platform touches at least two of them.

```
┌─────────────────────────────────────────────────────────────────┐
│                         ORBIT PLATFORM                          │
│                                                                 │
│  ┌──────────┐  ┌──────────────┐  ┌──────────────────────────┐  │
│  │  RADAR   │  │  JENKINS     │  │  BUILD NODES             │  │
│  │  (brain) │  │  MASTERS     │  │  (workers)               │  │
│  │          │◄─┤  (factories) │──┤                          │  │
│  │  tracks  │  │              │  │  VMs (Windows/Linux/Mac) │  │
│  │  builds, │  │  one per     │  │  K8s pods (Linux)        │  │
│  │  creds,  │  │  product     │  │  Docker containers       │  │
│  │  servers │  │  team        │  │                          │  │
│  └────┬─────┘  └──────┬───────┘  └──────────────────────────┘  │
│       │               │                      ▲                  │
│       │               │                      │                  │
│  ┌────▼─────┐  ┌──────▼───────┐              │                  │
│  │ PIPELINE │  │ PROVISIONING │──────────────┘                  │
│  │ COMMON   │  │              │                                  │
│  │ (recipes)│  │ orbit-       │  ← creates Jenkins servers      │
│  │          │  │ provisioner  │                                  │
│  │ 54 steps │  │ NPS          │  ← creates build nodes          │
│  └──────────┘  └──────────────┘                                  │
└─────────────────────────────────────────────────────────────────┘
```

#### 1. Radar — The Brain

**What it is:** A web application (backend in C# + frontend in React) that serves as the **system of record** for everything in Orbit.

**What it knows:**
- Every product team and their configuration
- Every build that has ever run (BuildRecords)
- Every artifact that was produced (BOM — Bill of Materials)
- Every credential every team uses (Vault → AWS Secrets Manager)
- Every Jenkins server and its status
- The promotion state of every build (RTQA → RTS → RTM)

**URL:** `radar.orbit.corp.entsec.com` (prod), `radar.qa.corp.mcafee.com` (QA)

Think of Radar as the ERP system for software builds — nothing happens without it knowing.

#### 2. Jenkins Masters — The Factories

**What they are:** Dedicated Jenkins instances, one per product team. Each runs on its own GCP virtual machine.

**The multi-tenancy trick:** All Jenkins instances hide behind a single URL:
```
https://jenkins.orbit.corp.entsec.com/product/TeamA/   ← Team A's Jenkins
https://jenkins.orbit.corp.entsec.com/product/TeamB/   ← Team B's Jenkins
https://jenkins.orbit.corp.entsec.com/product/TeamC/   ← Team C's Jenkins
```

A **reverse proxy** (OpenResty — nginx with Lua scripting) sits at the front door and routes each request to the correct Jenkins VM. More on this in [Ticket 2](02-jenkins-multi-tenancy.md) and [Ticket 5](05-networking.md).

#### 3. Build Nodes — The Workers

**What they are:** Temporary computers (VMs or containers) that do the actual building, testing, signing, and scanning.

**Key property: ephemeral.** A build node is created when a build starts and destroyed when it finishes. This means:
- Every build starts clean — no leftover files from previous builds
- Compromised nodes can't persist — they're wiped after every use
- Teams can't hoard resources — nodes are shared across the fleet

**43 different types** of build nodes exist, covering:
- Windows (Server 2022, Windows 11, ARM64)
- macOS (Intel, Apple Silicon)
- Linux (CentOS 7/8, RHEL 8/9, Ubuntu 18/20/22, Debian 10, SLES 15, Amazon Linux 2)

#### 4. Provisioning — The Construction Company

Two separate systems handle provisioning:

| System | Creates... | How | Frequency |
|--------|-----------|-----|-----------|
| **orbit-provisioner** (C# .NET 8) | Jenkins server VMs | Radar → RabbitMQ message → orbit-provisioner → GCP VM | Rare (new team onboarding) |
| **NPS** (Node Provisioning Service) | Build node VMs/containers | Jenkinsfile → pipeline-common → orbit-pypeline → ePortal/CDA | Hundreds per day |

**Critical distinction:** These two systems are completely separate. They don't share code, don't talk to each other, and serve different purposes.

#### 5. pipeline-common — The Recipe Book

**What it is:** A Groovy shared library with 54 reusable steps that every Jenkinsfile calls.

Instead of each team writing their own code to:
- Sign Windows binaries
- Upload to Artifactory
- Update Radar build records
- Provision build nodes
- Run AV scans

...they just call standard steps like `signing()`, `uploadToArtifactory()`, `radar.createBuildRecord()`, `buildnode()`, `avscan()`. The shared library handles the complexity.

**How it's loaded:** pipeline-common is filesystem-mounted on every Jenkins master (via FSSCM — FileSystem SCM). It's registered as an implicit global library named `orbit`. Jenkinsfiles do NOT use `@Library('pipeline-common')` — that's a common mistake that causes build failures.

### The User Journey: What Happens When Code Is Pushed

Here's what happens when a developer pushes a commit:

```
Developer pushes code to GitHub Enterprise
         │
         ▼
GitHub webhook fires → Jenkins multibranch pipeline detects the change
         │
         ▼
Jenkins reads the Jenkinsfile from the repo
         │
         ▼
Pipeline starts: calls buildnode('w2k22-orbit')
         │
         ▼
pipeline-common's node.groovy checks: K8s pod template exists?
         │
    ┌────┴────┐
    YES       NO
    │         │
    ▼         ▼
K8s pod    NPS provisions
created    a VM via CDA
    │         │
    └────┬────┘
         │
         ▼
Build node connects to Jenkins master
         │
         ▼
Build stages execute:
  1. prebuild  — set up workspace, clone dependencies
  2. compile   — build the software
  3. test      — run automated tests
  4. sign      — digitally sign the binaries
  5. avscan    — scan for viruses
  6. package   — bundle everything together
  7. deliver   — upload to Artifactory
         │
         ▼
Radar BuildRecord updated at every stage
         │
         ▼
Build node destroyed, resources released
         │
         ▼
Milestone advancement: build moves through RTQA → RTS → RTM
```

Full details of this flow in [Ticket 7: Complete Build Lifecycle](07-build-lifecycle-e2e.md).

### Multi-Tenancy: How 100+ Teams Share Without Interfering

The core challenge: how do you let 100+ teams use the same infrastructure without:
- One team seeing another team's credentials?
- One team's broken build affecting another team?
- One team hogging all the build resources?

Orbit solves this at multiple layers:

| Layer | Isolation Mechanism |
|-------|-------------------|
| **Jenkins** | Separate VMs — each team gets their own Jenkins controller VM. Complete process isolation. |
| **Credentials** | Per-product Vault — each team's secrets are scoped to their product ID in AWS Secrets Manager. Cross-team access is impossible. |
| **Build nodes** | Ephemeral — nodes are created fresh for each build and destroyed after. No data leaks between builds. |
| **Networking** | Path-based routing — the reverse proxy routes to the correct Jenkins master based on the URL path. Teams can't accidentally hit another team's Jenkins. |
| **Authorization** | Radar permissions — the `[ProductAction]` filter on Radar's API checks that the calling user belongs to the product's group before allowing any action. |

---

## Layer 3 — The Complete Component Inventory

### The Full Repo Map (~40 Active Repos)

Orbit is not one repo — it's approximately 40 active repositories (plus ~20 archived ones) under the `trellix-utilities` organization on `github.trellix.com`.

#### Core Platform (8 repos — the daily working set)

| Repo | Language | Purpose |
|------|----------|---------|
| `pipeline-common` | Groovy | Shared Jenkins library — 54 steps every build uses |
| `orbit-provisioner` | C# (.NET 8) | Creates/destroys per-product Jenkins server VMs in GCP |
| `orbit-pypeline` | Python | CLI tool on build nodes — AV scanning, NPS, signing, Radar/BOM |
| `radar-backend` | C# (ASP.NET Core 8) | 36 REST controllers — builds, credentials, products, servers |
| `radar-client` | TypeScript (React) | Radar UI — `radar.orbit.corp.entsec.com` |
| `orbit-templates` | Groovy | Jenkinsfile samples for team onboarding |
| `orbit-validation` | Groovy | QA validation suite (Deepanshu's primary repo) |
| `pdsValidation` | Python | Python validation framework (ProTeTo) |

#### Jenkins Server Image (3 repos)

| Repo | Purpose |
|------|---------|
| `orbit-jenkins-master-legacy` | **Active.** Packer + Ansible — bakes the golden GCE image for Jenkins servers |
| `orbit-jenkins-master-vanilla` | Base Jenkins installation template |
| `orbit-jenkins-master-template-builder` | Builds configured images from vanilla + roles |

#### Build Node Images (4 repos)

| Repo | Purpose |
|------|---------|
| `orbit-docker` | 49 Dockerfiles for Linux container build nodes (CentOS, RHEL, Ubuntu, etc.) |
| `PDS-templates` | Packer + Ansible VM templates for Windows/macOS/Linux build nodes |
| `orbit-ec2-image-builder` | AWS AMI builder for Graviton ARM build nodes |
| `PDS-NPS` | Node Provisioning Service — 437+ Groovy classes for VM lifecycle |

#### Infrastructure as Code (3 repos)

| Repo | Purpose |
|------|---------|
| `orbit-k8s-clusters-terraform` | Terraform for GCP/AWS K8s clusters (pypeline pods, container builds) |
| `orbit-iac-lib` | Shared Terraform modules (networks, VPCs, firewall rules) |
| `orbit-delivery` | Ansible playbooks to deploy Orbit's own control plane (6 GCP VMs) |

#### Configuration Management (4 repos)

| Repo | Purpose |
|------|---------|
| `orbit-ansible-centos-role` | Ansible role for CentOS build-node templates |
| `orbit-ansible-it-compliance` | Ansible role for IT compliance policies |
| `orbit-ansible-template-configuration` | Ansible role for VM template configuration |
| `orbit-base-cm` | Base configuration management |
| `orbit-node-changes` | Ad-hoc node update playbooks |
| `secret-cm` | Credential distribution for nodes |

#### Standalone Services (6+ repos)

| Repo | Purpose |
|------|---------|
| `orbit-reverse-proxy` | OpenResty (nginx + Lua) — routes browser requests to correct Jenkins |
| `orbit-signing-service` | Code signing service for Windows/Mac/Linux |
| `orbit-cloud-services` | Cross-cloud (GCP/AWS) integration |
| `orbit-server-monitoring` | Jenkins server health checks |
| `orbit-handling-jobs` | Scheduled cleanup/reconciliation jobs |
| `orbit-delivery` | Also counts here — deploys Orbit's own services |

#### Utilities and Other (5+ repos)

| Repo | Purpose |
|------|---------|
| `orbit-artifactory-cleanup` | Purges stale artifacts from Artifactory |
| `orbit-av-dat-cache` | Pre-populates AV signature files on build nodes |
| `orbit-builder-utilities` | Shared helper scripts for build teams |
| `orbit-documentation` | Source for `docs.orbit.corp.entsec.com` |
| `ecm_to_orbit_migration` | One-shot migration tool from eCM to Orbit |
| `radar-uploader` | Bulk data ingestion into Radar API |

#### Archived (~20 repos)

Includes the old vSphere provisioner (`orbit-provisioning`, replaced by `orbit-provisioner` for GCP), various test fixtures (`orbit-tester`, `orbit-test-jobs`, `Test_Orbit`, `TestOrbit`), and deprecated infrastructure repos.

### Environment Topology: Dev / QA / Prod

Orbit runs in three environments. Each has its own set of 2 VMs for the control plane:

```
┌──────────────────────────────────────────────────────────────────┐
│                    ORBIT ENVIRONMENTS                            │
│                                                                  │
│  ┌──────────────────────────────────────────────────────┐        │
│  │  DEV (svc-orbit-dev-11, 10.17.182.0/24)              │        │
│  │  ┌─────────────────┐  ┌─────────────────┐            │        │
│  │  │ Proxy Server    │  │ Radar Server    │            │        │
│  │  │ orbit-rev-proxy │  │ radar-backend   │            │        │
│  │  │ memcached       │  │ radar-client    │            │        │
│  │  │                 │  │ orbit-provis.   │            │        │
│  │  │                 │  │ RabbitMQ        │            │        │
│  │  └─────────────────┘  └─────────────────┘            │        │
│  └──────────────────────────────────────────────────────┘        │
│                                                                  │
│  ┌──────────────────────────────────────────────────────┐        │
│  │  QA (svc-orbit-dev-11, 10.17.182.0/24)  ← shares    │        │
│  │  ┌─────────────────┐  ┌─────────────────┐  GCP      │        │
│  │  │ Proxy Server    │  │ Radar Server    │  project   │        │
│  │  │ ...same layout  │  │ ...same layout  │  with DEV  │        │
│  │  └─────────────────┘  └─────────────────┘            │        │
│  └──────────────────────────────────────────────────────┘        │
│                                                                  │
│  ┌──────────────────────────────────────────────────────┐        │
│  │  PROD (svc-orbit-prod-11, 10.17.183.0/24)            │        │
│  │  ┌─────────────────┐  ┌─────────────────┐            │        │
│  │  │ Proxy Server    │  │ Radar Server    │            │        │
│  │  │ ...same layout  │  │ ...same layout  │            │        │
│  │  └─────────────────┘  └─────────────────┘            │        │
│  └──────────────────────────────────────────────────────┘        │
└──────────────────────────────────────────────────────────────────┘
```

**Key differences between environments:**

| Aspect | DEV | QA | PROD |
|--------|-----|-----|------|
| GCP project | `svc-orbit-dev-11` | `svc-orbit-dev-11` (shared!) | `svc-orbit-prod-11` |
| Network | `10.17.182.0/24` | `10.17.182.0/24` | `10.17.183.0/24` |
| Component versions | Latest (may be unstable) | Release candidate | Stable release |
| Jenkins URL | `jenkins-dev.orbit.corp.entsec.com` | `jenkins-qa.orbit.corp.entsec.com` | `jenkins.orbit.corp.entsec.com` |
| Radar URL | — | `radar.qa.corp.mcafee.com` | `radar.orbit.corp.entsec.com` |
| Who uses it | Platform dev team | QA validation (Deepanshu) | All product teams |

**Notable:** Dev and QA share the same GCP project and network range. Only prod is truly isolated at the network level.

### The GCP Migration: What Moved, What Didn't

Orbit is in the middle of a multi-year migration from on-premises vSphere data centers to Google Cloud Platform. As of version 4.19.0 (early 2026):

| Service | Current Location | Notes |
|---------|-----------------|-------|
| Jenkins server VMs | **GCP** | Moved in 4.19.0 — orbit-provisioner 2.0.0 |
| Radar (backend + client + DB) | **GCP** | |
| Build nodes (Windows) | **GCP** (via NPS) | |
| Build nodes (Linux) | **GCP** + **AWS** (Graviton ARM) | Hybrid — some Linux builds on AWS ARM |
| Build nodes (macOS) | **On-prem** | Mac hardware can't run in cloud VMs |
| K8s clusters | **GCP** + **AWS** | Hybrid — vSphere master nodes, cloud workers |
| Code signing | **AWS** | |
| AV scanning | **AWS** | |
| Secrets Manager | **AWS** | All environments share one AWS account |
| Whitelisting | **AWS** | |

The old vSphere provisioner (`orbit-provisioning` repo) is archived. The new `orbit-provisioner` only targets GCP.

### Historical Context: McAfee → Trellix

Orbit didn't appear from nothing. Understanding its history explains many of its design choices:

- **Origin:** Orbit was built during the **McAfee era** (roughly 2015-2018) when Jenkins was the dominant CI/CD tool. The alternative was each product team running their own Jenkins — which was happening and was chaotic.

- **The McAfee → Trellix transition (2022):** McAfee's enterprise security business was spun off and merged with FireEye to create Trellix. This is why:
  - All repos live under `trellix-utilities` on `github.trellix.com`
  - Some credential names reference legacy brands: `artifactory_trellix_cred`, `ghe_trellix_ssh`
  - Domain names span eras: `orbit.corp.entsec.com` (Trellix), `corp.mcafee.com` (McAfee QA URLs)
  - Class names reference McAfee: `com.mcafee.orbit.orbitbuild` in pipeline-common, `com.mcafee.mis.aasdk` in NPS

- **Why Jenkins (and not GitHub Actions/GitLab CI)?**
  1. **Timing:** When Orbit was designed, GitHub Actions didn't exist. GitLab CI was immature.
  2. **Build diversity:** Orbit needs Windows, macOS, 10+ Linux flavors, VM-level kernel access for driver signing, ARM builds. No cloud CI service supports this range.
  3. **Security:** Corporate-network isolation, HSM-backed signing, mandatory AV scanning, full audit trails. Public cloud CI can't provide this.
  4. **Investment:** 100+ teams were already using Orbit. Migrating them all to a new platform would take years.

### Scale: Orbit By the Numbers

| Metric | Approximate Value |
|--------|-------------------|
| Product teams using Orbit | 100+ |
| Active repos in `trellix-utilities` | ~40 (plus ~20 archived) |
| Jenkins controller VMs | ~100+ (one per product team) |
| Build node types (labels) | 43 |
| Docker image variants | 49 |
| Shared pipeline steps | 54 |
| Radar API controllers | 36 |
| Jenkins plugins per master | 85 |
| Control plane VMs | 6 (2 per environment × 3 environments) |
| Environments | 3 (dev, QA, prod) |
| Build milestone scale | 0 → 525 |
| GCP projects | 2 (`svc-orbit-dev-11`, `svc-orbit-prod-11`) |

### The IaC Layer Map: Which Tool Manages What

Orbit uses six different infrastructure-as-code tools, each managing a specific layer:

```
┌─────────────────────────────────────────────────────────────────┐
│                        IaC LAYERS                                │
│                                                                  │
│  ┌──────────────────────────────────────────────────────────┐    │
│  │  TERRAFORM                                               │    │
│  │  K8s cluster infra (GCP node pools, networking, FW)      │    │
│  │  Repo: orbit-k8s-clusters-terraform                      │    │
│  └──────────────────────────────────────────────────────────┘    │
│  ┌──────────────────────────────────────────────────────────┐    │
│  │  PACKER                                                   │    │
│  │  Golden VM images (Jenkins masters, build-node templates) │    │
│  │  Repos: orbit-jenkins-master-legacy, PDS-templates        │    │
│  └──────────────────────────────────────────────────────────┘    │
│  ┌──────────────────────────────────────────────────────────┐    │
│  │  ANSIBLE                                                  │    │
│  │  Control-plane deployment, Jenkins OS config, VM setup,   │    │
│  │  K8s bootstrap                                            │    │
│  │  Repos: orbit-delivery, orbit-jenkins-master-legacy,      │    │
│  │         orbit-ansible-template-configuration              │    │
│  └──────────────────────────────────────────────────────────┘    │
│  ┌──────────────────────────────────────────────────────────┐    │
│  │  DOCKER                                                   │    │
│  │  Build-agent container images (49 variants), control-     │    │
│  │  plane services (all containers on the 6 VMs)             │    │
│  │  Repos: orbit-docker, orbit-delivery                      │    │
│  └──────────────────────────────────────────────────────────┘    │
│  ┌──────────────────────────────────────────────────────────┐    │
│  │  SYSTEMD                                                  │    │
│  │  Container lifecycle on control-plane VMs                 │    │
│  │  Repo: orbit-delivery (.service.j2 templates)             │    │
│  └──────────────────────────────────────────────────────────┘    │
│  ┌──────────────────────────────────────────────────────────┐    │
│  │  JCASC (Jenkins Configuration as Code)                    │    │
│  │  Jenkins master configuration (auth, K8s clouds, library) │    │
│  │  Repos: orbit-jenkins-master-legacy, orbit-ansible-       │    │
│  │         template-configuration                            │    │
│  └──────────────────────────────────────────────────────────┘    │
└──────────────────────────────────────────────────────────────────┘
```

### The Four Things Called "Template"

The word "template" in Orbit can mean four completely different things. This ambiguity trips up everyone:

| # | What It Is | Example | Where It Lives |
|---|-----------|---------|----------------|
| 1 | **Jenkinsfile samples** | Copy-paste patterns for onboarding teams | `orbit-templates` repo |
| 2 | **vSphere VM templates** | Pre-built VMs that NPS clones for build nodes | vSphere folders: MasterImage → Stage → Prod |
| 3 | **K8s pod templates** | Container specs that Jenkins uses for fast Linux builds | Jenkins UI (Manage Jenkins → Kubernetes → Pod Templates) |
| 4 | **GCE instance templates** | GCP VM blueprints that orbit-provisioner clones for Jenkins servers | GCP Console, named `jenkins-master-4-19-0` |

**How to tell which one someone means:**

| Context Clue | It's... |
|-------------|---------|
| "Jenkinsfile" or "onboarding" | (1) orbit-templates repo |
| A label like `w2k22-orbit` or vSphere folders `MasterImage/Stage/Prod` | (2) vSphere VM template |
| "nodeSelector", "container image", or `getCloudTemplateDetails()` | (3) K8s pod template |
| `jenkins-master-X-Y-Z` or `GceTemplateUtils` or `orbit-provisioner` | (4) GCE instance template |

### Release Cadence

Orbit releases roughly every few weeks:

- **Major versions**: 4.17 → 4.18 → 4.19 (trend across early 2026)
- **Hotfixes**: Tagged `HF` (e.g., "Orbit Release HF 4.18.2") — smaller scope, faster validation
- **Each release carries 5 components** (versions are decoupled):
  - `orbit-provisioner` (e.g., 2.0.0)
  - `Orbit Jenkins` (e.g., 4.19.0)
  - `Radar` (e.g., 4.39.0)
  - `pipeline-common` (e.g., 2.37.0)
  - `orbit-pypeline`

**4.19.0 highlights (current):**
- Jenkins servers provisioned in GCP (orbit-provisioner 2.0.0)
- Graceful Jenkins server deletion
- Jira integration removed from Radar
- Product admins can disable their own product

### Build Milestones: The Promotion State Machine

Every build in Orbit has a **milestone** — a number from 0 to 525 that represents where it is in the release lifecycle:

```
0           20          100         200       420    500   525
|           |           |           |         |      |     |
THROW-     BUILD       RTQA        BVT       RC     RTS   RTM
AWAY       PASSED     (released   (build     (rel.  (rel. (rel.
                       to QA)     verified   cand.) to    to
                                  test)             supp) mfg)
```

| Milestone | State | Meaning |
|-----------|-------|---------|
| 0 | THROW-AWAY / OBSOLETE | Build is abandoned or superseded |
| 1-10 | QUEUED → STARTED → FAILED | Build is running or failed |
| 20 | BUILD PASSED | Compilation and basic tests succeeded |
| 30-80 | Unit tests, smoke tests, BVT | Progressive automated validation |
| **100** | **RTQA** | **Released To QA** — the trigger for validation |
| 200 | BVT PASSED | Build Verification Tests complete |
| 210 | ESCROWED | Build is locked/preserved |
| 300-310 | PPCT | Post-Production Compliance Test |
| 420 | RC | Release Candidate |
| 500 | RTS/RTP/RTW | Released to Support/Point-Products/Web |
| 525 | RTM | Released to Manufacturing — final state |

These exact numbers are stable across Orbit versions. The validation suite, CDA, and downstream systems all key off these specific integers.

### Critical-Path Dependencies

If any of these services go down, ALL builds break:

| Service | Why It's Critical |
|---------|------------------|
| **radar-backend** | Every build's first action is a Radar API call. No Radar = no builds. No graceful degradation exists. |
| **AWS Secrets Manager** | Every credential fetch hits AWS live — no caching. AWS down = no credentials = no builds. |
| **ePortal/CDA** | Required to provision NPS build nodes. Only the K8s fast-path bypasses it. |
| **Artifactory** | orbit-pypeline self-installs from Artifactory on every fresh node. No Artifactory = no pypeline = no builds. |

Services that can be down without stopping all builds:
- Signing service — only the signing stage fails
- Radar UI (radar-client) — backend keeps working, builds continue
- RabbitMQ — only new Jenkins server provisioning is blocked

### Key External Integrations

| External System | How Orbit Uses It |
|----------------|-------------------|
| **Artifactory** (`artifactory.trellix.com`) | Primary artifact warehouse. All built software uploaded here. |
| **Artifactory** (`artifactory.corp.int.shn.io`) | Secondary — Skyhigh (former McAfee consumer) artifacts |
| **GitHub Enterprise** (`github.trellix.com`) | Source code hosting, webhooks trigger builds |
| **CDA** (Cloud Deployment API) | Downstream — polls Radar for RTQA builds, pulls artifacts to deploy |
| **Qwiet AI** (`app.shiftleft.io`) | Static analysis, replacing Coverity |
| **AVScan** | AWS-hosted AV scanning during builds |
| **Code signing** | AWS-hosted signing services per platform |
| **External build systems** | Can POST build records to Radar directly (non-Jenkins) |

### Observability: The Known Gaps

Orbit's monitoring coverage is currently thin:

| What Exists | What's Missing |
|------------|---------------|
| GCP Cloud Ops Agent (host metrics + logs) | Custom dashboards |
| Serilog structured logging (radar-backend) | Alerting (no pages, no notifications) |
| NPS → Splunk integration | Distributed tracing |
| Jenkins monitoring/prometheus plugins **installed** | Those plugins are **unconfigured** — data goes nowhere |
| | Grafana or any visualization |
| | Request-level latency tracking |
| | Capacity planning data |

This means: if Radar goes down at 2 AM, nobody gets paged. Someone has to notice manually. This is one of the biggest operational risks in the platform.

---

## What's Next

Now that you have the complete picture of what Orbit is and what all its pieces do, the next tickets dive deep into each subsystem:

- [Ticket 2: Jenkins Multi-Tenancy](02-jenkins-multi-tenancy.md) — How the golden image is baked, how path-multiplexing works, and how 100+ teams get isolated Jenkins instances
- [Ticket 3: Build Node Provisioning](03-build-node-provisioning.md) — NPS vs K8s, how fresh compute appears on demand
- [Ticket 4: The Two-Agent Dance](04-two-agent-dance.md) — What happens inside a build node

---

*After reading this ticket, you should be able to answer:*
- *What are the 5 major subsystems of Orbit?*
- *What is the difference between orbit-provisioner and NPS?*
- *Why does Orbit use Jenkins instead of GitHub Actions?*
- *What happens (at a high level) when a developer pushes code?*
- *What does a build milestone of 100 mean? 525?*
- *What are the 4 different things called "template" in Orbit?*
