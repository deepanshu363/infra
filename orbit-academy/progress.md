# Orbit Academy — Progress Tracker

## Mission

Make orbit-academy the **gold standard** for understanding Orbit — so comprehensive and authentic that anyone who reads it gains what would otherwise take years of hands-on experience. Every claim grounded in actual source code, every flow traced through real implementations.

## Phases

- **Phase 1** (COMPLETE): Conceptual foundations — 13 learning files written from knowledge base files.
- **Phase 2** (ACTIVE): Source-code deep dives — read every repo, trace real call chains, enrich academy with code-grounded content.
- **Phase 3** (FUTURE): Integration traces + polish — end-to-end cross-repo flows, synthesis, final review.

---

## Phase 1 — Complete

All 13 foundation files written. Cross-references verified. 6 factual errors corrected (milestone numbers, RTS definition, radar-client paths, missing links).

| # | Topic | File | Status |
|---|-------|------|--------|
| 0 | Foundational Concepts | `00-foundations.md` | DONE |
| 1 | The Orbit Universe | `01-orbit-overview.md` | DONE |
| 2 | Jenkins Multi-Tenancy | `02-jenkins-multi-tenancy.md` | DONE |
| 3 | Build Node Provisioning | `03-build-node-provisioning.md` | DONE |
| 4 | The Two-Agent Dance | `04-two-agent-dance.md` | DONE |
| 5 | Networking | `05-networking.md` | DONE |
| 6 | Radar Backend | `06-radar-backend.md` | DONE |
| 7 | Complete Build Lifecycle | `07-build-lifecycle-e2e.md` | DONE |
| 8 | pipeline-common | `08-pipeline-common.md` | DONE |
| 9 | Credentials & Security | `09-credentials-security.md` | DONE |
| 10 | Self-Deployment | `10-self-deployment.md` | DONE |
| 11 | Kubernetes | `11-kubernetes.md` | DONE |
| 12 | System Design Synthesis | `12-system-design-synthesis.md` | DONE |

---

## Phase 2 — Source-Code Deep Dives

### How sessions work

1. Pick up the next `TODO` ticket below.
2. Read the specified repo(s) — actual source code, not just knowledge files.
3. Create/update the specified academy files with code-grounded content (real function names, exact call chains, code snippets, file:line references).
4. Mark the ticket `DONE` and update the session log at the bottom.
5. Also update `.claude/knowledge/` if non-obvious discoveries are made.

### Depth Standard — DevOps / Infra / Provisioning Tickets

Applies to **T15, T19, T20, T21, T22**. Every mechanism in these tickets must be documented at three layers:

