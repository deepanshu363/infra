# Orbit Jenkins Masters

How Jenkins master servers are built, configured, and operate. Two repos: `orbit-jenkins-master-legacy` (image baking + boot-time config) and `orbit-jenkins-plugins` (custom plugins).

## Image baking pipeline

### Overview

```
packaging/pack.sh (download Jenkins RPM + community plugins + custom plugins)
  → Publish to Artifactory as "jenkins-package"
  → Packer (GCP googlecompute builder on Rocky Linux 9)
    → Ansible provisioner applies 6 roles
    → Creates GCE image + instance template
  → orbit-provisioner instantiates from template
  → configure.py runs at first boot (env-specific config)
```

### Two-stage build

**Stage 1: Jenkins Package** (`packaging/Jenkinsfile`)

Runs on `packer_and_gcloud` node. Produces a self-contained package of Jenkins + all plugins:

1. `pack.sh` downloads Jenkins RPM (`jenkins-<version>-1.noarch.rpm` from `pkg.jenkins.io/rpm-stable/`)
2. Uses `jenkins-plugin-installation-manager-tool` to resolve all plugins from `plugins.yml`
3. Downloads custom Orbit plugins from Artifactory (`orbit-plugins` component, `*.hpi` → renamed to `*.jpi`)
4. Publishes entire package to `ORBIT_TEST-local/ORBIT-JENKINS-PACKAGE-<version>`

Current Jenkins version: **2.541.1** (configured as parameter default).

**Stage 2: GCE Image** (root `Jenkinsfile`)

Runs on `packer_and_gcloud` node. Bakes the final image:

1. Checks out `orbit-jenkins-master-legacy` with submodules (includes `orbit-pypeline`)
2. Checks out `pipeline-common` at specified version into `roles/orbit/files/pipeline-common/`
3. Downloads the jenkins-package from Stage 1 into `roles/jenkins/files/`
4. Runs `packer build` on GCP

### Packer configuration (`packer.pkr.hcl`)

- **Builder:** `googlecompute` (plugin v1.2.6)
- **GCP project:** `svc-orbit-dev-11`
- **Base image:** `rocky-linux-9` (from `rocky-linux-cloud`)
- **Machine type:** `e2-medium`
- **Region/Zone:** `us-central1` / `us-central1-a`
- **Network:** `svc-orbit-dev-11-purple-localvpc1`
- **Disk:** 40 GB `pd-balanced`
- **SSH:** IAP tunnel, internal IP only, no external IP
- **Output:** GCE image (`orbit-jenkins-<version>`) in family `orbit-jenkins-server`, with `released=false` label
- **Post-processor:** creates GCE instance template from the image

### Ansible roles (in playbook.yml order)

| # | Role | Purpose |
|---|------|---------|
| 1 | **centos** | `orbit` user (sudo NOPASSWD, SSH key), packages (epel, git, java-21-openjdk, python3-pip, rsync, cifs-utils, nfs-utils), Python libs (gitpython, requests, jinja2, cryptography), firewall rules, IPv6 disable, SSH config, corp cert chain |
| 2 | **compliance** | McAfee Agent (MA) 5.8.0-161 installation, McAfee LLC RPM key import |
| 3 | **jenkins** | jenkins user/group, log folder+rotation, Jenkins RPM install (from pre-packaged file), plugin deployment (rsync to `/var/lib/jenkins/plugins/`), JCASC folder + admin-jobs folder creation |
| 4 | **agent** | Google Cloud Ops Agent install + config (Jenkins log ingestion with Java multiline parsing, severity mapping) |
| 5 | **geerlingguy.jenkins** | Community role — sets JAVA_OPTS, configures `/etc/sysconfig/jenkins` |
| 6 | **orbit** | JCASC files, job definitions, Python config scripts, pipeline-common library, orbit-pypeline wrapper, netrc for Artifactory auth |

### Firewall rules (centos role)

| Port | Zone | Purpose |
|------|------|---------|
| 8080/tcp | internal | Jenkins Web UI |
| 50000/tcp | internal + public | JNLP agent connections (vSphere + AWS) |

Allowed source networks:
- `10.25.64.0/24` — management + reverse proxy
- `10.25.128.0/19` (VLAN3700), `10.25.160.0/23` (VLAN3732) — Orbit 1 build nodes
- `10.25.96.0/20` (VLAN3696) — Orbit 2/CDA staging build nodes
- `10.26.0.0/17` (VLAN3600) — Orbit 2/CDA prod build nodes
- `10.17.182.0/24` — GCP Dev
- `10.17.183.0/24` — GCP Prod

