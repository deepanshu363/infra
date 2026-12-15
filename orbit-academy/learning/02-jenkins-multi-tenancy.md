# Ticket 2: Jenkins Multi-Tenancy — How 100+ Teams Get Their Own Jenkins

> **Prerequisites**: [Ticket 0: Foundations](00-foundations.md) (CI/CD, Jenkins master-agent, IaC, Packer, Ansible) and [Ticket 1: Orbit Overview](01-orbit-overview.md) (the 5 subsystems, multi-tenancy basics).

---

## Layer 1 — The Apartment Building Analogy

### The Problem

You have 100+ product teams, each needing their own Jenkins. If you just hand out Jenkins to every team, you get:

- **100 different Jenkins versions** — some teams update, some don't, some break
- **100 different plugin sets** — debugging is a nightmare when every Jenkins is different
- **100 sets of infrastructure** — someone has to maintain 100 separate servers
- **Zero standardization** — every team invents their own build process

### The Apartment Building Solution

Think of it like an apartment building:

```
┌─────────────────────────────────────────────────────────────┐
│                  ONE BUILDING ADDRESS                        │
│              jenkins.orbit.corp.entsec.com                   │
│                                                              │
│   ┌───────┐  ┌───────┐  ┌───────┐  ┌───────┐               │
│   │ Apt 1 │  │ Apt 2 │  │ Apt 3 │  │ Apt 4 │  ... 100+     │
│   │Team A │  │Team B │  │Team C │  │Team D │               │
│   │       │  │       │  │       │  │       │               │
│   │ Own   │  │ Own   │  │ Own   │  │ Own   │               │
│   │ keys  │  │ keys  │  │ keys  │  │ keys  │               │
│   │ Own   │  │ Own   │  │ Own   │  │ Own   │               │
│   │ jobs  │  │ jobs  │  │ jobs  │  │ jobs  │               │
│   │ Own   │  │ Own   │  │ Own   │  │ Own   │               │
│   │ creds │  │ creds │  │ creds │  │ creds │               │
│   └───────┘  └───────┘  └───────┘  └───────┘               │
│                                                              │
│   SHARED INFRASTRUCTURE:                                     │
│   ┌─────────────────────────────────────────────────────┐   │
│   │  🚪 Doorman (reverse proxy) — routes visitors       │   │
│   │  🏗  Building specs (golden image) — identical fit  │   │
│   │  📖 House rules (pipeline-common) — same everywhere │   │
│   │  🔑 Key registry (Radar) — tracks who lives where  │   │
│   └─────────────────────────────────────────────────────┘   │
└─────────────────────────────────────────────────────────────┘
```

**Every apartment is identical when built** — same layout, same appliances (plugins), same plumbing (JVM, OS). Tenants customize their own space (jobs, credentials) but can't change the building's foundation.

**The doorman (reverse proxy)** stands at the building entrance. When a visitor arrives and says "I'm here to see Team A," the doorman checks the directory and routes them to the correct apartment.

**Key insight:** Each team experiences "their own Jenkins" — isolated jobs, isolated credentials, isolated users. But behind the scenes, every Jenkins is a clone of the same golden image, maintained by the platform team.

---

## Layer 2 — How It Works

### The Three-Phase Lifecycle

A Jenkins master in Orbit goes through three phases:

```
PHASE 1: BAKE                    PHASE 2: PROVISION              PHASE 3: OPERATE
─────────────────                ─────────────────                ─────────────────
Packer + Ansible                 orbit-provisioner               Reverse proxy +
create a golden                  creates a VM from               daily operations
GCE image with:                  the image, then:
                                                                  
• Rocky Linux 9                  • payload.json with             • Users access via
• Jenkins 2.541.1                  product details                 jenkins.orbit.../
• 86 plugins                     • configure.py runs               product/TeamA/
• pipeline-common                  (10-step setup)               • Builds run
• JCasC templates                • Secrets injected              • pipeline-common
• Admin jobs                     • Users configured                provides steps
• orbit-pypeline                 • K8s pods configured           • Build nodes
                                 • Radar notified                  provisioned
                                                                   on demand
```

### Phase 1: The Golden Image

Every Jenkins master starts as an identical GCE (Google Compute Engine) disk image. This image is built by a two-stage pipeline:

```
Stage 1: Package                           Stage 2: Bake
──────────────────                         ──────────────────
pack.sh downloads:                         Packer boots a GCP VM
  • Jenkins RPM (2.541.1)                    from Rocky Linux 9
  • 86 plugins via plugin-                   │
    installation-manager-tool                ├─ Ansible runs 6 roles:
  • Custom Orbit plugins (.hpi)              │   1. centos (OS setup)
  │                                          │   2. compliance (security)
  └─→ Uploads to Artifactory                 │   3. jenkins (RPM + plugins)
       as "jenkins-package"                  │   4. agent (GCP logging)
             │                               │   5. geerlingguy.jenkins
             └───────────────────────────────┤   6. orbit (JCasC + scripts)
                                             │
                                             ├─ Snapshots the disk
                                             └─ Creates GCE instance template
```

The result is a GCE image named `orbit-jenkins-<version>` in the `orbit-jenkins-server` image family, initially labeled `released=false`.

### Phase 2: Provisioning a New Master

When a new product team needs a Jenkins instance:

