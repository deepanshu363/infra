# Orbit Architecture & Infrastructure

**How to update**: Append to a section when you confirm a new fact from Confluence, code, or the user. Cite the source in parentheses so future readers can verify. Don't restate things in `glossary.md`, `jenkins-index.md`, or `decisions.md` — link to them instead.

**Primary Confluence sources** (PDS / PDSI spaces):
- [Orbit Build Nodes](https://enterprisetools.atlassian.net/wiki/spaces/PDS/pages/658833452) — VM/Docker catalog, NPS, vsphere
- [Orbit Migration to GCP](https://enterprisetools.atlassian.net/wiki/spaces/PDSI/pages/659181048) — service-by-service cloud map
- [Orbit Git Repos](https://enterprisetools.atlassian.net/wiki/spaces/PDSI/pages/659170794) — full list (40+ repos; we have a subset locally)
- [Orbit & Radar API docs](https://enterprisetools.atlassian.net/wiki/spaces/PDS/pages/658833491) → `docs.orbit.corp.entsec.com/orbit/prod/` and `…/radar/prod/`
- [Orbit Build Milestones](https://enterprisetools.atlassian.net/wiki/spaces/PDSI/pages/659130578) — promotion-state numeric scale
- [Orbit Docker Release process](https://enterprisetools.atlassian.net/wiki/spaces/PDSI/pages/659128363)
- [Managing Credentials for Orbit](https://enterprisetools.atlassian.net/wiki/spaces/PDS/pages/658848941)
- [External Build / Radar / CDA / Artifactory Diagrams](https://enterprisetools.atlassian.net/wiki/spaces/PDS/pages/658852844)
- Release notes: PDS space — pattern "Orbit X.Y.Z Release Notes"; validation in PDSI — pattern "Orbit Release X.Y.Z - Testing Document"

---

## What Orbit *is*

A multi-tenant CI/CD platform on top of Jenkins. Product teams get a dedicated Jenkins instance (path-multiplexed under shared QA/PROD hosts — see [[reference-orbit-jenkins]]) plus a shared Groovy pipeline library (`pipeline-common`), a shared build-node fleet (NPS + Docker), and a web app (Radar) for build/artifact metadata and credentials. CDA consumes Radar's build records to drive downstream deployment.

```
                         ┌──────────────────────────┐
                         │   Product team Jenkins   │  (path-multiplexed instance,
                         │   instance               │   provisioned by orbit-provisioner)
                         └────────────┬─────────────┘
        @Library('pipeline-common')   │
        ────────────────────────────▶ │  buildnode('w2k22-orbit') { … }
                         ┌────────────▼──────────────┐
                         │  Build node (VM via NPS   │  ← vsphere VLAN37000 (on-prem)
                         │  or Docker via YAD plugin)│    OR GCP (post-migration)
                         └────────────┬──────────────┘
                                      │  artifacts → artifactory.trellix.com
                                      │  build record POST → Radar
                         ┌────────────▼──────────────┐
                         │   Radar (backend + UI)    │  radar.orbit.corp.entsec.com
                         │   GCP-hosted              │  Vault = creds store
                         └────────────┬──────────────┘
                                      │  build promotions / milestones
                         ┌────────────▼──────────────┐
                         │   CDA (deployment)        │  Cloud Deployment API
                         └───────────────────────────┘
```

---

## Components — who does what

| Component | Repo | Lang | Role |
|---|---|---|---|
| **Orbit Provisioner** | `orbit-provisioner` | C# | Provisions a Jenkins instance for a product team (post 4.19.0: provisions into GCP). |
| **Pipeline Common** | `pipeline-common` | Groovy | The `@Library('pipeline-common')` shared library every Jenkinsfile loads. Defines `buildnode()`, signing, packaging, delivery steps. Spock tests. |
| **Orbit Pypeline** | `orbit-pypeline` | Python | Python-side pipeline helpers — AVScan, CDA, NPS, Radar/BOM glue. Called from Groovy steps. |
| **Radar Backend** | `radar-backend` | C# (ASP.NET Core, MSSQL) | API for build records, BOM, credential vault, product/component metadata. Hosted in GCP. |
| **Radar Client** | `radar-client` | TypeScript (React + Yarn PnP) | The UI at `radar.orbit.corp.entsec.com`. |
| **Radar Uploader** | `radar-uploader` (not local) | — | Bulk ingestion into Radar. |
| **Orbit Templates** | `orbit-templates` | Groovy | Code samples / Jenkinsfile templates for teams onboarding to Orbit. |
| **Orbit Docker** | `orbit-docker` | Dockerfiles | Base + slave Docker images for Linux build nodes (49 OS variants). See [[orbit-docker-images]]. |
| **PDS Validation** | `pdsValidation` (ProTeTo) | Python | The Python validation framework — drives ProTeTo Jenkins folder. |
| **Orbit Validation** | `orbit-validation` | Groovy | The Groovy-side validation suite Deepanshu primarily works in. |

**Important distinction**: `orbit-provisioner` provisions **per-product Jenkins SERVERS**, NOT build nodes. The build-node fleet is NPS+CDA's job (driven from `orbit-pypeline lib/nps/`). The two systems don't share code, share concerns, or talk to each other. Don't conflate them.

## Full repo catalog (`trellix-utilities/orbit-*`)

The local table above is the working subset. The full Orbit org has ~40 active + ~20 archived repos. Most of the remote-only ones we don't need to clone but should know exist.

### Local (cloned in `repos/`)

See table above. These are the 8 you'll touch day-to-day.

### Remote-only — Jenkins server template builders
- `orbit-jenkins-master-vanilla` — Base Jenkins installation template; the `OrbitJenkins` image source. (inferred)
- `orbit-jenkins-master-template-builder` — Builds the configured Jenkins-master images that `orbit-provisioner` clones in GCP. (inferred)
- `orbit-jenkins-master-legacy` — Active Jenkins master image baking repo: Packer GCE image build + Ansible roles + JCASC + `configure.py` boot config. NOT archived — this is the current pipeline. See [[orbit-jenkins-masters]].

### Remote-only — Node/template configuration (Ansible)
- `orbit-ansible-centos-role`, `orbit-ansible-it-compliance`, `orbit-ansible-template-configuration` — Ansible roles applied to build-node and Jenkins-server templates.
- `orbit-base-cm`, `orbit-node-changes` — Base config management + ad-hoc node update playbooks.
- `secret-cm` — Credential distribution / secret-config management for nodes.

### Remote-only — Infrastructure as code
- `orbit-iac-lib` — Shared Terraform/IaC modules (networks, subnets, VPCs).
- `orbit-k8s-clusters-terraform` — Terraform for the GCP K8s clusters that host the pypeline pods + Linux build containers.
- `orbit-ec2-image-builder` — Packer/AMI golden-image builder for AWS Graviton Linux build nodes.

### Remote-only — Build-node images
- `orbit-docker` — Dockerfiles for base + slave Linux build-node images. See [[orbit-architecture#docker-baseslave-hierarchy]] for the layering.

### Remote-only — Standalone services
- `orbit-reverse-proxy` — OpenResty (nginx + Lua) reverse proxy for path-multiplexed Jenkins instances. Caches Radar product→IP mapping in memcached. See [[orbit-networking]].
- `orbit-signing-service` — Code-signing microservice exposed at `fastsigningsvr.corp.entsec.com` + per-OS variants. Called by `orbit signing sign-file`.
- `orbit-cloud-services` — Cross-cloud (GCP/AWS) integration service used by provisioning workflows.
- `orbit-server-monitoring` — Health checks for Jenkins servers, reports to Radar/Splunk.
- `orbit-handling-jobs` — Operational scheduled jobs (cleanup, reconciliation). (inferred)
- `orbit-orchestration` — Multi-step deployment orchestration. (inferred)
- `orbit-delivery` — Ansible-based deployment of Orbit's own control plane (Radar, provisioner, proxy, RabbitMQ) to 6 GCP VMs across dev/qa/prod. See [[orbit-delivery]].
- `orbit-appdynamics-agents` — AppDynamics instrumentation for monitoring. (inferred)

### Remote-only — Operational utilities
- `orbit-artifactory-cleanup` — Purges stale artifacts from Trellix Artifactory.
- `orbit-av-dat-cache` — Pre-populates AV signature DAT files on build nodes (consumed by `orbit avscan`).
- `orbit-iis-log-reports` — IIS log parsing for Windows Jenkins servers.

### Remote-only — Examples / hello-world
- `orbit-hello-world-dot-net` — Sample .NET app for testing pipeline-common.
- `orbit-tester`, `orbit-test-jobs`, `orbit-wrapper-version-validation`, `Test_Orbit`, `TestOrbit`, `pdsval-orbit-testing` — Various test fixtures / sample jobs.

### Remote-only — Other
- `orbit-builder-utilities` — Shared helper scripts for build teams.
- `orbit-documentation` — Source for `docs.orbit.corp.entsec.com`.
- `ecm_to_orbit_migration` — One-shot migration tooling (eCM → Orbit).
- `radar-uploader` — Bulk ingestion into Radar API (out-of-band feeder).

### Archived (do not use)
`admin-jobs`, `jenkins-server`, `jqc`, `orbit-agent-toolbox`, `orbit-ansible-docker-role`, `orbit-builder-docker`, `orbit-centos7`, `orbit-iac-dockerHost`, `orbit-iac-w2k8`, `orbit-dependency-cache-refresher`, `orbit-docker-ref`, `orbit-monitoring`, `jenkins-nginx`, `orbit-packer-centos-template`, `orbit-performance-test`, `orbit-post-delivery-jobs`, `orbit-provisioning` (the **old** vsphere provisioner — replaced by `orbit-provisioner` for GCP), `Orbit-stressTest`, `orbit-k8s-jenkins-setup-ansible`, `orbit-macc-migration`, `orbit-it-compliance`.

---

## Templates in Orbit — 4 different things share the name

"Template" is overloaded. Disambiguate before any conversation about them.

### 1. `orbit-templates` repo — Jenkinsfile / boilerplate samples
- **What**: A copy-paste pattern library for teams onboarding to Orbit. Lives at `repos/orbit-templates/`.
- **Top-level dirs**: `jenkinsfile-templates/`, `jobTypes/` (build, package, dockerBuild, default, buildAndPackage), `email-templates/` (HTML/CSS/CSV), `test-templates/` (windows.groovy, mac.groovy, linux.groovy), `swid/` (SWIDTAG XML).
- **Lifecycle**: manually maintained; teams fork at onboarding. No runtime consumer.

### 2. vsphere VM templates — `MasterImage` / `Stage` / `Prod` folder hierarchy
- **What**: The actual VMware VM templates that NPS clones to create build-node VMs. Label `w2k22-orbit` resolves to a vsphere template named the same.
- **Three folders represent freshness tiers**:
  - `MasterImage/` — fresh golden image; where new template versions are created.
  - `Stage/` — tested; promoted from MasterImage.
  - `Prod/` — stable, in active use; promoted from Stage.
- **Promotion flow**: build/update in MasterImage → test in Stage → promote to Prod. The `--vsphere-folder {DEV|STAGE|PROD|TEST}` flag on `orbit nps provision-node` selects which tier to clone from.
- **Gotcha** (from Orbit Support Notes Confluence): **physical changes** (HDD increase, RAM change) are NOT auto-replicated through the promotion chain. You have to delete the VM in Stage/Prod and re-promote, otherwise the changes silently fail to propagate.
- **Source**: `orbit_pypeline/lib/nps/provision_node.py` (label + folder go into the `createPod` payload; CDA does the actual vsphere clone).

### 3. Jenkins Kubernetes pod templates — the GCP fast-path
- **What**: Pod templates configured in Jenkins' Kubernetes cloud (Manage Jenkins → Configure System → Kubernetes → Pod Templates). Each binds a label (e.g. `mlos3_latest`) to a container image + `nodeSelector` (e.g. `nodeType=mlos3`).
- **Runtime lookup**: `utils.getCloudTemplateDetails(label)` in `pipeline-common/vars/utils.groovy:1320-1328` queries Jenkins:
  ```groovy
  Jenkins.getInstance().clouds
    .find { it.name == 'kubernetes' }
    .templates
    .find { it.label.split(' ').contains(labelName) }
  ```
- **Decision**: in `node.groovy:37`, if `getCloudTemplateDetails(label)` returns non-null → use Kubernetes pod (fast, GCP-native). Otherwise → fall back to NPS+vsphere.
- **Lifecycle**: live Jenkins config, not versioned artifacts. Updated when K8s node pools change.

### 4. GCP Compute Engine instance templates — for Jenkins servers
- **What**: GCP Instance Template resources (region-scoped) used by `orbit-provisioner` when creating per-product **Jenkins-server VMs** in GCP. Naming convention: `{Name}-{Version}` with dots → hyphens (e.g. `jenkins-master-4-18-0`).
- **Filtering** (`GceTemplateUtils.cs:12-80`): templates must have `name` and `version` labels; templates labeled `deprecated: true` are excluded. In prod environments only `Released` templates are shown; non-prod sees `Snapshots` (all versions).
- **Lifecycle**: built by `orbit-jenkins-master-template-builder` (inferred), versioned semantically, deprecated via label, never deleted.
- **Source**: `repos/orbit-provisioner/Provisioner/Libraries/Gce/impl/GceTemplateUtils.cs`.

### "When you see 'template' in Orbit, which one is it?" — quick decision table

| Context clue | Type |
|---|---|
| Path includes `repos/orbit-templates/` or `jenkinsfile-templates/` | (1) orbit-templates repo |
| Label like `w2k22-orbit`, `osx11p52-x11-orbit`, vsphere `MasterImage`/`Stage`/`Prod` folder | (2) vsphere VM template |
| Mentions `nodeSelector`, container `image`, or `getCloudTemplateDetails()` | (3) Jenkins K8s pod template |
| Named `jenkins-master-X-Y-Z`, `GceTemplateUtils`, `InstancesClient`, `orbit-provisioner` | (4) GCP Instance Template |

### Label → template resolution at runtime (for build nodes)

When a Jenkinsfile calls `buildnode('w2k22-orbit')` or `node('w2k22-orbit')`:

1. **[pipeline-common/vars/node.groovy:34-72]**: `utils.getCloudTemplateDetails(label)` checks Jenkins K8s cloud for a pod template with this label.
2. **If found (GCP K8s path)**: `steps.node(label)` runs the build in a K8s pod from that template. NPS is bypassed entirely. Faster, no vsphere involvement. (Increasingly the default post-4.19.0.)
3. **If not found (NPS path)**: detect OS by label prefix (`w` → Windows, `osx`/`osxarm` → macOS, else Linux), call `pypeline.provisionNode(label, osType, options)` → `orbit nps provision-node ...` → `eportal.../CDAAPI/createPod` → CDA clones the matching vsphere template from `MasterImage`/`Stage`/`Prod`. The same label name `w2k22-orbit` exists in BOTH Jenkins K8s config AND vsphere — they're separate templates for the same logical build environment.

See [[orbit-node-execution#two-agent-dance]] for the full handoff including how Jenkins connects to the resulting node.

---

## orbit-provisioner — what it actually does

This is the C# service that provisions **per-product Jenkins servers** in GCP (post-4.19.0). It is NOT involved in build-node provisioning (which is NPS+CDA via orbit-pypeline).

### Runtime model
- ASP.NET Core 8 background service in a Docker container on GCP.
- Four `MessageListener<T, P>` hosted services, each consuming one RabbitMQ queue: `provision`, `configure`, `destroy`, `restart`.
- Also exposes HTTP POST endpoints (`/image/provision`, `/image/destroy`, `/image/configure`, `/image/reboot`) for manual queueing.
- Serilog → GCP Cloud Logging.

### Queue contract
**Consumes** (from RabbitMQ, posted by `radar-backend/Controllers/ProvisioningController`):
- `provision` → `MachineProvisionRequest` (Name + Version + Active + everything from ConfigureRequest)
- `configure` → `MachineConfigureRequest` (ProductName, ProductId, VMSize, Token, Action)
- `destroy` → `MachineOperationRequest` (Id, VMName, RequestId)
- `restart` → `MachineOperationRequest`

**Publishes back** (HTTP POST to Radar):
- `POST radar.../Provisioning/Success` with `{Id, Status, IP, Operation}`
- `POST radar.../Provisioning/Error` with `{Id, Message, Operation}`

### Provision workflow (GCP)
1. Validate request (ProductName, VMSize, Token, Version).
2. Report `Provisioning` to Radar.
3. Fetch GCP Instance Template by `{Name}-{Version}` (e.g. `jenkins-master-4-19-0`).
4. Create a GCE instance from template via `InstancesClient` (Google.Cloud.Compute.V1), 10-min timeout.
5. Retrieve the private IP from the network interface.
6. Report IP back to Radar.
7. If `Active=true` → queue a `MachineConfigureRequest` on the `configure` queue.

### Configure workflow
1. Get private IP.
2. Gather all secrets: AWS keys, CDA token, signing-service creds, K8s cert/token, LDAP bind creds, JCasc reload token, ECM local cred, etc.
3. SSH (via SSH.NET / `orbit_node_ssh` key) to upload `payload.json` (a serialized `ConfigurationSshPayload`) to the VM.
4. Execute `/home/orbit/configure.py` on the VM — preinstalled script (likely placed by Ansible during template-build) that does the actual Jenkins setup.
5. Report `Configuring` → `Ready` (or error) back to Radar.

### Config sources (`appsettings.json` + Radar dynamic config)
- GCP: `GcpProjectId` (e.g. `svc-orbit-dev-11`), `GcpZone`, `GcpRegion`.
- AMQP: `AmqpUrl`.
- Radar: `RadarUrl`, `RadarToken`.
- AWS: `AwsAccessKey`, `AwsSecretKey` (forwarded to Jenkins VM).
- K8s: `KubernetesToken`.
- LDAP: `LdapBindUsername` / `LdapBindPassword`.
- Many secrets: `JcascReloadToken`, `SigningServiceSecret`, `CdaPassword`/`CdaUsername`, `EcmLocalCred`, `FastsignPassword`, `PypelineArtifactoryToken`, `BmpmServiceAccPassword`.
- SSH: `SshKeyPath`, `SshTimeout` (default 120s — **configure.py must complete within this**), `SshDelaySeconds`.
- Runtime: `MaxRetries`, `OrbitEnvironment`, `ServiceAccountEmail`.
- Plus dynamic Radar config via `GET /BuildConfiguration/GetValue?key=X`.

### Gotchas
- **No vsphere code remains** — pre-4.19.0 vsphere provisioning is gone from the repo. If you need to re-add vsphere support, expect a significant refactor (no `IProvisioner` abstraction).
- **Template naming is strict** — `{Name}-{Version}` with dots-to-hyphens. `jenkins-master` + `4.18.0` → `jenkins-master-4-18-0`. Mismatch = template not found = provision fails.
- **No retry logic** — exceptions bubble up to the Radar error callback. Operator-driven recovery.
- **`Active=false` leaves VMs unconfigured** ("StandBy"). Useful for pre-staging but easy to forget — a second `configure` message is required to make the Jenkins instance actually usable.
- **`configure.py` is preinstalled** in the GCP instance template. The provisioner only invokes it; it doesn't ship the script. Origin is `orbit-jenkins-master-template-builder` (inferred — confirm before doing template work).

### What this service does NOT do
- Build node provisioning (NPS+CDA's job, via `orbit-pypeline lib/nps/`).
- Jenkins job CRUD (`radar-backend/BuildSystemJobController`'s job).
- Credential vaulting (AWS Secrets Manager + `radar-backend/CredentialController`).
- Network/DNS/reverse-proxy management (assumed pre-configured; reverse-proxy is in `orbit-reverse-proxy`).
- Jenkins plugin/version management (the `configure.py` on the VM does it).

---

## Build nodes — the fleet

Every Jenkinsfile MUST call `buildnode('<label>') { … }` (Confluence: a `stage('<label>')` will NOT work — Jenkins can't resolve the label).

### Provisioning

- **VMs**: dynamically provisioned by **NPS** (Node Provisioning Service, part of `orbit-pypeline`). Currently hosted in **vsphere, clean lab, VLAN37000**.
- **Docker containers**: provisioned via the Jenkins **Yet Another Docker (YAD)** plugin, hosted on dockerhosts (16 CPU / 32 GB each; resources currently unrestricted but GCP migration will impose per-container limits).
- **Naming convention**: `<OS><version>-[<product>-]orbit`
  - Windows: `w2k22-orbit` (base), `w2k22-epo-orbit`, `w11ARM64-orbit`, …
  - OSX: `osx14p1-x15-orbit`, `osxarm-13p41-orbit` (ARM = Mac Minis)
  - Linux VM: `linux-sles15sp6x64-orbit`, `linux-RHELS9x64-orbit-image-builder`, …
  - "Use Docker containers for Linux unless you really need a VM" (Confluence).
- Full per-VM tool listings: `https://docs.orbit.corp.entsec.com/nodes/<os>/<TEMPLATE_ID>/`
- Full Docker label list lives in **Radar** at `radar.orbit.corp.entsec.com/Admin/Docker`.

### Docker base/slave hierarchy

Two-tier: distro **base** image → **slave** image (Jenkins agent).

- Base example: `artifactory.trellix.com/orbit-docker-local/orbit-base/mlos3:latest-base`
- Slave built FROM base: `…/orbit-base/mlos3:stable-0.0.1`
- Customer images built FROM slave: `…/orbit-slave/mlos3:stable-0.0.1`
- "latest" tag is constantly overwritten — for stability reference `stable-X.Y.Z` (manually promoted in Artifactory).
- Build job: `jenkins.orbit.corp.entsec.com/product/docker/job/Docker/job/orbit_slave/job/orbit_slave_Job`

### Build container proxy

```
HTTP_PROXY = http://proxy.ess.gslb.entsec.com:9090
```
Set in every base image.

---

## Build milestones (Radar promotion states)

Numeric scale 0-525 driving promotion (the validation suite watches these to know when a build is RTQA/RTS/etc.). Full table in Confluence; key inflection points:

| State | Milestone |
|---:|---|
| 0 | THROW-AWAY / OBSOLETE |
| 1–10 | QUEUED → BUILD STARTED → BUILD FAILED |
| 20 | BUILD PASSED |
| 30–50 | Automated unit testing |
| 60–80 | Smoke / functional verification |
| 83–89 | Automated BVT + install validation |
| **100** | **RTQA** — Released To QA (the trigger that hands a build to validation) |
| 180–200 | BVT |
| 210 | ESCROWED |
| 300–310 | PPCT (incl. WHQL Signed) |
| 420 | RC |
| 500 | RTS / RTP / RTW (Released to Support / Point-Products / Web) |
| 525 | RTM (Released to Manufacturing) |

---

## Credentials model (Radar Vault)

Each product's Jenkins/Radar uses a **Vault** in Radar. Standard named credentials:

| Vault key | Type | Used for |
|---|---|---|
| `ghe_trellix_ssh` | username + SSH private key | Cloning from `github.trellix.com` |
| `git_trellix_cred` | username + PAT | GHE branch/PR fetch + webhooks (PAT must have repo+project scopes) |
| `ghe_shared_ssh` | username + SSH private key | `github.com` access |
| `shared_github_api_token` | username + password | `github.com` job types |
| `artifactory_trellix_cred` | username + password | Trellix Artifactory R/W. **Token expires every 1 year** — regenerate via JFrog UI. |
| `artifactory_api_token` | secret string | Used only in `pipeline-common` docker calls (JFrog deprecating API keys). |
| `artifactory_skyhigh_cred` | username + password | Skyhigh artifactory (`artifactory.corp.int.shn.io`) |
| `shiftleft_token` | secret | **Qwiet AI** static analysis (replaces deprecated `cov_local_cred` Coverity creds) |

**Orbit's own service account**: `svc-ghe-orbit-build` — Radar uses this for git tagging on team repos. Teams must grant it write access via Okta group `grp-ud-gh_orbit-svcacct_write`.

"BYOC" in Orbit-speak = **Bring Your Own Credentials** — each team owns its own service accounts and is responsible for tracking them; IT keeps no record.

---

## Infrastructure topology — the full picture

### Control plane (6 GCP VMs)

Orbit's control plane runs on 6 GCP VMs across 3 environments. Each environment has two servers: one radar server (runs Radar + provisioner + RabbitMQ + nginx) and one proxy server (runs orbit-reverse-proxy + memcached). All services are Docker containers on a shared `orbit_network` bridge, managed by systemd unit files. No Kubernetes, no docker-compose.

```
                   Internet / Corp network
                          │
              ┌───────────┴───────────┐
              ▼                       ▼
  ┌─────────────────────┐  ┌─────────────────────┐
  │  Proxy server        │  │  Radar server        │
  │  (jenkins-*.orbit)   │  │  (radar-*.orbit)     │
  │                      │  │                      │
  │  ┌────────────────┐  │  │  ┌────────────────┐  │
  │  │ orbit-reverse- │  │  │  │ radar-proxy    │  │
  │  │ proxy (OpenResty)──────▶│ (nginx)        │  │
  │  │ :80 :443 :9999 │  │  │  │ :80 :443 :8080│  │
  │  └────────────────┘  │  │  └───────┬────────┘  │
  │  ┌────────────────┐  │  │    ┌─────┼─────┐     │
  │  │ memcached       │  │  │    ▼     ▼     ▼     │
  │  └────────────────┘  │  │  radar  radar  orbit- │
  │                      │  │  -back  -cli   provis- │
  │                      │  │   end    ent   ioner   │
  └──────────────────────┘  │    │           │      │
                            │    ▼           ▼      │
                            │  MSSQL    RabbitMQ    │
                            │  (ext)    (local)     │
                            └──────────────────────┘
```

Proxy servers route Jenkins traffic: user → orbit-reverse-proxy → Lua/memcached lookup of product→IP → Jenkins master. Radar servers route Radar/API traffic: radar-proxy (nginx) forwards `/` → client, `/api/` → backend, `/provisioner/` → provisioner, `/rabbitmq/` → management UI.

Full details: [[orbit-delivery]], [[orbit-networking]]

### GCP project mapping

| Environment | GCP Project | Network |
|---|---|---|
| dev + qa | `svc-orbit-dev-11` | 10.17.182.0/24 |
| prod | `svc-orbit-prod-11` | 10.17.183.0/24 |

### Jenkins masters (per-product GCE VMs)

Each product team gets a dedicated Jenkins controller VM in GCP. These are NOT part of the 6 control-plane VMs — they're dynamically provisioned by `orbit-provisioner` from GCE instance templates baked by `orbit-jenkins-master-legacy`. All masters are path-multiplexed under shared hostnames (`jenkins.orbit.corp.entsec.com/product/<name>/`).

Full details: [[orbit-jenkins-masters]]

### Build nodes (ephemeral)

Build nodes are ephemeral — provisioned per-build, destroyed after. Two paths:
- **K8s pods** (fast path): Jenkins kubernetes-plugin pod templates on GKE/EKS clusters, using Docker images from `orbit-docker`
- **NPS VMs** (legacy path): Full VMs cloned from vSphere/GCP templates via ePortal/CDA

Label resolution: `node.groovy` checks K8s pod templates first → if match, use K8s; otherwise fall back to NPS. See [[orbit-node-execution]], [[orbit-nps-internals]].

### K8s clusters

Terraform-managed hybrid clusters in GCP. vSphere master nodes (legacy) + GCP worker nodes. ARM builds via AWS EKS.

Full details: [[orbit-k8s-clusters]]

---

## IaC layer map — which tool manages what

| Tool | Manages | Repos |
|---|---|---|
| **Terraform** | K8s cluster infrastructure (GCP node pools, networking, firewall rules) | `orbit-k8s-clusters-terraform` |
| **Packer** | Golden VM images — Jenkins masters (GCE) and build-node templates (vSphere) | `orbit-jenkins-master-legacy`, `PDS-templates` |
| **Ansible** | Control-plane deployment (radar, provisioner, proxy), Jenkins master OS config, VM template provisioning, K8s cluster bootstrap | `orbit-delivery`, `orbit-jenkins-master-legacy`, `orbit-ansible-template-configuration`, `orbit-k8s-clusters-terraform` |
| **Docker** | Build-agent container images (49 OS variants), control-plane services (all containers) | `orbit-docker`, `orbit-delivery` |
| **systemd** | Container lifecycle on control-plane VMs (start/stop/restart) | `orbit-delivery` (`.service.j2` templates) |
| **JCASC** | Jenkins master configuration (auth, credentials, K8s clouds, shared library) | `orbit-jenkins-master-legacy` (templates), `orbit-ansible-template-configuration` (Python scripts) |

### Image baking pipeline

```
PDS-templates (Packer)     → vSphere VM templates for build nodes
orbit-docker (Dockerfiles) → Docker images for K8s pod builds
orbit-jenkins-master-legacy (Packer) → GCE images for Jenkins masters
```

### Deployment pipeline

```
orbit-delivery (Ansible)   → control plane (6 VMs: Radar, provisioner, proxy)
orbit-provisioner (runtime)→ per-product Jenkins masters (GCE VMs)
NPS via orbit-pypeline     → per-build nodes (vSphere VMs or K8s pods)
```

---

## Orbit self-delivery

Orbit deploys its own control plane via `orbit-delivery` — an Ansible playbook run from Jenkins. A single `ansible-playbook` command with `--limit` targeting per-env, per-role scope (e.g., `qa:&radar_servers`).

Secrets: Ansible Vault per-env → `.ansible-vault-pass` from Jenkins `local_admin` credential → env vars injected into container `.env` files.

No rollback mechanism — redeploy with previous version numbers. Cleanup role prunes old images after each deploy.

Full details: [[orbit-delivery]]

---

## Observability

Monitoring coverage is thin. Primary mechanism is GCP Cloud Ops Agent on all control-plane VMs and Jenkins masters — structured log aggregation + host metrics to GCP Cloud Monitoring. No custom dashboards, no alerting, no Grafana. Jenkins has monitoring/prometheus/influxdb/graphite/logstash plugins installed but unconfigured. NPS has a separate Splunk integration.

Full details: [[orbit-observability]]

---

## Cloud / migration map (as of 2025-10-28)

| Service | Cloud |
|---|---|
| AVScan | AWS |
| Signing | AWS |
| Whitelisting | AWS |
| Secrets Manager (shared) | AWS |
| Build Nodes (Windows) | GCP (via NPS) |
| Build Nodes (Linux) | GCP (via NPS) + AWS Graviton (RHEL / Amazon Linux) |
| Build Nodes (OSX) | On-prem / GCP (TBD) |
| K8s Cluster | GCP / AWS (terraform + ansible) |
| Radar backend + client | GCP |
| Radar DB | GCP |
| Jenkins Servers | **GCP (4.19.0)** — provisioned by orbit-provisioner 2.0.0 |

This list is from Confluence; check the latest "Orbit Migration to GCP" page if dates matter.

---

## Release cadence

- Major Orbit versions every few weeks (4.17 → 4.18 → 4.19 trend across early 2026).
- Each release has both a **PDS** "Orbit X.Y.Z Release Notes" page (public) and a **PDSI** "Orbit Release X.Y.Z - Testing Document" page (Deepanshu authors most of these).
- Components carried per release: `orbit-provisioner`, `Orbit Jenkins` (the platform), `Radar`, `Pipeline common`, `Orbit pypeline`. Their versions decoupled per release.
- Hotfixes are tagged `HF` (e.g. "Orbit Release HF 4.18.2") and run a slimmer validation pass.

## 4.19.0 highlights (current/upcoming)

From the release notes:
- Jenkins servers provisioned in **GCP** (provisioner 2.0.0)
- Graceful Jenkins server deletion implemented
- Jira integration **removed**
- Product admins can disable their own product
- Component versions: provisioner 2.0.0, Jenkins 4.19.0, Radar 4.39.0, pipeline-common 2.37.0

---

## External integrations / "edges"

- **Artifactory**: `artifactory.trellix.com` (Trellix) and `artifactory.corp.int.shn.io` (Skyhigh) — both feed Radar.
- **CDA**: Cloud Deployment API, downstream of Radar — listens for build records and pulls artifacts to deploy.
- **Qwiet AI** (`app.shiftleft.io`): static analysis, replacing Coverity. Tokens named `<team>_ci_token`.
- **AVScan**: AWS-hosted antivirus scan during builds (`orbit_pypeline/avscan/`).
- **Signing**: AWS-hosted signing service. Cert TTL is being shortened for security (see AMC-30914).
- **External (non-Jenkins) build systems** can POST build records to Radar via `/v1/api/Build/BuildRecords` and `/v1/api/build/create` (sample code in the diagrams Confluence page).

---

## Inter-repo / inter-service communication — who talks to whom and how

Every directed edge in the Orbit runtime, with its transport, auth, and sync/async character. See [[orbit-credentials]] for credential details.

### Adjacency table

| Source | Destination | Channel | Auth | Sync/Async | Notes |
|---|---|---|---|---|---|
| Jenkins controller | radar-backend | REST (HTTPS) | JWT (`orbit_radar_cred`) | sync | All `radar.*()` Groovy calls; runs inside pypeline-container agent |
| Jenkins controller | GHE | git over SSH | `ghe_trellix_ssh` | sync | SCM checkout (incl. `OrbitTempCheckoutDirectory`) |
| Jenkins controller | Artifactory | HTTPS | Basic auth (`artifactory_trellix_cred`) | sync | Upload/download artifacts |
| Jenkins controller | build node | SSH (Unix) / `:9092` HTTP (Win) | `orbit_node_ssh` or JNLP secret | sync | See [[orbit-node-execution#connection-mechanism-per-os]] |
| Jenkins controller | ePortal/CDA | REST (HTTPS) **via pypeline** | Basic auth (`CDA_USERNAME`/`CDA_PASSWORD`) | sync polling | NPS `createPod` + `getJobStatus` polling |
| pipeline-common | orbit-pypeline | JSON request/response file bridge | env vars (`RADAR_TOKEN`, `CDA_*`, `ARTIFACTORY_*`) | sync | `orbit http --request-file X --response-file Y` is the universal channel |
| pipeline-common | radar-backend | indirect via orbit-pypeline `http` | as above | sync | Groovy calls `radar.*()` → builds request file → `orbit http` |
| orbit-pypeline | radar-backend | REST (HTTPS) | JWT or basic (env-controlled by `RADAR_ACCOUNT`) | sync | `orbit radar *` subcommands; direct calls without Groovy |
| orbit-pypeline | ePortal/CDA | REST (HTTPS) | Basic auth (`CDA_USERNAME`/`CDA_PASSWORD`) | sync polling | NPS provision flow |
| orbit-pypeline | Artifactory | HTTPS (pip from `pds-pypi-virtual` index) | Basic auth | sync | Self-bootstrap: `pip install orbit-pypeline==X.Y.Z` on node |
| orbit-pypeline | AWS Secrets Manager | boto3 | IAM role (EC2/GKE metadata) | sync | Signing service credential lookups |
| orbit-pypeline | signing services | REST (HTTPS) | LDAP or service token | sync | `orbit signing sign-file` → cloud signing or fs_client |
| radar-backend | MSSQL | TDS (TCP 1433) | SQL login / Windows auth | sync | All persistence via EF Core |
| radar-backend | AWS Secrets Manager | C# AWS SDK | IAM role | sync | Every `Credential/*` request hits AWS SM live (no cache) |
| radar-backend | Jenkins controller | REST | Jenkins API token | sync | `Build/ConsoleLog` proxy, `BuildSystemJob/*` CRUD, `Server/RunScript` |
| radar-backend | RabbitMQ | AMQP (TCP 5672) | basic (publisher) | **async** | Publishes Provision/Configure/Destroy/Restart messages |
| radar-backend | orbit-provisioner | n/a (indirect via RabbitMQ) | — | async | Never direct |
| orbit-provisioner | RabbitMQ | AMQP | basic (consumer) | **async** | One `MessageListener<T,P>` per queue |
| orbit-provisioner | radar-backend | REST (HTTPS) | JWT (`svc-orbit-radar` basic, inferred) | sync | Callbacks: `POST /Provisioning/Success` and `/Error` |
| orbit-provisioner | GCP Compute Engine | Google.Cloud.Compute.V1 (gRPC) | GCP service-account key | sync | Create/destroy Jenkins-server VMs |
| orbit-provisioner | freshly-created Jenkins VM | SSH (Renci.SshNet) | service-account SSH key | sync | Upload `payload.json` + run `/home/orbit/configure.py` |
| orbit-provisioner | CDA | REST | CDA basic auth | sync (inferred) | Fetches CDA creds during configure |
| orbit-provisioner | Signing service | REST | (inferred) | sync | Fetches signing-service secret during configure |
| orbit-provisioner | Kubernetes API | REST | bearer token (`KubernetesToken`) | sync | Cluster operations |
| radar-client | radar-backend | REST (HTTPS) | JWT (`AuthToken` cookie, `Domain=.orbit.corp.entsec.com`) | sync | Every UI action |
| radar-client | Jenkins controller | n/a | — | — | **Never direct** — always proxied via radar-backend's `Build/ConsoleLog` |
| CDA (downstream) | radar-backend | REST polling | service token | sync polling | Polls for RTQA builds (state 100); pulls artifacts |
| Validation (orbit-validation, ProTeTo) | radar-backend | REST | service tokens | sync | Polls for RTQA + posts test results via `/Test`, `/InterOp` |

### Auth channel summary

| Channel kind | Where credential lives | Example |
|---|---|---|
| Jenkinsfile cred lookup | Jenkins credential store (backed by AWS SM via plugin) | `withCredentials([usernamePassword(credentialsId: 'artifactory_trellix_cred', ...)])` |
| orbit-pypeline → Radar | env var `RADAR_TOKEN` (set from Jenkins `withCredentials`) | every `orbit radar *` |
| Service-to-service callback | basic auth, secret in appsettings | orbit-provisioner → Radar `/Provisioning/Success` |
| Message queue | basic auth in connection string | radar-backend → RabbitMQ |
| GCP/AWS | IAM role / SA key | orbit-provisioner → GCE, radar-backend → AWS SM |
| SSH | key (per-credential) | Jenkins → Unix node, orbit-provisioner → Jenkins VM |
| JNLP (Windows) | per-session secret | controller → Windows build node via `:9092` |

### Sync vs async — the critical distinction

The whole system is sync REST except for one async hop: **radar-backend → RabbitMQ → orbit-provisioner**. That async boundary is why Jenkins-server provisioning takes a roundtrip — Radar publishes a request and waits for the `/Provisioning/Success` or `/Error` callback. Build-node provisioning (NPS) is sync polling — pypeline blocks on `getJobStatus` until the pod is ready or the 10-min timeout fires.

### Critical-path dependencies

If any of these go down, builds break:
- **radar-backend** — every build's first action is a Radar call; no graceful degradation
- **AWS Secrets Manager** — every credential read hits it live; no cache
- **ePortal/CDA** — required to provision NPS build nodes (only the K8s pod-template fast-path bypasses it)
- **Artifactory** — pypeline self-installs from here on every fresh node

Non-critical (build can survive degraded):
- Signing services — only stage('Signing') breaks
- radar-client UI — backend keeps working

### Observations / gotchas

1. **The file-bridge between Groovy and Python (`orbit http --request-file ... --response-file ...`) is fragile** — Jenkins blocks on file I/O. If the disk fills or perms are wrong, builds hang until the surrounding `timeout()` fires. Look at `${WORKSPACE}/.orbit/http-*` on a stuck build.
2. **radar-client never talks to Jenkins directly** — all paths go through radar-backend (single audit point, but also a single SPOF).
3. **No circuit breaker on radar-backend outage** — first Radar call in Groovy fails, build dies. No retry/fallback in pipeline-common.
4. **`NETRC` is explicitly unset** by `orbit_pypeline/__init__.py` to prevent the `requests` library from reusing Jenkins' Artifactory `.netrc` on user-API calls — credential-leak prevention. Worth auditing for other env-var leaks.
5. **The RabbitMQ async boundary** is the only place messages can pile up. If orbit-provisioner is down, provision requests queue indefinitely — no DLQ visible in our code; ack semantics not fully traced.

---

## NPS → CDA → Radar — the actual provision sequence (observed from a live run)

When a Jenkinsfile calls `buildnode('osx11p52-x11-orbit') { ... }`, here's the wire sequence:

1. **Pre-flight on Jenkins master** (via `withCredentials` + `pypeline.executeOnJenkinsServer`):
   - `GET radar.../v1/api/BuildConfiguration/GetValues` (uses `orbit_radar_cred`)
   - `GET radar.../v1/api/GithubInstance/getAll`
2. **Schedule on the pypeline container** (`pypeline-XXXXX` agent provisioned from template `pypeline`):
   - `provisionNode()` runs `orbit nps -E prod provision-node --label <label> --product-name <prod> --vsphere-folder PROD --os <os>`
   - Pypeline GETs `radar.../v1/api/buildconfiguration/GetValuesForGroup?group=ORBIT_PYPELINE` + `radar.../v1/api/CostCenter/get?productShortName=<prod>`
   - POST to **ePortal**: `eportal.corp.entsec.com/Services/Provisioning/CDAAPI/createPod` with `Config_Id`, `Machine_Changes`, `Cost_Center_Info`, `PUBLIC_KEY`. Returns a `JobGuid`.
   - Polls `eportal.../CDAAPI/getJobStatus?JobGuid=<guid>` until pod is ready (typically minutes — OSX seen at ~7min).
   - `GET eportal.../Metrics/CDAStatus/getPodBuildJsonForJob?JobId=<guid>` returns node IP + name.
3. **Now on the provisioned node** (`<hex>-<env>-<label>-<product>-<YYYYMMDD>`):
   - `POST radar.../v1/api/Build/BuildRecord` → returns `BuildRecordID` (this is the integer Radar uses everywhere downstream)
   - `POST radar.../v1/api/bom/Bom` with `BomType: "BuildSystem Environment"`, `BuildSystem: "Orbit"`, `BuildSystemVersion: "Pipeline-common-<ver>"`
   - `POST radar.../v1/api/Build/BuildMilestone` with `BuildMilestone: "Build started"`, `Username: "svcacct-orbit-build"`
   - `POST radar.../v1/api/Build/Node` recording `nodeName`, `jobGuid`, `nodeLabel`
   - For SCM-driven jobs: clones into `OrbitTempCheckoutDirectory` first to grab the Jenkinsfile, then `POST radar.../v1/api/bom/CodeExport` with `ScmType`, `ScmCommit`, `ScmBranch`, `ScmUrl`.

Cost-center note: if the trigger is a service account (e.g. `svc-pdsval-test`) with no Okta user mapping, pypeline emits `Could not find the user info` and defaults `Cost_Center` to `53939` (Enterprise Shared Services / Enterprise Products). Cosmetic; not a failure.