## JCASC configuration

All JCASC files live at `/var/jenkins_config/jcasc/` on the running master. They start as templates with `%PLACEHOLDER%` tokens that `configure.py` replaces at boot time.

### Static JCASC files

| File | Configures |
|------|-----------|
| **jenkins.yaml** | System message, 0 executors (EXCLUSIVE mode), `MasterBuildNode` label, admin URL (`%JENKINS_URL_PLACEHOLDER%`) |
| **security.yaml** | LDAP auth (dual config: service accounts + users, both against `ldap-vip.corp.entsec.com`), CSRF crumb issuer, SSHD disabled, JNLP on port 50000, raw HTML markup |
| **authorization.yaml** | Role-based auth: `admin` (full perms, from ROOT group) and `product_user` (read + build + replay, from product membership); items role restricts product_user from `ADMIN/*` folder |
| **appearance.yaml** | Login page notice (use lowercase email for employees, username for service accounts) |
| **env.yaml** | Global env vars: `defaultRadarURLBase`, `RADAR_API`, `ORBIT_PYPELINE_VERSION` |
| **git.yaml** | Git identity: "Orbit Core Team" |
| **mail.yaml** | SMTP via `smtp-relay.gmail.com:587` (TLS) |
| **ssh-credentials.yaml** | `orbit_node_ssh` credential (RSA-4096 key pair generated at boot time) |
| **string-credentials.yaml** | K8s tokens (GKE + EKS), orbit node public SSH key |
| **username-password-credentials.yaml** | BMPM drive mapping, eCM API, Radar token, CDA credentials, Trellix signing server, signing service, Artifactory for pypeline |
| **aws-secrets.yaml** | AWS Secrets Manager provider (filters by `orbit:product:id` tag, prefix `<ENV>/<PRODUCT_ID>/`) |
| **admin-jobs.yaml** | Seed jobs via Job DSL: `ADMIN/uploadConsoleTextToArtifactory` and `ADMIN/removeIdleNodes` (cron `H */2 * * *`) |

### Jinja2 templates (rendered at boot time)

| Template | Rendered to | Data source |
|----------|-------------|-------------|
| **kubernetes.j2** | `kubernetes.yaml` | Radar `dockerImage/images` API — renders two K8s cloud configs (GKE for x86 + EKS for ARM), each with per-image pod templates |
| **artifactory.j2** | `artifactory.yaml` | Radar `ArtifactoryInstance/getAll` API — renders Artifactory server configs |
| **shared-libraries.j2** | `shared-libraries.yml` | `PIPELINE_COMMON_VERSION` env var — registers `orbit` library via filesystem SCM at `/var/jenkins_config/pipeline-common` |

### K8s pod template details (from kubernetes.j2)

Each pod template:
- **Container:** `build-container` — privileged, runs as UID 1000, `sleep 9999999`, `alwaysPullImage`
- **Init container:** `k8-init-tools` (or `k8-init-tools-arm` for EKS) — copies orbit-pypeline into shared volume
- **Resources:** jnlp: 200m CPU/256Mi RAM; build-container: 1 CPU/2Gi RAM/5Gi ephemeral
- **Active deadline:** 172800s (48 hours)
- **Node selector:** `nodeType=<value>` from Radar's NodeKey
- **Image pull secret:** `artifactorycred`

Cluster routing logic (`jcasc.py`):
- NodeKey in `{arm-rh, arm-al, linux-arm64}` → EKS
- NodeKey in `{centos, rhel, linux-amd64}` → GKE
- Unknown → GKE (fallback with warning)

GKE cluster name (observed in QA build logs): `orbit-qa-cluster` in project `svc-orbit-dev-11`, zone `us-central1-a`. Node hostname pattern: `gke-orbit-qa-cluster-primary-node-poo-<hash>.<zone>.c.<project>.internal`.

## Boot-time configuration (`configure.py`)

Orchestrates VM configuration when `orbit-provisioner` creates a new Jenkins master.

### Input

Reads `payload.json` (written by orbit-provisioner) containing:
- `orbit_environment` — `dev` | `qa` | `prod`
- `vm_size` — `small` | `medium` | `large`
- `product_name`, `product_id`
- `ip_address`
- `action` — `PROVISION` | `RENAME` | `RECONFIGURE`
- `secrets` — dict of all secret placeholder values (LDAP, Radar, K8s tokens, signing, AWS, etc.)