```
1. Admin clicks "Create Server" in Radar UI
         │
         ▼
2. Radar publishes a CreateServer message to RabbitMQ
         │
         ▼
3. orbit-provisioner receives the message
         │
         ▼
4. orbit-provisioner creates a GCP VM from the golden image template
         │
         ▼
5. orbit-provisioner writes payload.json onto the VM
         │
         ▼
6. configure.py executes (10-step boot sequence)
         │
         ├─ Replaces all %PLACEHOLDER% tokens with real secrets
         ├─ Fetches product users from Radar → configures RBAC
         ├─ Fetches Docker images from Radar → configures K8s pod templates
         ├─ Fetches Artifactory instances from Radar → configures Artifactory
         ├─ Sets Jenkins URL to /product/<team_name>/
         ├─ Starts Jenkins and waits up to 10 minutes for readiness
         ├─ Registers jobs in Radar
         └─ Installs orbit-pypeline
         │
         ▼
7. Radar updates JenkinsServer record → reverse proxy starts routing traffic
```

### Phase 3: Path-Based Routing

Once the master is running, users access it through the reverse proxy:

```
User types: jenkins.orbit.corp.entsec.com/product/TeamA/job/MyBuild/
    │
    ▼
DNS resolves to the reverse proxy server (OpenResty)
    │
    ▼
proxy.lua extracts "TeamA" from the URL path
    │
    ▼
Checks Memcached: is "TeamA" → IP address cached?
    │
    ├─ YES → proxy_pass to http://<ip>:8080/product/TeamA/...
    │
    └─ NO → Calls Radar API → gets IP → caches it → proxy_pass
```

**Why path-based, not subdomain-based?**
- Path-based: `jenkins.orbit.corp.entsec.com/product/TeamA/`
- Subdomain-based would be: `TeamA.jenkins.orbit.corp.entsec.com`

Path-based was chosen because:
1. **One TLS certificate** — a single wildcard cert covers everything, no per-team cert management
2. **One DNS entry** — no need to create DNS records for each team
3. **Simpler firewall rules** — only one IP/port to allow through corporate firewalls
4. **Jenkins prefix support** — Jenkins has built-in support for running under a URL prefix (`JENKINS_PREFIX`), making this straightforward

### The Shared Library: pipeline-common

Every Jenkins master has an identical copy of pipeline-common, mounted at `/var/jenkins_config/pipeline-common/`. This is NOT fetched from Git at runtime — it's baked directly into the golden image.

```
How pipeline-common reaches every master:

1. Image build pipeline checks out pipeline-common at version X
2. Ansible copies it to /var/jenkins_config/pipeline-common/ (read-only)
3. JCasC registers it as implicit library "orbit" via FSSCM
4. Every pipeline automatically has access — no @Library needed
```

This means:
- All teams use the exact same version of pipeline-common
- Updates require baking a new golden image and redeploying masters
- There's no risk of one team using a different version than another
- `@Library('pipeline-common')` in a Jenkinsfile will FAIL — the library name is `orbit`, and it's implicit (loaded automatically)

---

## Layer 3 — Under the Hood

### The Golden Image: What Ansible Installs

The golden image is built on **Rocky Linux 9** (CentOS successor) using Packer's `googlecompute` builder. Six Ansible roles run in sequence:

#### Role 1: `centos` — Operating System Foundation

| What | Details |
|------|---------|
| **User** | Creates `orbit` user with sudo NOPASSWD, SSH authorized key (Ed25519) |
| **Java** | `java-21-openjdk` (JDK 21 — the Jenkins runtime) |
| **System packages** | `git`, `python3-pip`, `rsync`, `cifs-utils`, `nfs-utils`, `unzip`, `chkconfig` |
| **Python libraries** | `gitpython`, `requests`, `requests_ntlm`, `jinja2`, `cryptography` (for configure.py) |
| **Firewall** | Port 8080 (Jenkins UI) internal-only, port 50000 (JNLP) internal + public |
| **Allowed networks** | 7 CIDR blocks: management/proxy (10.25.64.0/24), Orbit 1 VLANs, Orbit 2/CDA VLANs, GCP Dev (10.17.182.0/24), GCP Prod (10.17.183.0/24) |
| **IPv6** | Disabled system-wide |
| **SSH** | IPv4 only, root login only via key (`prohibit-password`) |
| **TLS** | Corporate CA chain downloaded from `files.orbit.corp.entsec.com/certs/chain.pem` |

**Why these specific network ranges?** Each CIDR block represents a different segment of Orbit's infrastructure:
- `10.25.64.0/24` — the management network where the reverse proxy lives
- `10.25.128.0/19` and `10.25.160.0/23` — vSphere build nodes (Orbit 1 era, still in use)
- `10.25.96.0/20` and `10.26.0.0/17` — newer build nodes (Orbit 2/CDA)
- `10.17.182.0/24` and `10.17.183.0/24` — GCP subnets (dev and prod)

#### Role 2: `compliance` — Security Agents

Installs McAfee Agent (MA) v5.8.0-161 — a corporate requirement for all server VMs. Also imports the McAfee LLC RPM key for Endpoint Security Linux (ENSL).

#### Role 3: `jenkins` — Jenkins Installation

The Jenkins RPM and all 86 plugins are **pre-packaged** — not downloaded from the internet during image bake. The packaging pipeline (`packaging/pack.sh`) uses the official `jenkins-plugin-installation-manager-tool` to resolve all plugin dependencies against `plugins.yml`, downloads them, and bundles everything into a single Artifactory artifact.