| Layer | What it means | Output |
|-------|--------------|--------|
| **Basic** | What it does, in one sentence | Conceptual intro paragraph |
| **Intermediate** | How it does it — show the actual code | Code block (Python / C# / Ansible YAML / Terraform HCL / Dockerfile / Groovy) with every line explained inline as a comment or in a table beneath it |
| **Advanced** | Why it was built this way | Design rationale, the constraint or trade-off it solves, edge cases, known failure modes |

**Rules**:
- Never stop at the conceptual level. If you describe a mechanism, you must show the code that implements it.
- For every class, method, or Ansible task: paste the real code from the repo, then explain what each line/block does and why.
- Node configuration settings must always include: what the setting is, how it is applied (what code or tool sets it), and what breaks if it is absent or wrong.
- Use a **Basic → Intermediate → Advanced** heading structure within each section of the learning file.

---

### Repo inventory

18 repos, grouped by domain. File counts are source files only (no generated/vendor).

| Repo | Language | Files | Domain | Ticket(s) |
|------|----------|-------|--------|-----------|
| `pipeline-common` | Groovy | 108 | Orchestration | T13, T14 |
| `orbit-pypeline` | Python | 172 | CLI / Execution | T15 |
| `radar-backend` | C# (.NET) | 891 | System of Record | T16, T17 |
| `radar-client` | TypeScript/React | 1162 | UI | T18 |
| `orbit-provisioner` | C# (.NET 8) | 92 | Infra / Provisioning | T19 |
| `PDS-NPS` | C# (.NET) | 567 | Infra / Provisioning | T19 |
| `orbit-jenkins-master-legacy` | Ansible/Packer/Python | 49 | Jenkins Infra | T20 |
| `orbit-jenkins-plugins` | Java | 1 | Jenkins Infra | T20 |
| `orbit-docker` | Dockerfile/Shell | 16 | Jenkins Infra | T20 |
| `orbit-delivery` | Ansible/Shell | 61 | Deployment | T21 |
| `orbit-reverse-proxy` | Nginx/Shell | 10 | Deployment | T21 |
| `orbit-k8s-clusters-terraform` | Terraform | 30 | Deployment | T21 |
| `orbit-templates` | Groovy | 9 | Templates | T22 |
| `PDS-templates` | Config | 3 | Templates | T22 |
| `orbit-node-changes` | — | 0 | Config | T22 |
| `orbit-ansible-template-configuration` | Ansible | 16 | Config | T22 |
| `orbit-validation` | Groovy/Python | 123 | Validation | T23 |
| `pdsValidation` | Python | 379 | Validation | T23 |

---

### Tickets

---

#### T13: pipeline-common — The Orchestration Brain (Part 1: vars/)
**Status**: DONE
**Repos**: `pipeline-common`
**Focus**: Read every file in `vars/*.groovy`. These are the shared pipeline steps that every Orbit build uses. Trace the complete call chain for a build: `node()` → `radar()` → `stage()` → `signing()` → `delivery()` → `notify()`.

**What to investigate**:
- `vars/node.groovy` — the provisioning decision tree (K8s vs NPS), timeout logic, the 24h ceiling, KeepFailedNode, teardown
- `vars/radar.groovy` — BuildProfile creation, every Radar API call, milestone management, BuildStep tracking
- `vars/pypeline.groovy` — executeOnJenkinsServer vs executeOnNode, the HTTP bridge, provisionNode/connectNode/releaseNode
- `vars/stage.groovy` — catchError wrapping, timeout defaults, ON_ERROR modes, retry logic
- `vars/signing.groovy` — cert resolution, dualSigning, sign types, cloud vs on-prem path
- `vars/artifacts.groovy` + `vars/delivery.groovy` — Artifactory upload, SHA-256, BOM recording
- `vars/bom.groovy` — BOM types, initBOM, scmBOM, lockBom
- `vars/notify.groovy` — email DL resolution, template system
- `vars/git.groovy` — gitClone, gitMain, LFS handling, OrbitTempCheckoutDirectory
- `vars/buildKPIs.groovy` — parallel compile + Bullseye, QwietAI integration
- Every other `vars/*.groovy` — agent, utils, jenkins, request, etc.

**Academy output**:
- Deep rewrite of `08-pipeline-common.md` — replace conceptual descriptions with actual code structure, real function signatures, exact call chains
- Enrich `07-build-lifecycle-e2e.md` — add the actual Groovy call chain for each phase
- Create `learning/13-pipeline-vars-deepdive.md` — complete catalog of every vars/ step with code examples, parameters, return values, and "when you'd use this"

**Done when**: Every `vars/*.groovy` file has been read. Academy files show real function signatures and call chains, not just descriptions.

---

#### T14: pipeline-common — The Backing Classes (Part 2: src/)
**Status**: DONE
**Repos**: `pipeline-common`
**Focus**: Read `src/com/mcafee/orbit/**/*.groovy`. These are the backing classes that the `vars/` steps use. Understand the object model that holds build state.

**What to investigate**:
- `Build.groovy` / `BuildInternals.groovy` — the BuildProfile object, what state it carries
- `Configuration/BuildConfiguration.groovy` — how Radar config maps to build env vars
- `Configuration/BuildHierarchy.groovy` — product/component/version hierarchy
- `Artifact/*.groovy` — upload/download/stash abstractions
- `Store.groovy` (if exists) — the global state container
- `Utils/` — utility classes used across steps
- How `vars/` steps reference these `src/` classes (the import/instantiation pattern)

**Academy output**:
- Create `learning/14-pipeline-internals.md` — class hierarchy, BuildProfile anatomy, how state flows through a build
- Update `08-pipeline-common.md` with class relationship diagram

**Done when**: The `src/` tree is mapped. The BuildProfile object and its lifecycle are documented with actual field names.

---

#### T15: orbit-pypeline — The CLI That Does The Work
**Status**: DONE
**Repos**: `orbit-pypeline`
**Focus**: Read the Python CLI architecture. This is the tool that runs on every build node — it's what actually talks to NPS, signs files, scans for viruses, and bridges HTTP calls.

**What to investigate**:
- `orbit_pypeline/main.py` — CLI entry point, subcommand dispatch (click/argparse?)
- `lib/common/` — auth, config, env, machine detection, OS detection
- `lib/nps/` — provision_node, connect_node, release_node, helpers (createPod payload construction)
- `lib/radar/` — the 30+ `orbit radar` subcommands, how they map to Radar API
- `lib/signing/` — sign-file flow, cloud vs fs_client, cert resolution
- `lib/avscan/` — scanner architecture, scan-workspace vs scan-build vs scan-location
- `lib/http/` — the HTTP bridge (request/response JSON contract)
- `lib/artifactory/` — credential management, request handling
- `lib/aws/` — secrets.py (Vault/AWS SM integration)
- `__init__.py` — the NETRC unset, venv bootstrap logic
- How the `/usr/local/orbit/pypeline/orbit` shell wrapper bootstraps the venv

**Code Depth Requirements** (see Phase 2 Depth Standard):
- **CLI entrypoint**: Show the actual `@click.group` / `@click.command` decorators and the full subcommand dispatch tree. Explain how `orbit http`, `orbit radar`, `orbit nps`, `orbit sign`, `orbit avscan` are registered and invoked.
- **executeOnJenkinsServer vs executeOnNode split**: Show the Python code that decides which lane to use (env var checks, `master` flag). Explain what would happen if a node-side command ran on the Jenkins server instead.
- **HTTP bridge contract**: Show the actual Python code in `lib/http/` that writes the request JSON file. Include the real JSON schema (`url`, `method`, `headers`, `body`, `timeout`, `retries` fields). Show the code that reads the response JSON and propagates errors.
- **NPS provision_node**: Show the full Python dict that becomes the `createPod` HTTP payload — every key/value with a comment on what it controls (OS image, CPU, RAM, label, pod-reuse flag, credential set, lease duration).
- **AWS Secrets Manager**: Show the `boto3` call chain in `lib/aws/secrets.py` — `boto3.client('secretsmanager', region_name=...)`, `get_secret_value(SecretId=...)`, JSON parse. Explain why AWS SM rather than Vault directly, and how the service account IAM role is scoped.
- **Node bootstrap sequence**: After "VM is ready", show the exact steps (shell commands or Python) that run before the first build step: venv activation, `orbit` CLI path resolution, NETRC file setup, Jenkins agent JAR launch command.

**Academy output**:
- Create `learning/15-orbit-pypeline-deepdive.md` — CLI architecture, command tree, and for each subcommand: what it does (Basic), the actual Python code implementing it (Intermediate), design rationale and failure modes (Advanced)
- Enrich `03-build-node-provisioning.md` with the `createPod` payload from actual Python code (every field annotated)
- Enrich `04-two-agent-dance.md` with the actual Python code paths for master-side vs node-side execution, showing the env var gate

**Done when**: Every `lib/` module is understood. The CLI dispatch, auth model, and each subcommand's internal flow are documented with actual code shown and explained. The `createPod` payload is fully annotated.

---

#### T16: radar-backend — The Data Model (Part 1: Entities + Core)
**Status**: DONE
**Repos**: `radar-backend`
**Focus**: Read the C# entity model and core infrastructure. Radar is the system of record — understanding its data model is essential.

**What to investigate**:
- Entity/model classes — BuildRecord, BuildMilestone, BuildStep, BOM, Product, Component, ComponentConfig, BuildSystemJob, etc.
- Database context (EF Core or Dapper?) — how entities map to tables
- The relationship graph: Product → Component → ComponentConfig → BuildSystemJob → BuildRecord → BuildStep/BOM/BuildMilestone
- Enums: BuildMilestoneState, BuildStepStatus, BomType, JobType, etc.
- DTOs and mapping (AutoMapper? manual?) — what the API returns vs what's stored
- Middleware: auth, logging, error handling
- `Startup.cs` / `Program.cs` — service registration, DI setup

**Academy output**:
- Deep rewrite of `06-radar-backend.md` — replace conceptual entity list with actual C# class hierarchy, field names, relationships
- Create `learning/16-radar-data-model.md` — the complete entity relationship diagram, every enum, every FK relationship, with code refs

**Done when**: Every entity class is read. The ER diagram is accurate. Enum values match reality.

---

#### T17: radar-backend — Controllers & Business Logic (Part 2)
**Status**: DONE
**Repos**: `radar-backend`
**Focus**: Read the API controllers and service layer. Understand the business logic behind every endpoint.

**What to investigate**:
- `Controllers/` — every controller, grouped by responsibility. Match to [[radar-api]]
- `Services/` — business logic layer. What validation/transformation happens between controller and DB
- The BuildMilestone state machine — what transitions are allowed, what triggers them
- BOM lifecycle — create → add entries → lock → what happens on lock
- Signing configuration resolution — how cert/config/type maps to a signing service URL
- Product/Component CRUD — how the hierarchy is managed
- BuildSystemJob management — how jobs are registered and linked to components

**Academy output**:
- Create `learning/17-radar-api-deepdive.md` — controller-by-controller walkthrough with endpoint signatures, business rules, error conditions
- Enrich `06-radar-backend.md` with the milestone state machine (actual transition logic from code)

**Done when**: Every controller is read. The milestone state machine is documented from actual code. Business rules (validation, auth checks) are captured.

---

#### T18: radar-client — The User Interface
**Status**: DONE
**Repos**: `radar-client`
**Focus**: Read the TypeScript/React UI. Understand how users interact with Radar and how the UI maps to the backend API.

**What to investigate**:
- Project structure — src/redux/slices/, src/redux/epics/, src/components/, src/pages/
- Redux state shape — what slices exist, what state they hold
- Epics (RxJS) — how side effects work, API call patterns
- Key pages: Build detail, Product dashboard, BOM view, Milestone history, Job configuration
- API client layer — rxjs/ajax wrappers, auth token handling
- The UI → API mapping — which UI action triggers which backend endpoint
- Type definitions — how the frontend types match/differ from backend DTOs

**Academy output**:
- Create `learning/18-radar-ui.md` — React architecture, state management, key user workflows, UI→API mapping
- Enrich `06-radar-backend.md` with the UI perspective (what users see at each milestone)

**Done when**: The Redux state shape is mapped. Key user workflows are traced from click → epic → API → state update → render. The UI→API mapping is documented.

---

#### T19: orbit-provisioner + PDS-NPS — Provisioning Layer
**Status**: DONE
**Repos**: `orbit-provisioner`, `PDS-NPS`
**Focus**: Read the two provisioning services. orbit-provisioner creates Jenkins masters (GCP VMs). PDS-NPS creates build nodes (the actual VMs/containers that run builds).

**What to investigate**:
- **orbit-provisioner**:
  - AMQP consumer — which library (MassTransit / RabbitMQ.Client / Azure Service Bus?), the consumer class name, the message type it subscribes to, the handler method signature
  - GcpProvisioner — the `Instance` object construction: machine type, disk size, network interface, service account, startup metadata, labels. The `InstancesClient.InsertAsync()` call and how it waits for the operation to complete.
  - State machine — actual C# enum values for provisioner states; which class owns the state; what triggers each transition
  - configure.py — the full Python script: what it reads from GCE instance metadata, the SSH connection retry loop (how many retries, interval, timeout), the Ansible command it builds and runs, how it injects credentials into the new Jenkins master
  - Error handling — what happens when GCP returns an error; how configure.py handles SSH timeout; what gets cleaned up
- **PDS-NPS** (567 files):
  - ProvJob entry point — the class that receives a build request and kicks off the chain
  - Cloud provider dispatch — how it decides between vsphere / GCE / K8s; what parameters drive the decision
  - ePortal/CDA createPod — the actual HTTP POST body (every field), the endpoint URL, auth method, and the polling loop (`getJobStatus`) including backoff, max wait, and what "ready" looks like in the response
  - freeLease — when it is called, what HTTP call it makes, what happens if it fails (lease leak)
  - PBJ (Pre-Built Jobs) — the C# logic that checks for a reusable pod: what fields must match, how the pod is "reserved", what the reuse rate is in practice
  - Node OS-level setup — what is baked into the VM image that NPS provisions: orbit user (UID, shell, groups), sudoers line, `/usr/local/orbit/` layout, Python venv path, `orbit` symlink
  - AASDK service — what it is, what calls go through it vs direct ePortal calls
  - K8s pod provisioning path — how the pod spec is built (container image, resource requests/limits, node selector, volumes)

**Code Depth Requirements** (see Phase 2 Depth Standard):
- **AMQP consumer**: Show the full consumer class — `[Consumer]` attribute or interface, the `Consume(ConsumeContext<TMessage> ctx)` method, how the message payload is deserialized, how `GcpProvisioner` is invoked.
- **GCP VM creation**: Show the C# code that builds the `Instance` object and calls `InstancesClient.InsertAsync()`. Annotate every field: what it does, what happens if it's wrong. Show how the code polls the long-running operation (LRO) to completion.
- **configure.py in full**: Show the actual Python — the SSH wait loop, the Ansible subprocess call with its args, the credential injection step. Explain each argument and timeout value.
- **createPod HTTP payload**: Show the exact JSON body sent to ePortal/CDA. Every field annotated: required vs optional, what NPS sets vs what comes from the build request. Show the polling loop with actual sleep/retry values.
- **PBJ reuse logic**: Show the C# code that queries for available pre-built pods and the matching criteria. Explain what "matching" means (label? OS? version?).
- **Node image contents**: Show the Ansible tasks (or Packer provisioner shell commands) that set up the orbit user, sudoers entry, directory layout, and orbit CLI installation. Each task explained — what it does, what it creates on disk, why.
- **K8s pod spec**: Show the actual pod spec construction in C# — container image selection, resource requests (`cpu: "2"`, `memory: "4Gi"`), which volumes get mounted and why.
- **freeLease failure path**: Show the C# code that handles freeLease errors — retry? log only? What the lease leak looks like in practice (GCP cost, orphaned VMs).

**Academy output**:
- Create `learning/19-provisioning-deepdive.md` — structured as: (a) orbit-provisioner internals from Basic (what it does) → Intermediate (AMQP consumer + GCP SDK code annotated) → Advanced (state machine, configure.py, error recovery); (b) PDS-NPS internals same three-layer treatment; (c) node image anatomy — every file and setting on a fresh build node with the code that put it there
- Enrich `02-jenkins-multi-tenancy.md` with the orbit-provisioner AMQP flow and configure.py integration
- Enrich `03-build-node-provisioning.md` with the actual NPS C# code paths and annotated createPod payload

**Done when**: Both provisioning paths are traced through actual code with every line annotated. The node OS-level setup is documented — a reader knows exactly what is on the disk of a fresh build node and which code put it there. State machines are documented from actual C# enums and guard methods.

---

#### T20: Jenkins Infrastructure — Master Image, Plugins, Docker
**Status**: DONE
**Repos**: `orbit-jenkins-master-legacy`, `orbit-jenkins-plugins`, `orbit-docker`
**Focus**: Read how Jenkins masters are built and what Docker images the build nodes use.

**What to investigate**:
- **orbit-jenkins-master-legacy**:
  - Packer HCL — `source "googlecompute"` block: `machine_type`, `disk_size_gb`, `source_image_family`, `network`, `subnetwork`, `service_account_email`, `metadata` (startup-script, ssh-keys). The `build` block: provisioner order, shell commands, Ansible inventory construction.
  - Ansible roles in order — what each role does to the image: `geerlingguy.jenkins` (Java install, Jenkins systemd unit), `orbit` role (orbit user, `/usr/local/orbit/` tree, pipeline-common FSSCM mount), `compliance` role (CIS hardening rules), `agent` role (JNLP agent JAR, SSH key). Show actual `tasks/main.yml` for each.
  - JCASC templates — the Jinja2 templates (`kubernetes.j2`, `credentials.j2`, `shared-libraries.j2`): what variables they receive, how they render. Show the rendered YAML for a real section.
  - configure.py — boot-time script: what GCE metadata keys it reads (`RADAR_URL`, `JENKINS_ADMIN_PASS`, `PRODUCT_ID`, etc.), what it writes to Jenkins' `config.xml` or JCASC YAML, what REST API calls it makes to Jenkins to finalise configuration.
  - Plugin installation — how plugins are installed (plugin-installation-manager-tool? `jenkins-plugin-cli`?), the plugins.txt or plugin catalog format. For the 10 most critical plugins: what they do at build time and what the JCASC config block looks like.
- **orbit-jenkins-plugins**:
  - If custom plugins exist: show the Java class, the extension point it implements (`@Extension`, which Jenkins SPI interface), and why the standard plugin didn't cover the need.
- **orbit-docker**:
  - For each Dockerfile: show actual `FROM`, `RUN`, `COPY`, `ENV`, `ENTRYPOINT` lines. Explain each layer — what it installs, why it's a separate layer, what the size impact is.
  - Init-container (`k8-init-tools`): show exactly how pypeline is copied into the pod — the `COPY` command, the destination path, the volume mount in the pod spec, and the `initContainers` section of the pod template JCASC YAML.
  - Per-label build images: which label maps to which image, how the mapping is configured (JCASC pod template `label:` field), what's pre-installed in each image and why.

**Code Depth Requirements** (see Phase 2 Depth Standard):
- **Packer source block**: Show the complete `source "googlecompute" "jenkins_master"` HCL block. Annotate every field: what it does, what the actual value is, what breaks if it's wrong.
- **Packer build block + provisioner chain**: Show the full `build {}` block. For each provisioner (shell, ansible-local, file), show its `source` and explain what it does to the image at that step.
- **Ansible orbit role `tasks/main.yml`**: Show the full task list for the `orbit` role — user creation task, directory tasks, FSSCM mount task, `orbit` CLI symlink task. Every `name:`, `module:`, `become:`, `when:` explained.
- **JCASC `shared-libraries.j2`**: Show the Jinja2 template and one rendered output. Explain each YAML field (`name`, `defaultVersion`, `retriever.modernSCM`, `scm.git.remote`, `scm.git.credentialsId`) — what Jenkins does with each at startup.
- **JCASC `kubernetes.j2` pod template**: Show the pod template section — `label`, `containers[].image`, `containers[].resourceRequestCpu`, `volumes`, `imagePullSecrets`. Annotate each field.
- **configure.py metadata → JCASC flow**: Show the Python code that reads GCE metadata, builds the JCASC YAML dict, writes it to disk, and triggers `jenkins-reload-jcasc` REST call. Every variable explained.
- **k8-init-tools Dockerfile + pod spec**: Show the Dockerfile AND the corresponding JCASC pod template `initContainers:` YAML. Show how the pypeline volume is shared between init container and main container.

**Academy output**:
- Create `learning/20-jenkins-infrastructure.md` — structured as: (a) Jenkins master image: Packer → Ansible → JCASC, every step with actual code; (b) boot-time configuration: configure.py from metadata read to Jenkins REST API call; (c) Docker image hierarchy: every image, its layers, its role in the build; (d) Plugin landscape: 10 most important plugins with their JCASC config blocks explained
- Enrich `02-jenkins-multi-tenancy.md` with the Packer → configure.py → JCASC rendering flow
- Enrich `11-kubernetes.md` with the init-container pattern (actual pod spec + Dockerfile annotated)

**Done when**: A reader can understand exactly how a Jenkins master VM is built from scratch — every Packer field, every Ansible task, every JCASC block — with actual code shown and explained. Docker image hierarchy is fully mapped with Dockerfiles annotated.

---

#### T21: Deployment & Networking — Delivery, Proxy, Terraform
**Status**: DONE
**Repos**: `orbit-delivery`, `orbit-reverse-proxy`, `orbit-k8s-clusters-terraform`
**Focus**: How the Orbit control plane deploys and how traffic routes.

**What to investigate**:
- **orbit-delivery**:
  - Ansible playbook structure — the 4 plays (`site.yml`? per-component plays?), what host groups they target, the role dependency order
  - Each Ansible role's `tasks/main.yml` — actual task list: `docker_compose` module calls, `template` tasks rendering Docker Compose files, `systemd` tasks, `wait_for` health checks
  - Docker Compose service definitions — actual `services:` YAML: `image:`, `environment:`, `volumes:`, `networks:`, `restart: always`, `healthcheck.test`, `depends_on:`
  - Per-environment versioning — how `dev` vs `qa` vs `prod` differ: variable files, inventory groups, or separate playbooks. How versions are pinned.
  - Secrets flow — how `vault_*` variables flow: Ansible vault file → role `vars/` → Jinja2 template → Docker Compose `environment:` block → container `os.environ`. Show the chain with actual variable names.
  - orbit_network Docker bridge — why it exists (service-to-service discovery by name), how it is defined (`docker_network` task), which services are on it vs external
- **orbit-reverse-proxy**:
  - nginx `nginx.conf` and `conf.d/` files — actual `location /v1/api/ { proxy_pass http://radar:8080; }` blocks. Show every `location` block, `proxy_pass` target, and any `proxy_set_header` lines.
  - TLS — `ssl_certificate` and `ssl_certificate_key` paths, `ssl_protocols` (TLS 1.2? 1.3?), `ssl_ciphers`. How certs are rotated.
  - Upstream timeouts — `proxy_read_timeout`, `proxy_connect_timeout` values and why they matter for long-running Jenkins → Radar calls
  - Auth passthrough — does nginx do any auth (basic auth, mTLS, JWT verify?) or is it pure passthrough?
- **orbit-k8s-clusters-terraform**:
  - GKE cluster `resource "google_container_cluster"` block — every attribute: `initial_node_count`, `node_config.machine_type`, `node_config.disk_size_gb`, `network`, `subnetwork`, `ip_allocation_policy`, `private_cluster_config`
  - Node pools — separate `google_container_node_pool` resources, auto-scaling config (`min_node_count`, `max_node_count`), node labels and taints
  - Terraform state — `backend "gcs"` block, bucket name, state locking mechanism
  - Provider and module versions — what `required_providers` specifies and why pinning matters

**Code Depth Requirements** (see Phase 2 Depth Standard):
- **Ansible `site.yml`**: Show the full playbook — hosts, roles list, any `tags:`, `become:` settings. Explain the play order and why it matters (e.g. network must exist before containers start).
- **Docker Compose service block**: Show the complete `services.radar:` (or equivalent) YAML block. Annotate every field: `image` (registry path), `environment` (why these env vars, what they configure), `volumes` (what's mounted and why write-access matters), `healthcheck` (test command, interval, retries), `networks`.
- **Secrets flow end-to-end**: Show a complete example: `vault_radar_db_password` → Ansible vault file → role `defaults/main.yml` reference → `templates/docker-compose.j2` `{{ vault_radar_db_password }}` → rendered `docker-compose.yml` `RADAR_DB_PASSWORD:` env var → how the app reads it. Explain at each step: who decrypts, when, what file is on disk.
- **nginx location block**: Show every `location` block in the actual nginx config. For the main API proxy: show `proxy_pass`, `proxy_set_header Host`, `proxy_set_header X-Real-IP`, timeout values. Explain what each header does and what breaks without it.
- **Terraform GKE resource**: Show the complete `resource "google_container_cluster"` block. Annotate critical fields: `enable_private_nodes` (why GKE nodes have no public IPs), `master_authorized_networks_config` (which CIDR can talk to the API server and why), `workload_identity_config` (how pods get GCP IAM without key files).
- **orbit_network bridge**: Show the `docker_network` Ansible task and the `networks:` block in Docker Compose. Explain DNS resolution (how `radar` container is reachable by name from the nginx container).

**Academy output**:
- Create `learning/21-infrastructure-as-code.md` — (a) Ansible deployment: every role, the play order, actual task YAML annotated; (b) Docker Compose: full service graph with every field explained; (c) Secrets management: the full chain from Ansible vault to container env; (d) Terraform: GKE cluster definition field-by-field with annotations
- Enrich `10-self-deployment.md` with actual Ansible role task lists and the Docker Compose service graph
- Enrich `05-networking.md` with every nginx location block and the orbit_network bridge explanation

**Done when**: A reader can understand every container that runs in the Orbit control plane, what configuration it gets, where its secrets come from, and how traffic reaches it. Every nginx location block is documented. Terraform cluster definition is fully annotated.

---

#### T22: Templates & Configuration
**Status**: TODO
**Repos**: `orbit-templates`, `PDS-templates`, `orbit-node-changes`, `orbit-ansible-template-configuration`
**Focus**: Template Jenkinsfiles, node configuration, Ansible template config.

**What to investigate**:
- **orbit-templates**: Every Jenkinsfile example — what use case it covers, which pipeline-common steps it calls, every parameter it passes. The `buildNodeLabel` values used — what they mean and how NPS maps them to actual VMs.
- **PDS-templates**: PDS-specific configurations — what differs from the standard templates and why (product-specific overrides, credential sets, artifact paths).
- **orbit-node-changes**: What this repo tracks — is it Ansible, shell scripts, or patch files? What node settings get changed here and what triggers a change (build failure? security patch? new tool version?).
- **orbit-ansible-template-configuration**: This is the most important part — the Ansible playbooks/roles that configure the base VM image NPS provisions. Investigate:
  - The `orbit` user: `useradd` arguments (UID, GID, shell, home dir), the sudoers entry (exactly which commands, `NOPASSWD:ALL` or specific?), why passwordless sudo is needed
  - SSH key setup: which public key is authorized, how it gets there (Ansible `authorized_key` task or cloud-init?), why SSH is the connect method for Linux
  - `/usr/local/orbit/` directory tree: every subdirectory, what each contains, who owns it, what permissions
  - Python venv: which Python version, which packages are pre-installed (`boto3`, `requests`, `click`, etc.), how the venv is activated at build time
  - `orbit` CLI installation: where the binary/script comes from (Artifactory? GCS bucket? baked in image?), how the symlink is created
  - Tool installations: Java (which JDK, which path — this is `javaPath` in agent.groovy), git (version, LFS?), Docker (socket permissions — why orbit user needs Docker group), 7zip, curl
  - Environment variables pre-set in the image (`.bashrc` / `/etc/environment`): which ones, why pre-setting them saves time
  - Security hardening applied: which CIS controls, which ports closed, which services disabled

**Code Depth Requirements** (see Phase 2 Depth Standard):
- **orbit user creation task**: Show the exact Ansible `user:` task — `name: orbit`, `uid:`, `shell:`, `groups:`, `create_home: yes`. Show the `sudoers` template or `lineinfile` task. Explain why passwordless sudo is needed (pypeline runs as orbit but needs to start system services or modify system paths).
- **SSH authorized key**: Show the `authorized_key:` task — which key variable, `exclusive: yes` or `no`. Explain the trust model: who holds the private key that matches this public key, where that private key lives (Vault / JCASC credential?).
- **`/usr/local/orbit/` tree**: Show the `file:` module tasks that create each directory — `state: directory`, `owner: orbit`, `mode: '0755'`. Explain the purpose of each directory.
- **Python venv + orbit CLI install**: Show the `pip:`, `virtualenv:`, or `command:` tasks. Show how the `orbit` symlink is created (`file: state: link, src: /usr/local/orbit/pypeline/venv/bin/orbit, dest: /usr/local/bin/orbit`). Explain why the venv approach (isolation from system Python, pinned dependencies).
- **Java path**: Show which JDK package is installed and to which path — this path appears in `agent.groovy`'s `javaPath` parameter for SSH launchers. Explain why the path must be known at Jenkins controller registration time.
- **Docker socket permissions**: Show the `group:` or `user:` task that adds orbit to the docker group. Explain what goes wrong in a build if this is missing (permission denied on `/var/run/docker.sock`).
- **Template Jenkinsfile annotation**: For each template type (smoke, product, signing, package), show the full Jenkinsfile with a comment block above each line explaining: what pipeline-common step this calls, what parameters are required vs optional, what would happen at runtime if the parameter is wrong.

**Academy output**:
- Create `learning/22-jenkinsfile-patterns.md` — (a) Template gallery: every Jenkinsfile template fully annotated line by line; (b) Node configuration anatomy: every setting on a fresh build node with the Ansible task that sets it, the reason it's there, and what breaks without it; (c) Anti-patterns: common mistakes in Orbit Jenkinsfiles with explanation of why they fail
- Enrich `08-pipeline-common.md` with the template patterns (which steps templates use and with what parameters)
- Enrich `03-build-node-provisioning.md` with the node image anatomy (every pre-installed tool, user, directory from Ansible tasks)

**Done when**: Every Ansible task that configures the build node image is documented with actual YAML shown and explained. A reader can tell exactly what is on disk on a fresh build node, who put it there, and why. Every template Jenkinsfile is annotated line by line.

---

#### T23: Validation Suite — orbit-validation + pdsValidation
**Status**: TODO
**Repos**: `orbit-validation`, `pdsValidation`
**Focus**: Read Deepanshu's own validation repos. Understand what gets tested, how tests are structured, and how validation feeds back into the release process.

**What to investigate**:
- **orbit-validation**:
  - Directory structure — NPS/, MasterJob/, signing/, etc.
  - Jenkinsfile patterns (npsbuild.txt, etc.)
  - What each test category validates
  - trigger_master_builds.py integration
- **pdsValidation**:
  - Python test framework — pytest structure, fixtures, helpers
  - Test categories — what aspects of Orbit they validate
  - Radar integration — how test results map back to build records
  - GChat/notification integration

**Academy output**:
- Create `learning/23-validation-architecture.md` — how validation works, test categories, the feedback loop between validation and release
- Enrich `12-system-design-synthesis.md` with the validation perspective

**Done when**: Both validation repos are mapped. The test-to-release feedback loop is documented.

---

## Phase 3 — Integration & Synthesis (FUTURE)

These tickets become available after all Phase 2 tickets are done.

#### T24: End-to-End Cross-Repo Trace
**Status**: BLOCKED (needs T13-T23)
**Focus**: Trace ONE complete build from git push to artifact delivery, showing which code in which repo executes at each step. The ultimate integration document.

**Academy output**:
- Create `learning/24-end-to-end-trace.md` — a single build traced through every repo: Jenkins (pipeline-common) → pypeline (orbit-pypeline) → Radar (radar-backend) → NPS (PDS-NPS) → Artifactory → CDA. With actual function names and code refs.

---

#### T25: Synthesis & Final Polish
**Status**: BLOCKED (needs T24)
**Focus**: Review all academy files for consistency, accuracy, cross-references. Rewrite `12-system-design-synthesis.md` as the capstone.

**Academy output**:
- Rewrite `12-system-design-synthesis.md` as a code-grounded architecture overview
- Create master index with every function/class/endpoint mentioned across all files
- Ensure all cross-references between files are correct

---

## Session Log

- **2026-07-20 (Phase 1)**: All 13 learning files written. Phase 1 complete.
- **2026-07-20 (Review)**: Cross-reference review — 6 errors fixed (milestone numbers, RTS def, radar-client paths, missing links). Created `build-log-anatomy.md` knowledge file from live NPS_Tests/debian11 console log.
- **2026-07-20 (Phase 2 Planning)**: Created Phase 2 ticket plan (T13–T25). 11 code-dive tickets + 2 integration tickets. Ready for first session.
- **2026-07-20 (T13 — pipeline-common vars/)**: Read 17 highest-impact `vars/*.groovy` files in depth (node, radar, pypeline, stage, signing, bom, notify, git, artifacts, delivery, orbit, global, request, agent, config, buildKPIs, antivirus). Created `learning/13-pipeline-vars-deepdive.md` — complete 54-step catalog organized into 10 categories with real signatures, call chains, and code examples. Appended "Layer 4 — Source Code Annotations" to `learning/08-pipeline-common.md` covering global.groovy constants (BuildSystemVersion 2.11.0, 15-entry Radar URL map, WIN_*/UNIX_* tool paths), orbit.Store set-once synchronized class, request.groovy file-based HTTP bridge (paddedRandomNumber naming, fixNullInObject, orbit http CLI), agent.groovy CreateNode full code, config.groovy two-call cache, and ArtifactoryState singleton. Appended "Source Code Annotations" to `learning/07-build-lifecycle-e2e.md` covering OS detection label-prefix logic, orbit.Store build number formats, the Radar HTTP call mechanism, ArtifactoryState one-shot guard, and agent.groovy slave registration call chain. T13 complete.
- **2026-07-21 (T14 — pipeline-common src/)**: Read all 44 source files in `pipeline-common/src/` across two sessions (context compacted between). Two-tier class hierarchy now fully mapped: modern `com.mcafee.orbit` (OOP, typed, generics) and legacy `org.mcafee` (script-style `@Field` state). Key discoveries: (1) `Build` → `BuildInternals` facade with hard `getInternals()` block; (2) `Context` is the CPS bridge — all `src/` classes hold a `Context` to call `vars/` steps and the Artifactory plugin; (3) `RunnerWithParameters<T>` uses `GroovyClassLoader` + naming convention (`ClassName + "Parameters"`) for dynamic parameter class discovery; (4) `Parameters` base uses Java reflection for null/empty validation with `@AllowEmpty` / `@Internal` field annotations; (5) `BuildHierarchy` derives `PRODUCT` and `COMPONENT` from `JOB_NAME` by splitting on `/`; (6) `CredentialStore` has 11 static final credential ID constants (bmpm_cred serves as both build and package master); (7) `ShellRunner` prevents injection by storing argument values as `P0=…` env vars, referenced as `$P0` (Unix) / `%P0%` (Windows) in command string; (8) `@NonCPS` required on `Logger.getDateTime()` (new Date), all CauseChain methods (rawBuild API), and Bullseye.parse() (XmlSlurper); (9) `orbitbuild.addOrbit()` does: Radar buildSearch → Artifactory download → bom.orbitBOM() and returns `{BUILDNUMBER, VERSION, PACKAGENUMBER}`; (10) `buildInfo` accumulates across all upload calls — `publishBuildInfo()` is one-shot at the end. Created `learning/14-pipeline-internals.md` (12 layers, full class hierarchy, BuildProfile anatomy, state flow trace, design patterns summary). Added "Layer 5 — src/ Class Relationships" to `learning/08-pipeline-common.md` with Mermaid classDiagram and two-entry-point comparison table. T14 complete.
- **2026-07-21 (T15 — orbit-pypeline)**: Read all 172 Python source files in orbit-pypeline. Created `learning/15-orbit-pypeline-deepdive.md` — full CLI architecture deep-dive at Basic/Intermediate/Advanced layers for all 6 subcommands (version, http, nps, radar, signing, avscan): argparse dispatch chain (NOT click — T15 ticket was wrong), NETRC clearing at import time, lazy Radar config singleton (module-level `values` dict, fetches on first access), 3-tier Radar auth (RADAR_TOKEN env → RADAR_TOKEN_FILE → username/password), HTTP session (requests.Session + atexit), proxy routing (no_proxy for internal, use_proxy for S3 uploads). Per-subcommand Advanced sections: `orbit version` uses pkg_resources; `orbit http` full request/response file contract + `add_credentials()` logic; `orbit nps provision-node` annotated createPod dict + polling loop (`wait_for_node` + `release_node` auto on timeout); `orbit nps connect-node` POST to `http://<ip>:9092/v1.0/execute`; `orbit radar` URL routing per environment; `orbit signing` IsCloud flag → cloud (S3 multipart + bsdiff4.file_patch_inplace) vs on-prem (fs_client port 4567, UUID per file); `orbit avscan` full lifecycle (set InProgress → scan → record DAT ver → upload log → on detection: power_off + raise). AWS Secrets Manager section (boto3 + tag-based username from `jenkins:credentials:username` tag). Shell wrapper bootstrap sequence (bash + Windows cmd + Dockerfile). Enriched `03-build-node-provisioning.md` with fully annotated CDA createPod Python dict (every field: Config_Id Radar-fetched UUID, LEASE type, Cost_Center_Info required for billing, Machine_Changes with GB→MB memory conversion, User_Parameters with PUBLIC_KEY silent-failure gotcha). Enriched `04-two-agent-dance.md` with master-side vs node-side command table, three env var gates (ORBIT_PYPELINE_VERSION/WORKSPACE/-E with actual code), full Python dispatch chain showing why stdout must be JSON-only (pypeline.groovy uses `readJSON(text: result)`). T15 complete.
- **2026-07-21 (T16 — radar-backend data model)**: Read all 26 entity C# files in `radar-backend/RadarBackend/Models/Entities/`, plus `Program.cs`, `RadarContext.cs`, `BaseContext.cs`, `BuildService.cs` (AddNewBuildRecord + CheckBuildMilestoneProgressionIsValid), `MilestoneProgressionValidator.cs`, `AvScanStatusMilestoneValidator.cs`, and `GithubInstance.cs`/`JobTriggerConfig.cs`. Key discoveries: (1) EF Core is **9.0.5** not 8.x (previous 06 file was wrong); (2) entity hierarchy is Product → **ComponentConfig** → Component → BuildRecord (the 06 file had it backwards: Component → ComponentConfig); (3) **BuildMilestone is a DB lookup table, not a C# enum** — milestone progression is a pure integer comparison (`newLevel >= currentLevel`), with `CanRepeatMilestoneLevel` enabling specific backward transitions for retry/abort recovery; (4) `BuildResult` on BuildRecord is a **raw string** (not enum) — value `"IN_PROGRESS"` set by BuildService; (5) `CredentialConfig.Id` is a **string PK** (up to 255 chars) — the only non-int PK in the model; (6) `BuildArtifactArtifactory` uses the 1:1 shared-PK pattern (`BuildRecordId = PK = FK`) — `AvScanStatusMilestoneValidator` gates on its presence; (7) `Server` has `UNIQUE (ProductId, Active)` constraint enforcing one active Jenkins master per product at the DB level; (8) Signing hierarchy: `Certificate` → `SigningTypeConfig` ← `SigningType` → `SigningService` (`IsCloud` bool distinguishes cloud vs on-prem endpoint); (9) `GithubInstance.Token` is stored directly in the DB (not AWS SM) — mild exception to the credential separation principle; (10) `MOCK_DATABASE` env var swaps `RadarContext` for in-memory `MockContext` via `Dependencies.Register(useMock)`. Created `learning/16-radar-data-model.md` — 26 entities each documented with full C# field table, constraints, nav properties, and code-grounded Advanced section covering the milestone state machine gate, AV scan gate logic, AddNewBuildRecord resolution chain, CanRepeatMilestoneLevel semantics, and CredentialConfig string-PK implications. Fixed three errors in `learning/06-radar-backend.md`: EF Core version (8.x→9.0.5), Layer 2 data model hierarchy (Component≠container, corrected ComponentConfig→Component ownership), Quick Reference entity hierarchy (same fix). T16 complete.
- **2026-07-21 (T17 — radar-backend controllers & services)**: Read `BuildController.cs` (1,284 lines), `BuildService.cs` (lines 1–700), `BomService.cs` (lines 1–200), `SigningService.cs` (full, 251 lines), `ProvisioningService.cs` (full, ~300 lines), `MilestoneProgressionValidator.cs`, `AvScanStatusMilestoneValidator.cs`, `TriggerJob.cs` (Actions, 8.7 KB), `BomController.cs` (lines 1–150), `SigningController.cs` (lines 1–100). Also explored `AuthorizationFilter`, `ProductAction` attribute, `AuthorizationHelper`, `LogEnrichmentFilter`, `ValidateModelFilter`, `DuplicateFilter`, `ExceptionHandlingMiddleware`, `MessageQueue`, and `ClaimHandler` via Explore agent. Key discoveries: (1) **Authorization pipeline is 3-layer**: class-level `AuthorizationFilter` (global group check) → method-level `ProductAction` (per-product RBAC via reflection) → `AllowEveryone` (opt-out bypass); (2) **`syncLock` is `static readonly`** on BuildController — single process-wide lock for build number generation, not per-component; (3) **Milestone state machine gate** is `newLevel >= currentLevel || currentMilestone.CanRepeatMilestoneLevel == newMilestone.BuildMilestoneLevel` (exactly two cases — forward always OK, one configured backward OK for retry recovery); (4) **Validator/action config formats** decoded: validators use `{state},{ClassName},{sys~sys}` colon-delimited; actions use `{state}:{ClassName}` comma-delimited; both resolve class names via reflection (`Type.GetType("RadarBackend.*.impl." + name)`); (5) **AV scan gate** only applies when `BuildArtifactArtifactory != null` — pure doc/test builds skip it; (6) **BOM is single-create, multi-write, irreversibly locked** — `DoesBomExist` guards create, `IsBomLocked` guards every write, no unlock exists; (7) **Signing config is a 3-key lookup** (`type AND config AND customCert`) where `null` customCert coerces to `""` before the filter; `IsHostedOnValid` is a hardcoded `{ windows, osx, linux }` set; (8) **TriggerJob parameter assembly** uses 4 reflection types (Literal, BuildReflection, ComponentReflection/ComponentConfigReflection, ProductReflection) — `GetProperty(name)?.GetValue(obj)?.ToString()`; (9) **ProvisionServer** auto-destroys the existing server if `model.Active=true` and server status is `ready/error`; VM name generated as `orbit-jenkins-{shortName}-{yyyyMMddHHmmss}`; Radar service account JWT embedded in Jenkins master config at provision time; (10) **DestroyServer** sequence: maintenance mode groovy script → cancel builds → free NPS leases → evict from reverse proxy cache → delete DB record → RabbitMQ DESTROY message (lease freeing happens before GCP VM destroy). Created `learning/17-radar-api-deepdive.md` — 9 sections: auth pipeline (3 layers with code), BuildController (syncLock rationale, AddNewBuildRecord full annotated code, AdvanceBuildMilestone full annotated code with validator/action dispatch loops), BomController (lifecycle phases with guard code), SigningController/Service (3-key lookup, GetAll, IsHostedOnValid, CRUD table), ProvisioningService (ProvisionServer + DestroyServer + Activate fully annotated), validator system (MilestoneProgressionValidator + AvScanStatusMilestoneValidator with actual code), TriggerJob action (full code + 4 reflection types table), service layer patterns (exception types, IRadarConfiguration, logging enrichment), GetHighLevelBuildReport (10 data sources). Enriched `06-radar-backend.md`: replaced "Milestone Validators and Actions" section with actual `CheckBuildMilestoneProgressionIsValid` C# code, `CanRepeatMilestoneLevel` semantics, exact validator/action config format strings, and link to T17 deep dive. T17 complete.
- **2026-07-21 (T19 — orbit-provisioner + PDS-NPS provisioning layer)**: Read ~21 orbit-provisioner C# files (MessageListener generic BackgroundService pattern, GcpProvisioner.ProvisionVM with GCE LRO polling via `PollUntilCompletedAsync(Polling.TEN_MINUTES)`, SSH.NET configure.py handoff via SFTP of `payload.json` with all 19 secrets at `/home/orbit/payload.json` chmod 600, CDA credential generated fresh per provision via `POST {CDA_URL}/Services/CDA/Users/CreateForOrbit`, GCE template naming `{name}-{version-with-dashes}`, `autoAck:true` no-requeue semantics, new AMQP connection per outbound message). Read ~10 PDS-NPS Groovy files (ProvJob.main() annotated — JQM HTTP REST not AMQP/RabbitMQ, PBJ fetch at startup, three ORBIT_PROV sub-modes HotSpare Consume/Create/Standard, freeLease via `GET /Services/Provisioning/CDAAPI/freeLease/{guid}`, GCP.groovy checkIfVMExists + provision + _shutdown + _powerOnSingleVm with actual poll loops, Helper.groovy JQM PATCH + snapshot step injection POST patterns, Constants.groovy POD_TYPE/PODREUSE_SNAPSHOTNAMES/NETWORK_TYPE enums). Created `learning/19-provisioning-deepdive.md` — three-part deep dive: (A) orbit-provisioner Basic/Intermediate/Advanced (full 19-secret ConfigurationSshPayload table, state machine diagram, AMQP consumer C# annotated, GCE LRO code, configure.py 10-step handoff, error recovery); (B) PDS-NPS Basic/Intermediate/Advanced (ProvJob.main() full Groovy with comments, GCP.groovy method bodies, JQM REST pattern, HotSpare lifecycle diagram, snapshot system, NRA HTTP server, Core.groovy dependency map); (C) node image anatomy (Jenkins master VM filesystem map, build agent VM layout, K8s container agent with SSH-not-JNLP). Enriched `02-jenkins-multi-tenancy.md` with 7-step AMQP chain section and complete 19-secrets table (field/source/configure.py-step). Enriched `03-build-node-provisioning.md` with section 3.2b — actual Groovy from ProvJob.main(), GCP.groovy (checkIfVMExists/provision/_shutdown/_powerOnSingleVm with poll values), Helper.groovy JQM patterns, Constants.groovy key enums. Key correction: T19 ticket described PDS-NPS as C# + AMQP — actual code is Groovy/Java + JQM HTTP REST; documented the Groovy reality. T19 complete.
- **2026-07-21 (T18 — radar-client UI)**: Read 1,162 TypeScript/React source files in radar-client across two sessions (context compacted between sessions; research was complete, only writing remained). Key discoveries: (1) **Yarn 4 PnP** (not Yarn 3 as CLAUDE.md says) — confirmed from package.json `packageManager` field; (2) **26 Redux slices** combined via `combineReducers` — one per domain (build, servers, launchpad, signing, user, vault, etc.); (3) **`ajaxEpicFactory`** is the central epic factory — `switchMap` (cancels prior inflight), `takeUntil(CANCEL)`, 401→`REAUTHENTICATE()`; (4) **Three `UrlProvider` shapes**: raw string | `Api` object (`controller/method`) | `(payload) => string` function — all resolved in `requestFactory.ts`; (5) **JWT stored in `AuthToken` cookie, URI-encoded** — read by JS (`js-cookie`), not used as HTTP credential; (6) **Two-phase build page load**: `GetHighLevelBuildReport` (counts) then 11 conditional secondary fetches via `loadAllDataEpics` — tabs only appear when count > 0; (7) **`Fetch<T>` pattern** on every async field — `{fetching, error, data}` with global `fetching` computed by scanning all sub-states; (8) **`Product.Components` is `Version[]`, not `Component[]`** — frontend naming mismatch from backend; `Product.ComponentConfigs` is actually `Component[]`; (9) **`BuildRecord.RetainPermanently` is `number` not `boolean`** — set to `1` (not `true`) by slice after `RETAIN_FULFILLED`; (10) **All mutations are POST** — no PUT/DELETE/PATCH in the frontend; backend's all-POST design confirmed. Created `learning/18-radar-ui.md` — 14 sections: architecture overview (tech stack table), Redux architecture (26 slices, `Fetch<T>` pattern, action naming convention), epic system (`ajaxEpicFactory` fully annotated with all parameters explained, `Api` type, `mapEpicFactory` helpers), API client layer (`requestFactory.ts` with `timeout: 0` rationale, `withCredentials: false` reason, cookie details), auth flow (SignIn → `LOGIN` → POST `Membership/Authenticate` → `setToken` → navigate, re-auth on 401, `parseRejectedResponse` multi-field fallback), routing structure (Wouter, full `RouteDefinition` tree), three key workflow traces (build detail page load: 11-condition cascade; milestone update: form fields → optimistic state update; server provisioning: VM_SIZES constants, form merge), state shape reference (build slice with 14+ `Fetch<>` fields, user, servers, launchpad, signing slices), persistence (localStorage debounced middlewares), UI→API mapping table (build, server, launchpad, auth endpoints), type system vs backend DTOs (matches and mismatches), testing infrastructure (MSW 2.x, epic marble testing), what the UI reveals about the backend (8 non-obvious backend behaviours), cross-references. Enriched `06-radar-backend.md` Layer 3 Radar Client section: added "Build Detail Page — What Users See at Each Milestone" subsection with the conditional tab load cascade (11 conditions), milestone dropdown logic (`GetAllowedBuildMilestoneProgressions`), per-milestone page state table (THROW-AWAY→RTM), and SignalR real-time update path. T18 complete.
- **2026-07-23 (T21 — Deployment & Networking: Delivery, Proxy, Terraform)**: Read all source across `orbit-delivery` (playbook.yml, Jenkinsfile, inventory, all 9 role `tasks/main.yml`, every `.service.j2`/`.env.j2` template, group_vars for all/prod, a vaulted secrets file), `orbit-reverse-proxy` (Dockerfile, nginx.conf, entrypoint.sh, conf.d/proxy.conf, all 4 Lua scripts), and `orbit-k8s-clusters-terraform` (PROD main.tf/variables.tf/terraform.tfvars, .gitmodules, create-cluster.sh/add-node.sh/setup.sh, ansible/cluster/{setup-master-node,setup-worker-node,prerequisites,env_variables,daemonset-arm}.yml, ansible/jenkins/{label-nodes,create-jenkins-service,install-worker-tools,tools/orbit-wrapper}.yml + jenkins-service-account.yaml, templates/{gen_hosts,jenkins_ansible_env}.tpl). **Two ticket-brief corrections confirmed from source**: (1) there is NO docker-compose — every control-plane container is a systemd unit whose `ExecStart` is `docker run` (systemd is the orchestrator: `Requires=`, `Restart=`, boot-enable); (2) the Terraform is NOT GKE — it's self-managed **kubeadm on vSphere VMs (CentOS/RHEL) + AWS EC2 ARM (t4g)** with Calico CNI, pod CIDR 10.244.0.0/16, and `terraform.tfstate` **committed to git** (no GCS backend). Also captured: Orbit's "GKE"/"EKS" cert/token/pool names are misnomers (x86-vSphere pool = "gke", ARM-AWS pool = "eks") — saved to memory `reference_gke_eks_misnomer.md`. Other discoveries documented: the docker-daemon loopback-TCP patch (`-H tcp://127.0.0.1:2375` so containers manage containers), `ensure-rabbitmq.sh` as the only app-level readiness gate (`rabbitmq-diagnostics check_port_connectivity` poll → `exec "$@"`), the one-shot EF Core `migrate` container using a distinct admin connection string, the secrets chain (Jenkins `local_admin` → `.ansible-vault-pass` → AES-256 vault files → `.env.j2` → 0600 env-file → container env, wiped after run) with the `.yaml`-vs-`.yml` extension footgun in qa/provisioner_secrets, the OpenResty two-stage Dockerfile + `envsubst`-with-explicit-var-list entrypoint templating, the 4-hour memcached product→IP cache + `:9999` flush API, kubeadm master init (reset→init→save join token on controller→Calico→ARM kube-proxy DaemonSet workaround), worker join via `tail -2 join_token`, firewalld port sets (master 6443/2379-2380/10250-10252/8285+8472udp; worker 10250/NodePort), the RHEL-subscription create/destroy lifecycle, and the Jenkins K8s ServiceAccount pods-only RBAC (pods/pods-exec/pods-log/secrets) + node-label→nodeSelector placement chain. Created `learning/21-infrastructure-as-code.md` (new, ~600 lines) — Parts A–E at Basic/Intermediate/Advanced: (A) Ansible engine + systemd+docker pattern with annotated units; (B) container service graph; (C) secrets flow end-to-end with a worked `jwt_secret` trace; (D) both proxies as code (OpenResty build/entrypoint); (E) Terraform vSphere+AWS kubeadm field-by-field + the full bootstrap Ansible chain annotated. Enriched `10-self-deployment.md` with a "Layer 4 — Source Code Annotations (T21)" section (annotated systemd unit, docker-daemon patch, ensure-rabbitmq.sh, vault blob). Enriched `05-networking.md` with a "Source Annotation (T21)" subsection showing the `docker_network` task + embedded-DNS (127.0.0.11) name-resolution explanation and why the `.service` suffix aligns systemd unit names with Docker DNS names. Note: 05/10/11 already had strong conceptual+partial-code coverage from earlier tickets, so T21 focused new depth in the dedicated 21 file and added targeted code annotations rather than duplicating. T21 complete.
- **2026-07-22 (T20 — Jenkins Infrastructure: Master Image, Plugins, Docker)**: Read all 49 source files across `orbit-jenkins-master-legacy`, `orbit-jenkins-plugins`, and `orbit-docker`. Key discoveries: (1) **Packer uses Rocky Linux 9** as base image (not Ubuntu), GCE `source "googlecompute"` block with IAP-only access (`omit_external_ip: true`), post-processor creates named instance template for use by Radar ProvisionServer; (2) **6 Ansible roles** in order: `centos` (base OS packages), `compliance` (CIS hardening), `geerlingguy.jenkins` (Java + systemd unit), `orbit` (pipeline-common FSSCM, configure.py, pypeline CLI), `agent` (JNLP agent JAR), post-roles shell provisioners; (3) **configure.py is a 10-step Python orchestrator** reading `/home/orbit/payload.json` SFTP'd by orbit-provisioner — 10 Python modules (`constants.py`, `payload.py`, `disk.py`, `secrets.py`, `ssh_keys.py`, `jenkins.py`, `auth.py`, `jcasc.py`, `radar.py`, `jobs.py`, `pypeline.py`); (4) **Two-path design**: staging path `/home/orbit/jenkins_config/` (Ansible bake-time) vs live path `/var/jenkins_config/` (Jenkins runtime reads) — `configureSecrets()` copies and token-replaces when transitioning; (5) **Fresh RSA-4096 SSH keypair** generated at provision time by `ssh_keys.py` using Python `cryptography` library — replaces `ORBIT_NODE_SSH_PLACEHOLDER` in JCasC; per-master key isolation; (6) **Jinja2 rendering**: `jcasc.py` `_classify(nodekey)` splits docker images into GKE vs EKS pools; `EKS_NODE_KEYS={'arm-rh','arm-al','linux-arm64'}`, `GKE_NODE_KEYS={'centos','rhel','linux-amd64'}`; renders `kubernetes.j2` and `artifactory.j2`, deletes `.j2` files after render; (7) **`auth.py` RBAC injection**: fetches product users from Radar `Membership/UsersInProduct` + ROOT group admins from `membership/group?name=ROOT`; patches `authorization.yaml`; calls `deleteAuthMatrix()` to remove the file after Jenkins loads it (security: no auth config left on disk); (8) **`jenkins.py` CSRF fix** removes CSRF-bypass flag baked into the image, injects real JNLP hostname (VM's IP address), injects JCasC reload token, then polls Jenkins `/login` until HTTP 200; (9) **`dockerfile-plus` INCLUDE+ syntax** (`edrevo/dockerfile-plus`) composes Dockerfiles from fragment files — avoids duplicating 200+ lines across 10 build images; key fragments: `Dockerfile.ssh` (SSH hardening: `PermitRootLogin without-password`), `Dockerfile.masign`, `Dockerfile.after`; (10) **k8-init-tools** is a multi-stage image (Alpine downloader → busybox:1.36-musl runtime) that init containers use to copy the `orbit` pypeline binary to a shared emptyDir volume; ARM variant uses `--platform=linux/arm64`; (11) **86 plugins pre-packaged** via `jenkins-plugin-installation-manager-tool` into Artifactory, rsynced during Ansible bake (no internet access on bake VM); 10 most critical: `configuration-as-code`, `kubernetes`, `filesystem_scm`, `role-strategy`, `aws-secrets-manager-credentials-provider`, `ghprb`, `permissive-script-security`, `pipeline-multibranch-defaults`, `job-dsl`, custom `clean-log-plugin`; (12) **`permissive-script-security.enabled=no_security`** JVM flag disables Groovy sandbox entirely — set in systemd override, trade-off documented; (13) **FSSCM global library** name is `"orbit"` (`implicit: true`) pointing to `/var/jenkins_config/pipeline-common/` — pipeline-common rsynced with `--chmod=D555,F444` (directories 555, files 444 — read-only for all). Created `learning/20-jenkins-infrastructure.md` (new, ~500 lines) — Parts A–D: Packer HCL annotated, Ansible orbit role tasks/main.yml fully documented, configure.py 10 modules with code snippets, Docker image hierarchy with dockerfile-plus explained, k8-init-tools Dockerfile annotated, 10 plugins with JCASC config blocks, lifecycle diagram (BAKE → PROVISION → BUILD). Enriched `02-jenkins-multi-tenancy.md` with actual `jcasc.py` source code (the Jinja2 rendering loop, `_classify()` function, and QA debugging implications). Enriched `11-kubernetes.md` with annotated k8-init-tools Dockerfile, emptyDir wiring in pod spec YAML, 5-step startup sequence, and init-container trade-off table. T20 complete.