### Execution sequence

| Step | Function | What it does |
|------|----------|-------------|
| 1 | `extendDisk()` | Runs `extend-disk.sh` on first provision (not RENAME/RECONFIGURE) |
| 2 | `configureSecrets()` | Copies JCASC + job files from `/home/orbit/` to `/var/jenkins_config/`, replaces all `%PLACEHOLDER%` tokens with real secrets, generates RSA-4096 SSH key pair for node auth |
| 3 | `fixJavaOptions()` | Patches systemd override: removes CSRF disable, sets real hostname for JNLP, sets real JCASC reload token |
| 4 | `configureAuthMatrix()` | Fetches users from Radar (`Membership/UsersInProduct` + `membership/group?name=ROOT`), patches `authorization.yaml` with real user entries |
| 5 | `configureUrlAndUrlPrefix()` | Sets Jenkins URL (`https://jenkins[-qa|-dev].orbit.corp.entsec.com/product/<name>/`) and `JENKINS_PREFIX` in systemd override |
| 6 | `configureJenkins()` | Fetches JCASC values from Radar (`buildConfiguration/GetValuesForGroup?group=JENKINS_CONFIG`), renders K8s + Artifactory templates, replaces remaining JCASC placeholders, deletes `.j2` templates |
| 7 | `restartJenkins()` | `systemctl restart jenkins` + polls until ready (30 retries × 20s = 10 min max); or JCASC hot-reload on RECONFIGURE |
| 8 | `configureJobs()` | Calls Radar `product/createJobsForProduct` to register jobs (skipped on RENAME/RECONFIGURE) |
| 9 | `installPypeline()` | Fetches pypeline version from Radar, runs `/usr/local/orbit/pypeline/orbit version` to install |
| 10 | `deleteAuthMatrix()` | Removes `authorization.yaml` file (auth already loaded into Jenkins) |

### Actions

- **PROVISION** — full flow (all 10 steps)
- **RECONFIGURE** — skips disk extension, skips job creation, uses JCASC hot-reload instead of restart
- **RENAME** — skips disk extension and job creation

## JVM configuration

Set in `playbook.yml` vars → systemd override at `/etc/systemd/system/jenkins.service.d/override.conf`:

```
-Xms2g -Xmx2g
-XX:+AlwaysPreTouch -XX:+UseG1GC
-XX:+ParallelRefProcEnabled -XX:+ExplicitGCInvokesConcurrent
-XX:+UseStringDeduplication
-Djenkins.install.runSetupWizard=false
-Dhudson.model.UsageStatistics.disabled=true
-Dpermissive-script-security.enabled=no_security
-Dhudson.model.UpdateCenter.pluginDownloadReadTimeoutSeconds=1200
-Dhudson.ProxyConfiguration.DEFAULT_CONNECT_TIMEOUT_MILLIS=1200000
-Dhudson.TcpSlaveAgentListener.hostName=<ip_address>
-Dcasc.reload.token=<JCASC_RELOAD_TOKEN>
```

At runtime, `fixJavaOptions()` replaces the CSRF disable flag and sets the real hostname + reload token.

## Observability (GCP Ops Agent)

Jenkins log (`/var/log/jenkins/*.log`) ingested with:
- Java multiline exception grouping
- Regex parsing: timestamp + severity + message
- Severity field mapped to GCP levels (default: ERROR)

## Admin jobs

Two Groovy jobs deployed to every master via JCASC:

- **removeIdleNodes** — runs every 2 hours, removes agents offline for ≥1 hour
- **uploadConsoleTextToArtifactory** — manually triggered, uploads a build's console log to Artifactory

## Plugin inventory (85 plugins from plugins.yml)

### By category