```
Packaging flow:
  plugins.yml (86 entries)
    → jenkins-plugin-installation-manager-tool resolves dependencies
    → downloads all .jpi files
    → adds custom Orbit .hpi plugins from Artifactory
    → renames .hpi → .jpi
    → uploads complete package to ORBIT_TEST-local/ORBIT-JENKINS-PACKAGE-<ver>

Bake flow:
  Jenkins RPM installed (pre-packaged, no yum repo)
  Plugins rsynced to /var/lib/jenkins/plugins/ (jenkins:jenkins ownership)
  JCASC and jobs directories created
```

#### Role 4: `agent` — GCP Ops Agent

Installs the Google Cloud Operations Agent for log shipping. Configures a custom pipeline:

```yaml
Receiver: watches /var/log/jenkins/*.log
Processors:
  1. Java multiline exception parser (groups stack traces into one entry)
  2. Regex parser: extracts timestamp + severity from Jenkins log format
     Pattern: YYYY-MM-DD HH:MM:SS.SSS+ZZZZ [id=N] LEVEL message
  3. Severity field mapping to GCP log levels
Destination: GCP Cloud Logging
```

#### Role 5: `geerlingguy.jenkins` — Community Role

A popular open-source Ansible role that handles Jenkins service lifecycle (starting, waiting for initialization). The playbook suppresses its default behavior of adding the Jenkins yum repository (`jenkins_repo_url: false`) since the RPM is already installed from the pre-packaged bundle.

#### Role 6: `orbit` — The Core Orbit Configuration

This is the largest role. It deploys:

| Item | Destination | Purpose |
|------|-------------|---------|
| 16 JCasC files | `/home/orbit/jenkins_config/jcasc/` (staging) | Jenkins configuration templates with `%PLACEHOLDER%` tokens |
| 2 admin Groovy jobs | `/home/orbit/jenkins_config/jobs/` | removeIdleNodes + uploadConsoleTextToArtifactory |
| configure.py + 12 Python modules | `/home/orbit/` and `/home/orbit/scripts/` | Boot-time configuration engine |
| extend-disk.sh, static-ip.sh | `/home/orbit/` | Disk and network utilities |
| pipeline-common | `/var/jenkins_config/pipeline-common/` | Shared Groovy library (read-only, mode 555/444) |
| orbit-pypeline wrapper | `/usr/local/orbit/pypeline/orbit` | CLI tool wrapper (added to system PATH) |
| netrc | `/home/orbit/jenkins_config/netrc` | Artifactory authentication template |

### The 86-Plugin Inventory

Every Jenkins master has exactly 86 plugins (plus their transitive dependencies). Here are the major categories and their most important plugins:

| Category | Count | Key Plugins |
|----------|-------|-------------|
| **Pipeline/Workflow** | 15 | `pipeline-utility-steps`, `pipeline-maven`, `pipeline-npm`, `workflow-remote-loader`, `basic-branch-build-strategies` |
| **Security** | 8+ | `ldap`, `matrix-auth`, `role-strategy`, `aws-secrets-manager-credentials-provider`, `mask-passwords`, `permissive-script-security` |
| **SCM** | 5 | `filesystem_scm` (critical — mounts pipeline-common), `git-server`, `ghprb` |
| **Build Tools** | 6 | `gradle`, `ant`, `docker-build-publish`, `docker-workflow` |
| **CI/CD Infra** | 5 | `configuration-as-code` (JCasC), `kubernetes` (K8s agent pods), `ssh-agent`, `ssh-slaves` |
| **Artifacts** | 4 | `artifactory`, `artifactdeployer`, `artifact-promotion`, `amazon-ecr` |
| **Code Quality** | 5 | `jacoco`, `cobertura`, `clover`, `codesonar`, `robot` |
| **Monitoring** | 5 | `monitoring`, `prometheus`, `influxdb`, `metrics-graphite`, `logstash` |
| **UI** | 5 | `blueocean`, `build-monitor-plugin`, `ansicolor`, `simple-theme-plugin` |
| **Scripting** | 5 | `groovy`, `job-dsl`, `scriptler`, `startup-trigger-plugin`, `ansible` |
| **Build Mgmt** | 9 | `build-timeout`, `lockable-resources`, `envinject`, `compress-buildlog`, `rebuild` |
| **Notifications** | 2 | `email-ext`, `Office-365-Connector` |
| **Other** | 7+ | `cloudbees-disk-usage-simple`, `thinBackup`, `timestamper`, `ws-cleanup` |

**Notable detail:** The monitoring plugins (`prometheus`, `influxdb`, `metrics-graphite`, `logstash`) are installed but **unconfigured** — they collect no data. This is one of Orbit's known observability gaps (see [Ticket 1](01-orbit-overview.md#observability-the-known-gaps)).

### Custom Orbit Plugins

Two custom plugins are built in the `orbit-jenkins-plugins` repository and bundled into the golden image:

#### clean-log-plugin
Exposes a sanitized console log endpoint at `/<build>/cleanLogText/progressiveText`. Jenkins normally embeds binary `ConsoleNote` annotations in log output (for coloring, timestamps). This plugin strips them, providing plain-text logs for external tools (Radar, validation scripts).

- **Extension point:** `TransientActionFactory<Run>` — adds `CleanLogAction` to every build automatically
- **API:** `GET /<build>/cleanLogText/progressiveText?start=<offset>` → returns plain text with progressive-fetch headers (`X-Text-Size`, `X-More-Data`)

#### github-branch-build-strategies-plugin
Implements a "skip if already green" strategy for multibranch pipelines. When a branch is first discovered and has no previous build history, the plugin checks GitHub's commit status API. If the commit already has a SUCCESS check (e.g., built on another Jenkins instance), the build is skipped.

- **Extension point:** `BranchBuildStrategy` (Jenkins branch-api)
- Only applies to initial discovery builds — subsequent pushes always trigger

### JCasC: 16 Configuration Files

Jenkins Configuration as Code (JCasC) is how Jenkins masters are configured declaratively — instead of clicking through the UI, configuration is defined in YAML files that Jenkins loads at startup.

Every master has 16 JCasC files. They divide into two types:

#### Static Files (13 files — same template for all masters)

| File | What It Configures |
|------|-------------------|
| `jenkins.yaml` | Zero executors (EXCLUSIVE mode), `MasterBuildNode` label, admin URL placeholder |
| `security.yaml` | Dual LDAP config (service accounts + users → `ldap-vip.corp.entsec.com`), CSRF enabled, SSHD disabled, JNLP on port 50000 |
| `authorization.yaml` | Role-based auth: `admin` (full perms, ROOT group), `product_user` (read + build, blocked from ADMIN folder) |
| `appearance.yaml` | Login page notice (use lowercase email for employees) |
| `env.yaml` | Global env vars: `defaultRadarURLBase`, `RADAR_API`, `ORBIT_PYPELINE_VERSION` |
| `git.yaml` | Git identity: "Orbit Core Team" |
| `mail.yaml` | SMTP via `smtp-relay.gmail.com:587` (TLS) |
| `ssh-credentials.yaml` | `orbit_node_ssh` — RSA-4096 key pair generated fresh at provision time |
| `string-credentials.yaml` | K8s tokens (GKE + EKS), orbit node public SSH key |
| `username-password-credentials.yaml` | 7 credential pairs: Radar, CDA, eCM, signing, Artifactory, BMPM |
| `aws-secrets.yaml` | AWS Secrets Manager — filters by `orbit:product:id` tag, product-scoped prefix |
| `admin-jobs.yaml` | Two seed jobs via Job DSL: `removeIdleNodes` (cron every 2h) and `uploadConsoleTextToArtifactory` |
| `github.yaml` | Two GitHub Enterprise instances (McAfee + Trellix) with API URL placeholders |

#### Dynamic Jinja2 Templates (3 files — rendered per-product at boot)

| Template | Rendered To | Data Source |
|----------|-------------|-------------|
| `kubernetes.j2` | `kubernetes.yaml` | Radar `dockerImage/images` API — generates pod templates per Docker image |
| `artifactory.j2` | `artifactory.yaml` | Radar `ArtifactoryInstance/getAll` API — registers Artifactory servers |
| `shared-libraries.j2` | `shared-libraries.yml` | `PIPELINE_COMMON_VERSION` env var — registers the `orbit` library |

### The LDAP Configuration — Dual Search

The LDAP setup in `security.yaml` is noteworthy for its dual configuration:

```
LDAP Server: ldap-vip.corp.entsec.com

Config 1 (Service Accounts):
  Base DN: OU=Service Accounts,OU=Enterprise,DC=corp,DC=entsec,DC=com
  Search filter: samaccountname={0}
  Purpose: svc-* accounts log in with their username

Config 2 (Human Users):
  Base DN: OU=Users,OU=Enterprise,DC=corp,DC=entsec,DC=com
  Search filter: mail={0}
  Purpose: Employees log in with their email address
```

Both share the same LDAP manager credentials. The cache holds 100 entries with a 300-second TTL.

### Authorization: Role-Based Access Control

Every Jenkins master has two global roles configured via the Role Strategy plugin:

```
┌─────────────────────────────────────────────────────────┐
│  Role: admin                                             │
│  Permissions: ALL (38 individual permissions)            │
│  Members: users from Radar's ROOT group                  │
│  Can access: everything, including ADMIN/ folder         │
├─────────────────────────────────────────────────────────┤
│  Role: product_user                                      │
│  Permissions: read, build, cancel, replay                │
│  Members: users from Radar's product membership          │
│  Can access: all jobs EXCEPT the ADMIN/ folder           │
│  Regex: ^(?!ADMIN).*$                                    │
└─────────────────────────────────────────────────────────┘
```

The user lists are NOT static — they're dynamically injected by `configure.py`'s `auth.py` module at provision time, which queries Radar for:
- `GET /api/Membership/UsersInProduct` → product team members
- `GET /api/membership/group?name=ROOT` → platform admins

After Jenkins has loaded these entries, `authorization.yaml` is **deleted from disk** as a security measure — the full user list shouldn't persist in a readable file.

### The K8s Pod Template System

Each Jenkins master is configured with pod templates for K8s-based builds. The templates are generated dynamically from Radar's Docker image catalog:

```
configure.py boot → calls Radar API: GET /api/dockerImage/images?productName=<name>
    │
    ▼
Returns a list of Docker images, each with a NodeKey:
  [
    { "Label": "centos7",     "NodeKey": "centos",     "Image": "orbit-docker-local/centos7:v2.1" },
    { "Label": "rhel84",      "NodeKey": "rhel",       "Image": "orbit-docker-local/rhel84:v1.5" },
    { "Label": "arm-al2",     "NodeKey": "arm-al",     "Image": "orbit-docker-local/arm-al2:v1.0" },
  ]
    │
    ▼
jcasc.py classifies by NodeKey:
  arm-rh, arm-al, linux-arm64  →  EKS (AWS ARM cluster)
  centos, rhel, linux-amd64    →  GKE (GCP x86 cluster)
  unknown                       →  GKE (fallback with warning)
    │
    ▼
Renders kubernetes.j2 → kubernetes.yaml with two cloud configs:
  • Cloud "gke": all x86 pod templates
  • Cloud "eks": all ARM pod templates
```