| Category | Plugins |
|----------|---------|
| **Pipeline/Workflow** | pipeline-utility-steps, pipeline-maven, pipeline-npm, pipeline-aggregator-view, pipeline-dependency-walker, pipeline-multibranch-defaults, pipeline-github, pipeline-githubnotify-step, workflow-remote-loader |
| **SCM** | git-server, subversion, cvs, ghprb, filesystem_scm, basic-branch-build-strategies, branch-api |
| **Build Tools** | ant, gradle, groovy, docker-build-publish, docker-workflow, docker-java-api |
| **Security** | ldap, matrix-auth, role-strategy, authorize-project, mask-passwords, pam-auth, permissive-script-security, script-security |
| **Credentials** | aws-secrets-manager-credentials-provider, ssh-agent, ssh-slaves |
| **Configuration** | configuration-as-code, configurationslicing, job-dsl, envinject |
| **UI** | blueocean, build-monitor-plugin, build-pipeline-plugin, delivery-pipeline-plugin, simple-theme-plugin, login-theme, ansicolor, buildtriggerbadge |
| **Reporting** | clover, cobertura, jacoco, robot, codesonar, performance |
| **Artifacts** | artifactory, artifact-promotion, artifactdeployer |
| **Node management** | kubernetes, lockable-resources, external-workspace-manager, windocks-start-container, node-iterator-api |
| **Monitoring** | monitoring, prometheus, influxdb, metrics-graphite, logstash |
| **Email** | email-ext, Office-365-Connector |
| **Misc** | amazon-ecr, ansible, build-timeout, cloudbees-disk-usage-simple, compress-buildlog, external-monitor-job, jdk-tool, jobConfigHistory, log-parser, mapdb-api, rebuild, run-condition, run-selector, scriptler, startup-trigger-plugin, thinBackup, timestamper, ws-cleanup |

## Custom Orbit plugins (orbit-jenkins-plugins repo)

### clean-log-plugin

Exposes a clean console log endpoint at `/<build>/cleanLogText/progressiveText` that strips Jenkins `ConsoleNote` annotations. Used by external tools (Radar, validation scripts) that need plain-text build output without embedded binary annotations.

- **Extension point:** `TransientActionFactory<Run>` (adds `CleanLogAction` to every build)
- **API:** `GET /<build>/cleanLogText/progressiveText?start=<offset>` → returns plain text with `X-Text-Size` and `X-More-Data` headers for progressive fetching

### github-branch-build-strategies-plugin

Skip-if-green strategy for multibranch pipelines. When a branch is first discovered (no previous build), checks GitHub commit status via API — if the commit already has a SUCCESS check, skips the build.

- **Extension point:** `BranchBuildStrategy` (Jenkins branch-api)
- **Logic:** Only initial builds are candidates for skipping; subsequent pushes always trigger. Queries GitHub check status for the commit SHA and the expected context (derived from the branch head type).
- **Dependencies:** `github-branch-source`, `branch-api`

## Docker-based builder image (ubuntu2404/)

A Docker image based on `orbit-slave/ubuntu2404` with Packer 1.15.0, GCP googlecompute/Ansible Packer plugins, Google Cloud CLI, Ansible, and JDK 17. Published as `orbit-pipelines/packer_with_gcloud:<version>`. This is the build environment that runs the Packer image bake.

## pipeline-common deployment

The shared Groovy library (`pipeline-common`) is embedded into the image at build time:
1. `Jenkinsfile` checks out `pipeline-common` at a specified branch/version
2. `orbit` role copies it to `/var/jenkins_config/pipeline-common/`
3. Version string patched into `vars/global.groovy`
4. `shared-libraries.j2` registers it as the implicit `orbit` library via filesystem SCM

This is why `@Library` annotations are **never used** in Orbit Jenkinsfiles — the library is already implicit.

## Key relationships

- **orbit-provisioner** — creates VM instances from the GCE image/template, writes `payload.json`, triggers `configure.py`
- **Radar** — runtime data source for users, Docker images, JCASC config values, Artifactory instances, job registration
- **orbit-reverse-proxy** — routes traffic to the master's port 8080 based on Radar's product→IP mapping
- **orbit-k8s-clusters-terraform** — provides the K8s clusters that masters connect to for pod-based builds
- **orbit-docker** — provides the Docker images referenced in K8s pod templates
- **orbit-delivery** — deploys the proxy and Radar (which masters depend on) but does NOT deploy the masters themselves
- **orbit-ansible-template-configuration** — the separate Ansible role from PDS-templates; `orbit-jenkins-master-legacy` has its OWN copy of the Python config scripts (with additions like `pypeline.py`, `ssh_keys.py`, `payload.py`)

<!-- UNKNOWN: How is the GCE image promoted (released=false → released=true)? Manual or automated? -->
<!-- UNKNOWN: Is there a process for upgrading Jenkins version across all masters? -->
<!-- UNKNOWN: How does orbit-provisioner discover the instance template to use? -->