Each pod template has this structure:

```
Pod Template for label "centos7":
  ┌─────────────────────────────────────────────┐
  │  Init Container: k8-init-tools               │
  │  → Copies orbit-pypeline into shared volume  │
  ├─────────────────────────────────────────────┤
  │  JNLP Container (auto-injected):            │
  │  → Resources: 200m CPU, 256Mi RAM            │
  ├─────────────────────────────────────────────┤
  │  Build Container: centos7:v2.1               │
  │  → Privileged: true                          │
  │  → runAsUser: 1000 (orbit user)              │
  │  → Resources: 1 CPU, 2Gi RAM, 5Gi ephemeral │
  │  → Command: sleep 9999999 (awaits work)      │
  │  → Image pull secret: artifactorycred        │
  │  → Shared volume for orbit-pypeline          │
  ├─────────────────────────────────────────────┤
  │  Active deadline: 172800s (48 hours)         │
  │  Node selector: nodeType=linux-amd64         │
  │  Labels: kubernetes_agent centos7            │
  └─────────────────────────────────────────────┘
```

### How configure.py Gets Triggered — The AMQP Chain

configure.py doesn't run on its own — it's invoked by **orbit-provisioner**, a C# ASP.NET Core 8 service that listens to RabbitMQ queues. The full chain from Radar's decision to configure.py running on the VM:

```
1. Radar Backend decides a new Jenkins master is needed
   (product team requests provisioning via Radar UI / API)
        │
        │ publishes MachineProvisionRequest to AMQP queue "provision"
        ▼
2. orbit-provisioner MessageListener<MachineProvisionRequest, ProvisionProcessor>
   receives the message (autoAck: true — no requeue on crash)
        │
        │ calls GcpProvisioner.ProvisionVM()
        ▼
3. GCP Compute V1 SDK: InsertInstance from template "{name}-{version-with-dashes}"
   PollUntilCompletedAsync — polls every 10s, timeout 10 minutes
   → VM created in us-central1-a, IP assigned by GCP DHCP
        │
        │ Radar reported: "Provisioning" + IP
        │ amqp.SendMessage("configure", MachineConfigureRequest)
        ▼
4. orbit-provisioner MessageListener<MachineConfigureRequest, ConfigureProcessor>
   receives the configure message
        │
        │ calls GcpProvisioner.ConfigureVM()
        ▼
5. SSH.NET connects to VM as root (private key at /home/orbit/.ssh/id_rsa)
   12 retry attempts × 10s delay = 120s retry window (covers GCE boot time)
        │
        │ ssh.UploadAsync(): assembles payload.json from 19 credentials
        │ SFTP payload.json → /home/orbit/payload.json
        │ SSH: chmod 600 /home/orbit/payload.json
        │ SSH: ./configure.py | tee /tmp/configure.log
        ▼
6. configure.py runs its 10-step boot sequence on the VM (see below)
        │
        │ exit code 0 → orbit-provisioner reports Radar: "Ready"
        │ exit code ≠ 0 → ApplicationException, Radar stays "Configuring" forever
        ▼
7. Jenkins master is live at https://jenkins[-env].orbit.corp.entsec.com/product/{name}/
```

**The credentials orbit-provisioner assembles into payload.json** (from `ConfigurationSecretsPayload.cs`):

| Secret field | Source | Used by configure.py step |
|---|---|---|
| `AWS_ACCESS_KEY` + `AWS_SECRET_KEY` | `appsettings.json` → env | `configureSecrets()` — AWS Secrets Manager |
| `CDA_USERNAME` + `CDA_PASSWORD` | `Cda.cs:GetTokenAsync()` → `POST /CreateForOrbit` | `configureSecrets()` — CDA access |
| `ECM_LOCAL_CRED` | settings | `configureSecrets()` — eCM auth |
| `JCASC_RELOAD_TOKEN` | settings | `fixJavaOptions()` — JCasC hot-reload |
| `KUBERNETES_SERVER_CERTIFICATE` | `Kubernetes.cs` → Radar API | `configureJenkins()` — GKE cluster |
| `KUBERNETES_TOKEN` | settings | `configureJenkins()` — GKE auth |
| `LDAP_BIND_USERNAME` + `LDAP_BIND_PASSWORD` | settings | `configureSecrets()` — LDAP in security.yaml |
| `ORBIT_BMPM_SERVICE_ACC_*` | settings | `configureSecrets()` — BMPM pipeline step |
| `PYPELINE_ARTIFACTORY_*` | settings | `installPypeline()` — orbit-pypeline install |
| `RADAR_TOKEN` | message payload | `configureAuthMatrix()`, `configureJobs()`, `configureJenkins()` |
| `SIGNING_SERVICE_*` | `Signing.cs:GenerateSigningServiceToken()` | `configureSecrets()` — code signing |
| `TRELLIX_SIGNING_SERVER_*` | `Signing.cs:GetSigningServerCredential()` | `configureSecrets()` — Trellix signing |

The CDA credential is **generated fresh per provision** — `Cda.cs` calls `POST {CDA_URL}/Services/CDA/Users/CreateForOrbit` with username `{env}_{productName}_Orbit` (e.g. `prod_ProTeTo_Orbit`) and gets back an ephemeral token. All other credentials come from orbit-provisioner's own `appsettings.json` or Radar.

**Detailed treatment of the orbit-provisioner code:** see [Ticket 19 — Provisioning Deep Dive — Part A](19-provisioning-deepdive.md).

---

### configure.py: The 10-Step Boot Sequence

This is the most critical script in the entire Jenkins provisioning flow. It runs once when a new master is created (or on RENAME/RECONFIGURE actions) and transforms a generic golden image into a product-specific Jenkins instance.

**Input:** `payload.json` (written by orbit-provisioner via SFTP, chmod 600, deleted after configure.py exits):

```json
{
  "orbit_environment": "prod",
  "vm_size": "medium",
  "product_name": "TeamA",
  "product_id": "42",
  "ip_address": "10.17.183.15",
  "action": "PROVISION",
  "secrets": {
    "LDAP_BIND_PASSWORD": "...",
    "RADAR_TOKEN": "...",
    "KUBERNETES_TOKEN_GKE": "...",
    "AWS_ACCESS_KEY": "...",
    "AWS_SECRET_KEY": "...",
    "SIGNING_PASSWORD": "...",
    ...
  }
}
```

**The 10 steps:**

| # | Step | Module | What It Does |
|---|------|--------|-------------|
| 1 | `extendDisk()` | `disk.py` | Runs `extend-disk.sh` — creates LVM partition on `/dev/sda4`, extends the `cs` volume group and `cs-root` logical volume, grows XFS filesystem. Only on PROVISION. |
| 2 | `configureSecrets()` | `secrets.py` | Copies all JCasC files from staging (`/home/orbit/`) to final (`/var/jenkins_config/`). Replaces every `%PLACEHOLDER%` token with the real secret from `payload.json`. Generates a fresh RSA-4096 SSH keypair for node authentication. Configures `netrc` for Artifactory. |
| 3 | `fixJavaOptions()` | `jenkins.py` | Patches the systemd override file: re-enables CSRF protection (was disabled during bake), sets JNLP hostname to the VM's actual IP, injects the real JCasC reload token. |
| 4 | `configureAuthMatrix()` | `auth.py` | Calls Radar API to fetch product users + ROOT group members. Injects `entries:` lists into `authorization.yaml` under both admin and product_user roles. This is how per-product RBAC works. |
| 5 | `configureUrlAndUrlPrefix()` | `jenkins.py` | Sets Jenkins URL to `https://jenkins[-env].orbit.corp.entsec.com/product/<name>/` and `JENKINS_PREFIX=/product/<name>/` in the systemd override. |
| 6 | `configureJenkins()` | `jcasc.py` | The big one. Fetches JCASC config values from Radar. Calls Radar's Docker image API → classifies images by cluster → renders `kubernetes.j2`. Fetches Artifactory instances → renders `artifactory.j2`. Replaces all remaining `%PLACEHOLDER%` tokens. Deletes `.j2` templates. |
| 7 | `restartJenkins()` | `jenkins.py` | `systemctl restart jenkins` + polls every 20 seconds (up to 30 times = 10 min max). For RECONFIGURE: uses JCasC hot-reload via `POST /reload-configuration-as-code/`. |
| 8 | `configureJobs()` | `jobs.py` | Calls `POST /api/product/createJobsForProduct` to register Jenkins jobs in Radar. Skipped on RENAME/RECONFIGURE. |
| 9 | `installPypeline()` | `pypeline.py` | Fetches `ORBIT_PYPELINE_VERSION` from Radar, runs `/usr/local/orbit/pypeline/orbit version` to install the specified version. |
| 10 | `deleteAuthMatrix()` | `auth.py` | Deletes `authorization.yaml` from disk — security measure. Jenkins has already internalized the config; the file with the user list shouldn't persist. |

**Action matrix — what runs when:**

| Step | PROVISION | RECONFIGURE | RENAME |
|------|-----------|-------------|--------|
| 1. extendDisk | YES | no | no |
| 2. configureSecrets | YES | YES | YES |
| 3. fixJavaOptions | YES | YES | YES |
| 4. configureAuthMatrix | YES | YES | YES |
| 5. configureUrlAndUrlPrefix | YES | YES | YES |
| 6. configureJenkins | YES | YES | YES |
| 7. restartJenkins | restart | hot-reload | restart |
| 8. configureJobs | YES | no | no |
| 9. installPypeline | YES | YES | YES |
| 10. deleteAuthMatrix | YES | YES | YES |

### The Jinja2 Rendering Loop — actual jcasc.py code

`configureJenkins()` in `scripts/jcasc.py` is what turns the generic `kubernetes.j2` template into a product-specific `kubernetes.yaml`. Here's the real logic:

```python
def configureJenkins():
    # 1. Fetch config tokens from Radar (fills env.yaml values, K8s server URLs, etc.)
    config_values = radar.getJenkinsConfiguration()
    # GET /api/buildConfiguration/GetValuesForGroup?group=JENKINS_CONFIG
    # Returns e.g.: [{"key": "KUBERNETES_SERVER_GKE", "value": "https://..."}, ...]
    for item in config_values:
        replace_token_in_all_jcasc(item['key'], item['value'])

    # 2. Fetch Docker images for this product from Radar
    docker_images = radar.getDockerImages()
    # GET /api/dockerImage/images?productName=TeamA
    # Returns: [{"Label": "centos7", "NodeKey": "centos", "Image": "orbit-docker-local/centos7:v2.1"}, ...]

    gke_templates, eks_templates = [], []
    for image in docker_images:
        cloud, node_type = _classify(image['NodeKey'])
        image['Image'] = map_image(image['Image'])   # pin pypeline version
        if cloud == 'gke':
            gke_templates.append((image, node_type))
        else:
            eks_templates.append((image, node_type))

    # 3. Render kubernetes.j2 (Jinja2 template) with the classified image lists
    jinja_env = Environment(loader=FileSystemLoader('/var/jenkins_config/jcasc/'))
    template = jinja_env.get_template('kubernetes.j2')
    rendered  = template.render(
        gke_images=gke_templates,
        eks_images=eks_templates,
        kubernetes_server_gke=config_values['KUBERNETES_SERVER_GKE'],
        kubernetes_server_eks=config_values['KUBERNETES_SERVER_EKS'],
    )
    with open('/var/jenkins_config/jcasc/kubernetes.yaml', 'w') as f:
        f.write(rendered)

    # 4. Render artifactory.j2 similarly
    artifactory_instances = radar.getArtifactoryInstance()
    rendered = jinja_env.get_template('artifactory.j2').render(instances=artifactory_instances)
    with open('/var/jenkins_config/jcasc/artifactory.yaml', 'w') as f:
        f.write(rendered)

    # 5. Delete the .j2 templates — Jenkins must only see the rendered .yaml files
    os.remove('/var/jenkins_config/jcasc/kubernetes.j2')
    os.remove('/var/jenkins_config/jcasc/artifactory.j2')


def _classify(nodekey):
    EKS_NODE_KEYS = {'arm-rh', 'arm-al', 'linux-arm64'}   # ARM → AWS EKS
    GKE_NODE_KEYS = {'centos', 'rhel', 'linux-amd64'}      # x86 → GCP GKE
    if nodekey in EKS_NODE_KEYS:
        return 'eks', 'linux-arm64'
    elif nodekey in GKE_NODE_KEYS:
        return 'gke', 'linux-amd64'
    else:
        print(f'WARNING: unknown nodekey {nodekey}, defaulting to GKE')
        return 'gke', 'linux-amd64'   # Safe fallback
```

The **Jinja2 loop** inside `kubernetes.j2` looks approximately like:
```jinja2
{% for image, node_type in gke_images %}
          - name: "{{ image.Label }}"
            label: "{{ image.Label }} kubernetes_agent"
            nodeSelector: "nodeType={{ node_type }}"
            containers:
              - name: "build-container"
                image: "{{ image.Image }}"
                ...
{% endfor %}
```

This is why pod templates are completely per-product: `getDockerImages()` returns only the Docker images registered for *this product* in Radar. Team A's Jenkins gets Team A's images; Team B's Jenkins gets Team B's images.

**Practical implication for QA:** if a product's Jenkins is missing a pod template for a label, the root cause is one of:
1. That image isn't registered in Radar for this product
2. `configure.py step 6` failed midway (check `/tmp/configure.log` on the VM)
3. The image's `NodeKey` didn't match any known key (fell back to GKE when EKS was expected)

### JVM Configuration

Every Jenkins master runs with identical JVM settings:

```
-Xms2g -Xmx2g                              # 2GB heap (min = max, avoids resize pauses)
-XX:+AlwaysPreTouch                          # Pre-fault memory pages at startup
-XX:+UseG1GC                                 # G1 Garbage Collector (low-latency)
-XX:+ParallelRefProcEnabled                  # Parallel reference processing (reduces GC pauses)
-XX:+ExplicitGCInvokesConcurrent             # System.gc() uses concurrent collection
-XX:+UseStringDeduplication                  # G1 deduplicates identical strings
-Djenkins.install.runSetupWizard=false       # Skip first-time setup (pre-configured)
-Dhudson.model.UsageStatistics.disabled=true # No usage reporting
-Dpermissive-script-security.enabled=no_security  # (!) All Groovy scripts run without sandbox
-Dhudson.model.UpdateCenter.pluginDownloadReadTimeoutSeconds=1200  # 20min plugin timeout
-Dhudson.TcpSlaveAgentListener.hostName=<ip> # JNLP agents connect to this IP
-Dcasc.reload.token=<token>                  # JCasC hot-reload endpoint auth
```

**The `permissive-script-security.enabled=no_security` flag** is significant: it disables the Groovy script sandbox entirely. This means pipeline-common's shared library code and any Groovy script in a Jenkinsfile can call any Java/Groovy API without approval. This is a deliberate trade-off — the sandbox would constantly block legitimate pipeline operations, and all code goes through PR review anyway.

### Admin Jobs

Two Groovy scripts run on every master:

#### removeIdleNodes (cron: every 2 hours)
Iterates all Jenkins agents, finds ones that are offline and idle for >= 1 hour, and removes them. This is the **node-leak cleanup mechanism** — when a build completes but the node isn't properly deallocated, this job prevents it from lingering indefinitely.

#### uploadConsoleTextToArtifactory (manual trigger)
Takes a build URL, waits for the build to complete, extracts the console log, **sanitizes all credentials** (passwords, passphrases, secrets, private keys, API tokens, Azure credentials — 10+ credential types are scrubbed), then uploads the clean log to Artifactory. This is the compliance/audit trail mechanism.

### FSSCM: How pipeline-common Is Mounted

The FSSCM (FileSystem SCM) mechanism is the key to Orbit's shared library approach:

```yaml
# From shared-libraries.j2 (rendered to shared-libraries.yml):
unclassified:
  globalLibraries:
    libraries:
    - defaultVersion: "2.37.0"     # Matches the baked version
      implicit: true                # Auto-loaded, no @Library needed
      includeInChangesets: false     # Changes don't appear in build changelogs
      name: "orbit"                 # The library name (NOT "pipeline-common")
      retriever:
        legacySCM:
          scm:
            filesystem:
              clearWorkspace: false
              copyHidden: false
              path: "/var/jenkins_config/pipeline-common"  # Local filesystem
```

Key facts:
- The `filesystem_scm` Jenkins plugin reads from a local directory path — no Git clone happens
- The library is `implicit: true` — every pipeline gets it automatically
- The library name is `orbit`, not `pipeline-common`
- The files at `/var/jenkins_config/pipeline-common/` are read-only (permissions 555 for dirs, 444 for files)
- The version string in `vars/global.groovy`'s `getBuildSystemVersion()` is patched at bake time to return the actual version

### Image Promotion: Dev → Prod

The baked image starts in the dev GCP project (`svc-orbit-dev-11`) with label `released=false`:

```
DEV (svc-orbit-dev-11)                    PROD (svc-orbit-prod-11)
┌──────────────────────┐                  ┌──────────────────────┐
│ orbit-jenkins-4-19-0 │   Promotion      │ orbit-jenkins-4-19-0 │
│ released=false       │ ──────────────→  │ released=true        │
│ + instance template  │  (gcloud copy)   │ + instance template  │
└──────────────────────┘                  └──────────────────────┘
```

The `.orbit/PromoteTemplate` Jenkinsfile handles this:
1. Copies the GCE image from `svc-orbit-dev-11` to `svc-orbit-prod-11` via `gcloud compute images create --source-image`
2. Creates an identical instance template in the prod project
3. Updates the `released` label to `true`

The `.orbit/ArchiveTemplate` handles cleanup — deletes the image and instance template from prod.

### Design Decisions and Trade-offs

#### Why one Jenkins per product (not one shared Jenkins)?

**Alternative considered:** A single shared Jenkins with folder-based isolation per team. This is how many organizations use Jenkins.

**Why Orbit rejected it:**
1. **Blast radius:** If a shared Jenkins crashes, ALL teams lose their builds. With one-per-product, only one team is affected.
2. **JVM contention:** 100 teams running builds on one JVM = frequent GC pauses, memory pressure, and thread exhaustion. Separate JVMs mean separate resource pools.
3. **Plugin conflicts:** Some teams need specific plugin versions. Separate instances allow per-team customization without risk.
4. **Security:** True process isolation — a compromised plugin or script on one team's Jenkins can't access another team's data, credentials, or builds.
5. **Independent upgrades:** One team's Jenkins can be upgraded or restarted without affecting others.

**The cost:** More VMs to manage, more complex provisioning, more images to maintain. The golden image approach makes this manageable — every master is identical, so there's only one thing to maintain.

#### Why read-only FSSCM (not Git for the shared library)?

**Alternative considered:** Each Jenkins fetches pipeline-common from Git at runtime (the standard `@Library` approach).

**Why Orbit uses FSSCM instead:**
1. **Consistency:** All masters guaranteed to use the same version — no race conditions during library updates
2. **Reliability:** No Git server dependency at build time — library is always available locally
3. **Speed:** No Git clone on every build — the library is already on disk
4. **Control:** Updates are deliberate — requires baking a new image and redeploying, not a Git push that instantly affects all builds

**The cost:** Updating pipeline-common across all masters requires a new image bake + rolling update. This is slower than a Git push but far safer.

#### Why disable the Groovy script sandbox?

**Alternative considered:** Running with the standard script security sandbox enabled.

**Why Orbit disabled it:** pipeline-common calls many Java APIs (HTTP clients, file system operations, credential manipulation, process execution) that the sandbox would block. Whitelisting each method call would require constant maintenance as the library evolves. Since all code goes through PR review and the library is centrally maintained, the sandbox adds friction without meaningful security benefit in this trust model.

**The cost:** A malicious Jenkinsfile could theoretically execute arbitrary code on the master. This is mitigated by Jenkins running with limited OS permissions and builds executing on separate nodes (not the master).

---

## What's Next

Now that you understand how Jenkins instances are created, configured, and accessed, the next tickets cover:

- [Ticket 3: Build Node Provisioning](03-build-node-provisioning.md) — How the VMs/containers that actually run builds are created on demand
- [Ticket 4: The Two-Agent Dance](04-two-agent-dance.md) — What happens inside a build node when a pipeline runs
- [Ticket 5: Networking](05-networking.md) — Deep dive into the reverse proxy, DNS, and network topology

---

*After reading this ticket, you should be able to answer:*
- *What are the 6 Ansible roles that build the Jenkins golden image, and what does each do?*
- *What are the 10 steps of configure.py and why is each necessary?*
- *How does path-based routing work (user URL → reverse proxy → Jenkins master)?*
- *Why is pipeline-common mounted via FSSCM instead of @Library?*
- *What is the difference between PROVISION, RECONFIGURE, and RENAME actions?*
- *Why does Orbit run one Jenkins per product team instead of one shared Jenkins?*
- *How are K8s pod templates generated per-product (Radar → jcasc.py → kubernetes.yaml)?*
