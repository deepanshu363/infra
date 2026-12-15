# Orbit platform deep dive: control plane, infrastructure, provisioning, scaling

> **What this is.** A learning and interview-prep guide. It connects every layer of Orbit (Radar control plane, Jenkins controllers, Kubernetes, NPS/CDA VMs, Terraform, Ansible, Packer, credentials) and shows how information moves between them, using real code excerpts and real QA values.
>
> **How it was built.** Written 2026-12-14 from four code-reading passes over the latest remote branches, plus live QA Radar config read over REST. Branches read:
> - radar-backend `origin/development` @c143c31
> - orbit-delivery `origin/main` @1589d3a
> - orbit-reverse-proxy @60e5c28
> - orbit-jenkins-master-legacy @babed4e
> - pipeline-common, orbit-pypeline, NPS, orbit-k8s-clusters-terraform
>
> **Companion docs.** Deeper single-topic references. Where they disagree with this file, this file is newer (see §14):
> [orbit-architecture.md](orbit-architecture.md) · [orbit-lifecycle.md](orbit-lifecycle.md) · [orbit-node-execution.md](orbit-node-execution.md) · [orbit-nps-internals.md](orbit-nps-internals.md) · [orbit-jenkins-masters.md](orbit-jenkins-masters.md) · [orbit-delivery.md](orbit-delivery.md) · [orbit-credentials.md](orbit-credentials.md) · [radar-api.md](radar-api.md) · [orbit-regression-suite.md](orbit-regression-suite.md)

---

## 0. Reading order (about 2 hours for a full pass)

1. §1 pitch and §2 four-layer picture, for the mental model.
2. §3 Control plane: Radar, proxy, delivery.
3. §4 Jenkins controller lifecycle: Packer → GCE template → Radar provisioner → configure.py.
4. §5 `node()`: how a pipeline gets a machine.
5. §6 Kubernetes capacity, then §7 Terraform/Ansible for the kubeadm clusters.
6. §8 NPS/CDA dynamic VM provisioning.
7. §9 Credentials.
8. §10 End-to-end trace of a regression run (everything stitched together).
9. §11 Scaling: every limit and where it lives.
10. §12 Failure modes, then §13 Interview Q&A.

---

## 1. The 30-second pitch

> Orbit is Trellix's internal CI/CD platform. Each product team gets **its own Jenkins controller VM in GCP**.
>
> **Radar** is the control plane: ASP.NET Core and React on top of MSSQL. It creates the controller from a **Packer-baked GCE instance template**, then configures it over SSH with a **JCasC + Python first-boot script**. Every controller has the shared Groovy library **pipeline-common** baked in as the implicit library `orbit`.
>
> When a pipeline calls `node('label')`, the library maps the label through Radar. It then does one of two things:
> - schedules a **Kubernetes pod** (on a kubeadm vSphere cluster, managed GKE for x86, or managed EKS for ARM), or
> - asks **NPS/CDA** to clone a full **VM** on demand (vSphere or GCP) and attach it as an SSH or JNLP agent.
>
> Builds report milestones, steps and test results back to Radar's REST API. One **OpenResty reverse proxy** routes `jenkins.orbit…/product/<slug>/` to the right controller IP, cached in memcached. The control plane itself (6 VMs) is deployed by **Ansible** (orbit-delivery) as Docker containers managed by systemd. The K8s clusters are built with **Terraform + Ansible + kubeadm**.

---

## 2. The four layers

```
 ┌──────────────────────────── LAYER 0: DELIVERY / IaC ──────────────────────────────┐
 │ orbit-delivery (Ansible)  → Radar VM + Proxy VM per env (dev/qa/prod = 6 VMs)      │
 │ orbit-jenkins-master-legacy (Packer+Ansible) → GCE image + region instance template│
 │ orbit-k8s-clusters-terraform (Terraform+Ansible+kubeadm) → vSphere/EC2 K8s cluster │
 │ orbit-docker (Dockerfiles) → build-container images in Artifactory                 │
 │ NPS/CDA gold templates (vSphere Reference-cda-gold, GCP prod-ready images)         │
 └────────────────────────────────────────────────────────────────────────────────────┘
 ┌──────────────────────────── LAYER 1: CONTROL PLANE ───────────────────────────────┐
 │ radar-proxy (nginx) ─ radar-client (React SPA) ─ radar-backend (ASP.NET, JWT, EF)  │
 │   └ in-process GcpProvisioner (BackgroundWorker channel) ─ MSSQL primary + replica │
 │ orbit-reverse-proxy (OpenResty + Lua + memcached) ─ github-runner webhook relay    │
 └────────────────────────────────────────────────────────────────────────────────────┘
 ┌──────────────────────────── LAYER 2: CONTROLLERS ─────────────────────────────────┐
 │ one Jenkins VM per product (n2-standard-2/4/8), JCasC, pipeline-common = lib orbit │
 │ K8s clouds: "gke" (x86) + "eks" (ARM) [+ legacy "kubernetes" kubeadm]              │
 └────────────────────────────────────────────────────────────────────────────────────┘
 ┌──────────────────────────── LAYER 3: BUILD CAPACITY ──────────────────────────────┐
 │ A) K8s pods: build-container + jnlp (+init-tools)  — seconds                       │
 │ B) NPS/CDA VMs: vSphere clone / GCP image → SSH (Linux/Mac) or JNLP (Windows)      │
 │    — minutes; leased; freed at teardown                                            │
 └────────────────────────────────────────────────────────────────────────────────────┘
        every build → Radar REST: BuildRecord → Milestone → BuildStep → Test/TestRecord
```

**QA hosts to know**

| What | Address |
|---|---|
| Radar UI | `https://radar-qa.orbit.corp.entsec.com/` |
| Radar API (UI path) | `https://radar-qa.orbit.corp.entsec.com/api/` |
| Radar API (service path) | `https://radar-qa.orbit.corp.entsec.com:8080/v1/api/` |
| Jenkins reverse proxy | `https://jenkins-qa.orbit.corp.entsec.com/product/<slug>/` |
| Radar VM / proxy VM | 10.17.182.16 / .15 (dev .18/.14, prod 10.17.183.16/.15) |
| K8s legacy kubeadm API | `10.25.130.164:6443` |
| K8s GKE API | `10.120.48.18`; x86, `nodeType=linux-amd64` |
| K8s EKS API | `*.gr7.us-west-2.eks.amazonaws.com`; ARM, `nodeType=linux-arm64` |

---

## 3. Layer 1: the control plane

### 3.1 radar-backend at a glance

| Aspect | Fact | Where |
|---|---|---|
| Stack | ASP.NET Core minimal host, Serilog with a GCP formatter | `Program.cs:137-150` |
| Data | EF Core `RadarContext` (primary) and `ReplicaContext` (read replica) on external MSSQL | `Data/*.cs`; env `ConnectionStrings__ReplicaConnection` |
| Layering | Controllers → Services/impl → Repositories, wired in `Dependencies.cs` | `Dependencies.cs:69` `AddScoped<IProvisioner, GcpProvisioner>()` |
| API | 36 controllers | [radar-api.md](radar-api.md) |
| Extras | `RadarMCP/` deploys as its own `radar-mcp` container, same tag as the backend | orbit-delivery `roles/radar/tasks/main.yml:18-22` |

### 3.2 AuthN / AuthZ (interview: "how is your API secured?")

```
Request ─► JWT bearer (HMAC JWT_SECRET, issuer "radar", no audience, ClockSkew 0)
            ├─ GET?  ──► allowed for ANY authenticated user        ← risk (§12)
            └─ POST? ──► AuthorizationFilter
                          ├─ ROOT group?                                  → allow
                          ├─ global group has "<ctrl>controller/<action>" → allow
                          ├─ [ProductAction(type, field)] on action?
                          │     productId from model → product group perm → allow
                          └─ else                                         → 403
```

**How you get a token**
- **Humans:** `POST Membership/Authenticate` checks the user against LDAP, upserts the user, and returns a JWT.
- **SSO:** Okta SAML, callback `:8080/v1/api/Membership/SSOCallback`.
- **Service accounts:** `POST Membership/AuthenticateService` checks a salted hash and returns a **10-year** token. Normal tokens last `TokenExpirationTime` minutes. This is why pipelines can keep a Radar token in a Jenkins credential, as `pdsval_test` does.

**Authorization quirks**
- `Product/Create` is `[AllowEveryone]`: any user can create a product.
  - It does **not** provision a VM.
  - It sets `MaxVmsize=small` and copies the creator's cost center and business unit.
- The bulk endpoints (`Provisioning/BulkProvision|BulkDestroy|BulkReboot|BulkReconfigure`) have no `[ProductAction]`, so only ROOT or a global group can call them.

### 3.3 Correction: who provisions Jenkins controllers

| | **Previous (≤ 4.20)** | **Current (PDSBUIL-3653, 2026-07-02, PROD since 4.21)** |
|---|---|---|
| Trigger | radar-backend publishes to RabbitMQ queues `provision/destroy/configure/restart` | radar-backend enqueues a `BackgroundPipeline` on an in-memory `Channel` |
| Worker | standalone **orbit-provisioner** (.NET 8); consumes with `autoAck: true`, no dead-letter queue | `BackgroundWorker` inside radar-backend: 20 threads, 10-minute timeout per job |
| Result | REST callback to Radar (`SuccessPayload` / `ErrorPayload`) | status written straight to the DB |
| Today | the orbit-delivery `roles/provisioner` role only **stops and disables** rabbitmq and provisioner | live |

Commits: `09c9703 [PDSBUIL-3653] Integrated provisioner`, `ce1c29b … Removed message queue`. The GCE and SSH code moved almost file-for-file into `RadarBackend/Provisioner/`.

**What the move gained (good interview material)**
- One less stateful service.
- No lost messages: with `autoAck`, a crash dropped the message in flight.
- No callback round-trip, so no eventual consistency.

**What it cost**
- Provisioning now shares a process and failure domain with the API.
- **A Radar redeploy kills in-flight provisions**, because the channel lives in memory.
- The 10-minute worker timeout covers destroy + insert + configure all together (§12).

> Neither path ever provisioned **build agents**. Those come from K8s or NPS/CDA (§6–§8). `repos/orbit-provisioner/CLAUDE.md` says otherwise and is wrong.

### 3.4 Reverse proxy: how `/product/<slug>/` finds a VM

OpenResty listens on 80/443, plus 9999 for admin.

```
GET https://jenkins-qa.orbit.corp.entsec.com/product/ProTeTo/job/x
  ├─ proxy.lua: canonicalise → 301 /product/proteto/...   (lowercase, %20 → _)
  ├─ memcached.get("proteto")  ── hit ──► $target_ip
  │                            └─ miss ─► ngx.location.capture('/radar')
  │                                  → GET {RADAR_URL}/api/product/getProductByShortName?shortName=proteto
  │                                    (static RADAR_TOKEN; "_" → "%20")
  │                                  Ip null → 404 /no_server ; product 404 → /no_product
  │                                  else memc:set(slug, Ip, 14400)      ← 4 h TTL
  └─ proxy_pass http://$target_ip:8080
```

```lua
-- src/lua/proxy.lua:56-73
if not result then
  local radar_res = ngx.location.capture('/radar')
  if radar_res.status == 200 then
    local cjson = require('cjson')
    local json = cjson.decode(radar_res.body)
    if json.Ip == cjson.null then
      return oops('No Ip found for product ' .. product, 404, '/no_server')
    else
      result = json.Ip
      local ok, err = memc:set(product, json.Ip, 14400)
```

**Other routes**
- `/product/<p>/wsagents`: WebSocket upgrade with a 3600 s timeout. This is how **K8s JNLP agents reach the controller**, through the proxy.
- `:9999/all` flushes the whole cache. `:9999/product/<p>/` flushes one entry; Radar calls it on Destroy.
- `/webhook` (PDSBUIL-3815):
  1. A GitHub Actions runner relays a GHE webhook here.
  2. `webhook.lua` asks Radar `GetProductsByRepo` which products use the repo.
  3. The request is re-sent internally to `/product/<p>/github-webhook/` for each product.
  - This is why one push to orbit-validation fires 18 multibranch jobs ([multibranch-watchers-orbit-validation.md](multibranch-watchers-orbit-validation.md)).

**Design talking points**
- Memcached is a **cache-aside** layer in front of Radar, so routing survives Radar outages of up to 4 hours.
- Destroy evicts the entry explicitly.
- Reboot and reconfigure don't evict. That's fine because a GCE reset keeps the internal IP.

### 3.5 Deploying the control plane (orbit-delivery, Ansible)

```ini
# inventory.ini (condensed) — ansible_user=orbit
[dev]  10.17.182.18  10.17.182.14
[qa]   10.17.182.16  10.17.182.15
[prod] 10.17.183.16  10.17.183.15
[radar_servers]  (.16/.18 hosts)     [orbit_proxies]  (.15/.14 hosts)
```

```yaml
# playbook.yml (condensed)
- hosts: all            ; roles: [system, docker, ssl]
- hosts: radar_servers  ; roles: [agent, provisioner, radar, radar-proxy]  # provisioner = retirement role
- hosts: orbit_proxies  ; roles: [agent, orbit-proxy, github-runner]
- hosts: all            ; roles: [cleanup]
```

**Containers run as systemd units.** Each unit wraps `docker run --rm --name %n`. The backend unit adds:
- `--memory=6g` and `--network orbit_network`
- `--env-file`, rendered from vault into `.env.j2`
- `~/.ssh` mounted read-only (the key used to SSH into controllers)
- the GKE and EKS CA certs mounted

**Migrations run as a one-off container:**
```yaml
- name: Migrate database
  docker_container:
    name: "migrations-{{ backend_version }}"
    image: "{{ docker_local_repository }}/radar/backend:{{ backend_version }}"
    command: "migrate"
    env: { "ConnectionStrings__DefaultConnection": "{{ connection_string_admin }}" }
    detach: no
```

**Release and rollback**
- **Release:** bump `backend_version` / `client_version` in `group_vars/<env>/radar.yml`, then run `ansible-playbook playbook.yml --limit 'qa:&radar_servers'`.
- **Rollback:** set the old version and re-run. **There is no automated rollback, and EF migrations only go forward.**

**Deployed versions (2026-12-10)**

| | QA | PROD | DEV |
|---|---|---|---|
| backend / radar-mcp | 4.44.0.1 | 4.44.0.1 | 0.0.0.1515 |
| client | 4.44.0.4 | 4.44.0.4 | 0.0.0.11 |
| orbit-reverse-proxy | 1.2.0.1 | 1.2.0.1 | — |
| memcached | 1.6.40-alpine | same | — |
| github runners per org | 1 | 3 | — |

### 3.6 radar-client

- **Stack:** React 18, Vite 7, Redux Toolkit, redux-observable (RxJS) epics, wouter, react-bootstrap, Highcharts, Yarn 4 PnP.
- **API calls:** every call is an epic built by `ajaxGetEpicFactory` / `ajaxPostEpicFactory`:
  - `switchMap` for the request
  - `takeUntil(CANCEL)` to abort
  - a 401 response dispatches `REAUTHENTICATE()`
- **Auth:** requests send `Bearer <cookie token>` to `VITE_API_SERVER`.
- **Lesson from the Radar MCP work:** the client, not the backend C# casing, is the truth for wire shapes (memory `feedback_validate_against_client`).

---

## 4. Layer 2: Jenkins controller lifecycle

```
 Packer bake ─► GCE image orbit-jenkins-4-24-1-2 ─► region instance template
   (Ansible roles)      (family orbit-jenkins-server)   labels name=orbit-jenkins, version=4.24.1.2
 Radar UI "Provision" ─► ProvisioningService.ProvisionServer (validate) ─► BackgroundPipeline
                                                    [Destroy old] → Provision
 GcpProvisioner: for zone in zones: Get template → Instances.Insert → poll ≤10 min → private IP
 SSH as root: SFTP /home/orbit/payload.json (secrets) → ./configure.py
 configure.py: secrets → heap → auth matrix → URL prefix → JCasC (K8s, Artifactory) → restart
               → Radar createJobsForProduct (folders + jobs) → install pypeline
 Server status Ready → reverse proxy learns IP on first request
```

### 4.1 Baking the image (Packer + Ansible)

`orbit-jenkins-master-legacy/packer.pkr.hcl`:
- **Builder:** `googlecompute` (plugin 1.2.6) on **Rocky Linux 9**; SSH user `rocky`.
- **Provisioner:** the `ansible` plugin runs roles in this order: `centos → compliance → jenkins → agent → geerlingguy.jenkins → orbit`.
- **Image:** named `${template_name}-${version-dashed}` (e.g. `orbit-jenkins-4-24-1-2`), family `orbit-jenkins-server`.
- **Post-processor:** `gcloud compute instance-templates create … --labels=name=…,version=…`. Radar filters templates on exactly these labels.
- **Promotion:** the `PromoteTemplate` job copies the image from dev to prod (`svc-orbit-dev-11` → `svc-orbit-prod-11`).

The `orbit` role bakes in pipeline-common:
```yaml
- name: set pipeline-common version in jcasc configuration file
  template: { src: files/jcasc/shared-libraries.j2, dest: /home/orbit/jenkins_config/jcasc/shared-libraries.yml }
- name: Copy pipeline-common
  synchronize:
    src: files/pipeline-common/
    dest: /var/jenkins_config/pipeline-common/
    rsync_opts: ["--exclude=.git", "--chown=orbit:orbit", "--chmod=D555,F444"]   # read-only
- name: Update pipeline-common version
  replace:
    path: /var/jenkins_config/pipeline-common/vars/global.groovy
    regexp: "(public final def getBuildSystemVersion\\(\\) \\{ ')[^']+'"
    replace: "\\1{{ lookup('env','PIPELINE_COMMON_VERSION') }}'"
```
```yaml
# shared-libraries.j2 — rendered at BAKE time
unclassified:
  globalLibraries:
    libraries:
    - defaultVersion: "{{ lookup('env','PIPELINE_COMMON_VERSION') }}"
      implicit: true        # no @Library needed — and @Library('pipeline-common') FAILS
      name: "orbit"
      retriever: { legacySCM: { scm: { filesystem: { path: "/var/jenkins_config/pipeline-common" } } } }
```

**Consequences**
- Upgrading pipeline-common needs a new image plus a reprovision or reconfigure of each controller. That's why the pipeline-common version moves with the Orbit release.
- Never put `@Library` in an Orbit Jenkinsfile.

**Controller sizes and heap** (`configureHeapSize`, PDSBUIL-3952)

| Size | Machine | Disk | Heap |
|---|---|---|---|
| small | n2-standard-2 (2 vCPU / 8 GB) | 200 GB | 3g |
| medium | n2-standard-4 (4 / 16 GB) | 400 GB | 8g |
| large | n2-standard-8 (8 / 32 GB) | 600 GB | 16g |

Older images used 2g / 3g / 6g. PROD 4.23 still showed 2g in the heap check.

### 4.2 Radar provisions the VM (C#)

**Validation** in `ProvisioningService.ProvisionServer`:
- the template name and version must exist;
- the requested size must be ≤ the product's `MaxVmsize`;
- if an active server already exists, it must be in `ready` or `error`. A Destroy is then queued *ahead of* the Provision in the same pipeline.

**Zone failover** (`GcpProvisioner.cs:79-103`):
```csharp
foreach (var zone in GetZonesInProvisioningOrder())
{
    try
    {
        provisioningRepository.SetServerZone(serverId, zone);
        var instanceTemplate = gceTemplateUtils.GetInstanceTemplate(
            templateName + "-" + templateVersion.Replace(".", "-"), zone);
        var instance = gceInstanceUtils.CreateInstanceResource(instanceTemplate, product, vmName, zone, vmSize);
        await gceInstanceUtils.CreateInstance(instance, zone);     // Insert + poll ≤10 min
        string ip = gceInstanceUtils.GetIpAddress(vmName, zone);   // NetworkInterfaces[0].NetworkIP
        provisioningRepository.SetServerIpAddress(serverId, ip);
        if (active) { await ConfigureAsync(product, serverId, vmName, zone, vmSize, "CONFIGURE"); return; }
        else { provisioningRepository.SetServerStatus(serverId, Operation.Provision, "StandBy"); return; }
    }
    catch (Exception err) { logger.LogWarning(err, "Failed to provision virtual machine in zone {zone}.", zone); exceptions.Add(err); }
}
```

**What `CreateInstanceResource` sets**
- Machine type from the requested size; disk size overridden.
- **Access configs cleared, so there is no public IP.**
- Cost labels: `pds_service=orbit`, `pds_productname`, `pds_user_costcenter`, `businessgroup`, `businessunit`, `pds_environment`.
- Service account with `cloud-platform` scope.
- **No startup-script.** All configuration happens afterwards over SSH.

**Server status machine (stored in the DB)**
```
None → Provisioning → Configuring → Ready            (Active)
                    → StandBy ─Activate─► Configuring → Ready
any failure → Error     Reboot: Ready → Restarting → Ready (GCE hard reset)
Destroy (from ready|error|terminating): Terminating → Destroying → row deleted
```

**Destroy is graceful first**
1. Run `TerminateInstance.groovy` in the script console: quiet-down, clear the queue, interrupt executors, kill K8s pods, remove nodes.
2. Cancel the product's builds.
3. Call `NpsFreeLeases` for those builds' NPS JobGuids, so leased VMs don't leak.
4. Run `Instances.Delete`.
5. Delete the DB row.
6. Evict the proxy cache via `:9999`.

### 4.3 Configure over SSH: payload.json and configure.py

`Ssh.cs` gathers the secrets, builds the payload, and uploads it:
```csharp
// Provisioner/Libraries/impl/Ssh.cs (excerpt)
var signingServiceToken      = signing.GenerateSigningServiceToken(productName);
var kubernetesCertificateGke = kubernetes.GetCertificate(serverId, productName, "gke");
var kubernetesCertificateEks = kubernetes.GetCertificate(serverId, productName, "eks");
var signingServerCredential  = await signing.GetSigningServerCredential(serverId, productName);
var cdaCredential            = await cda.GetTokenAsync(productName);      // per-product CDA token
var payload = new ConfigurationSshPayload { Action = action, OrbitEnvironment = settings.OrbitEnvironment,
    ProductId = productId, ProductName = productName, IpAddress = ip, VmSize = vmSize /* + LDAP, BMPM,
    Artifactory, Sendgrid, AWS keys, K8s tokens, product SA JWT */ };
using var sftp = await factory.CreateSfptClient(ip);
await sftp.UploadFileAsync(ms, "/home/orbit/payload.json");     // then chmod 600
// then: bash -eo pipefail -c 'cd /home/orbit && ./configure.py | tee /tmp/configure.log'
```

`configure.py` then runs these steps in order:
```python
# roles/orbit/files/configure.py (origin/master)
configureSecrets()             # payload.json → Jenkins credentials
fixJavaOptions()
configureHeapSize()            # 3g / 8g / 16g
configureAuthMatrix()          # Radar Membership/UsersInProduct + group ROOT → role matrix
configureUrlAndUrlPrefix()     # JENKINS_PREFIX=/product/<slug>/
configureOpsAgentMetricsPath() # Prometheus path /product/<slug>/prometheus/
configureJenkins()             # JCasC: K8s clouds from Radar dockerImage/images, Artifactory, JENKINS_CONFIG
restartJenkins()
configureJobs()                # POST Radar product/createJobsForProduct → folders + jobs via proxy
installPypeline()
deleteAuthMatrix()
```
- `payload.py` rejects an `orbit_environment` outside `{dev, qa, prod}` and a `vm_size` outside `{small, medium, large}`.
- `RENAME` and `RECONFIGURE` set `skip_jobs`.

**Why configure.py back-fills jobs**
- `BuildSystemJob/Create` always writes the DB row.
- It only creates the Jenkins job if the server is `ready`.
- So a fresh controller asks Radar to create *all* its jobs (see Q8 in §13).

### 4.4 How Radar talks to controllers afterwards

`JenkinsService` always goes **through the proxy**, to `https://<JenkinsReverseProxy>/product/<slug>`. It authenticates with Basic auth as the Orbit service account, using an API token it mints at runtime (crumb → token).

What it does there:
- `createItem` for folders (`Launchpad/folder.xml`)
- creates jobs from `config.xml` (built by `IJobConfigBuilder`)
- runs scripts in the script console
- assigns role-strategy roles
- proxies console logs (the Radar Logs tab = `Build/ConsoleLog`)

---

## 5. `node()`: how a pipeline gets a machine (pipeline-common)

```
node('mlos3_latest') {...}
  ├─ mapLabel(label)                — Radar build-config group CDA_TEMPLATES: alias → real label
  ├─ getCloudTemplateDetails(label) — any K8s pod template whose label contains it?
  │     yes ─► K8s: kubernetes-plugin schedules a pod (seconds)                  §6
  │     no  ─► NPS "two-agent dance":                                            §8
  │              1. pypeline container runs `orbit-pypeline nps provision`
  │              2. NPS clones VM; Jenkins creates a DumbSlave (SSH or JNLP)
  │              3. real body runs on that VM
  ├─ hard 24 h ceiling (not overridable)
  └─ finally: teardown → freeLease (unless KeepFailedNode and the build failed)
```

**The routing function has a latent bug:**
```groovy
// vars/utils.groovy:1319-1329
@NonCPS
def getCloudTemplateDetails(String labelName) {
    def template = Jenkins.getInstance()
            .clouds.find {it.name == 'kubernetes'}        // ← JCasC now names clouds "gke" / "eks"
            .templates.find{it.label.split(' ').contains(labelName)}
    return (template ?
            [ "NodeSelector": template.nodeSelector.replace('nodeType=','').toUpperCase(),
              "Image": template.image ] : null)
}
```
- `kubernetes.j2` creates clouds named **`gke`** and **`eks`**.
- On a controller rendered only from that template, `find` returns `null`, and `.templates` then throws a **NullPointerException**.
- It works today only because a legacy cloud literally named `kubernetes` still exists on the controllers.
- **Interview framing:** "A rename in the config layer silently broke an assumption in the library layer. There's no contract test between them."
- **Fix:** loop over every `KubernetesCloud` and use the null-safe `?.` operator.

> The routing decision is made from the pod templates the **controller's kubernetes-plugin** loaded at configure time, *not* by Radar at build time. Radar only supplies the list (`dockerImage/images`). To add a K8s label: add the image and label in Radar, then **reconfigure** the controller.

---

## 6. Build capacity A: Kubernetes

### 6.1 Three clouds

| Cloud | What it is | Arch | API | Built by |
|---|---|---|---|---|
| `kubernetes` (legacy) | self-managed **kubeadm**: master and CentOS/RHEL workers on vSphere, plus EC2 ARM workers | x86 + ARM | `10.25.130.164:6443` | orbit-k8s-clusters-terraform (§7) |
| `gke` | **managed GKE** | x86 (`linux-amd64`) | `10.120.48.18` | not in local repos |
| `eks` | **managed AWS EKS** in us-west-2 | ARM (`linux-arm64`) | `*.gr7.us-west-2.eks.amazonaws.com` | not in local repos |

- **Jenkins credentials:** `kubernetes_token_gke` and `kubernetes_token_eks`.
- **CA certs:** stored on the Radar VM (`/home/orbit/kubernetes-{gke,eks}.crt`) and sent to each controller via `payload.json`.

### 6.2 The pod (`kubernetes.j2`, one template per Radar docker image)
```yaml
containers:
- name: build-container
  image: artifactory.trellix.com/orbit-docker-local/{{ template.image }}
  command: sleep   args: "9999999"   privileged: true   runAsUser: "1000"   alwaysPullImage: true
activeDeadlineSeconds: 172800          # 48 h pod hard-kill (node() kills at 24 h anyway)
label: "kubernetes_agent {{ template.label }}"
nodeSelector: "nodeType={{ template.node }}"
yaml: |
  spec:
    initContainers:
    - name: init-tools                 # copies orbit-pypeline into a shared emptyDir
      image: …/orbit-slave/k8-init-tools:latest      # -arm variant on eks
      command: [sh, -c, "cp -rp /usr/local/orbit/pypeline/. /shared-pypeline/"]
      resources: { requests: { cpu: 50m, memory: 64Mi } }
    containers:
    - name: jnlp                        # auto-injected; declared only for resources
      resources: { requests: { cpu: 200m, memory: 256Mi, ephemeral-storage: 1Gi } }
    - name: build-container
      resources: { requests: { cpu: "1", memory: 2Gi, ephemeral-storage: 5Gi } }
```

**Interview points**
- **Requests but no limits** (PDSBUIL-3631). The scheduler packs pods by requests (about 1.25 CPU and 2.3 GiB per pod). Builds can then burst, causing noisy-neighbour slowdowns or kernel OOM kills. The pods are QoS class Burstable.
- `privileged: true` enables Docker-in-Docker, but a container escape gives an attacker the whole node.
- `alwaysPullImage` keeps images fresh, at the cost of startup latency and load on Artifactory. orbit-docker publishes `latest` only from master.
- The **init container** separates the pypeline version from the build images, so a build image only needs the base OS and toolchain.

### 6.3 Capacity math: why only about 3 `mlos3_latest` builds run at once

Live QA `JENKINS_CONFIG` has `containerCap=200` and `maxRequestsPerHost=200`, so **the Jenkins cap is not the throttle**. What actually limits concurrency is **free requested CPU and memory on nodes that match the `nodeSelector`**.

```
per pod ≈ 1 + 0.2 + 0.05 ≈ 1.25 CPU, 2.3 GiB RAM, ~6 GiB ephemeral
kubeadm worker = 12 vCPU / 32 GB / 500 GB
→ ~9 pods per worker by CPU, minus DaemonSets, system pods and pods already running
```

**What it looks like when the cluster is full**
- The pod sits in `Pending` (FailedScheduling: Insufficient cpu/memory, or no node matches the selector).
- Jenkins shows "Waiting for next available executor on mlos3_latest".
- The runner's executor-queue fix leaves that wait out of the stall clock ([orbit-regression-suite.md](orbit-regression-suite.md)).

**Commands to check it:**
```bash
kubectl get pods -A --field-selector=status.phase=Pending
kubectl describe pod <p> | grep -A5 Events
kubectl describe nodes | grep -A6 "Allocated resources"
kubectl get nodes -L nodeType
```

### 6.4 Scaling today and what would be better

| | Today | Better |
|---|---|---|
| kubeadm | **manual**: raise the worker `count` in Terraform, then `add-node.sh`. No autoscaler. | Cluster API (CAPV), or move the load to GKE/EKS |
| GKE | node pools (autoscaling config not in local repos) | node-pool autoscaling on Pending pods; a separate pool for privileged builds |
| EKS | node groups (not in local repos) | Karpenter, for fast right-sized ARM nodes |
| Jenkins | `containerCap` / `maxRequestsPerHost` = 200 | per-template `instanceCap`, for fairness between products |

---

## 7. Terraform + Ansible: building the kubeadm cluster

Repo `orbit-k8s-clusters-terraform`:
```
DEV/ QA/ PROD/   main.tf + variables.tf     ← one copy per env, NO modules (drift risk)
ansible/cluster/ prerequisites, update_hosts, extend-disk, setup-master-node,
                 setup-worker-node(-aws), refresh-join-token, remove-node, unsubscribe-rhel
ansible/jenkins/ install-worker-tools(-aws), create-jenkins-service, label-nodes, tools/*
create-cluster.sh add-node.sh remove-node.sh destroy-cluster.sh setup.sh
```

### 7.1 Terraform (QA/main.tf excerpt)
```hcl
terraform {
  required_providers { vsphere = { source = "hashicorp/vsphere", version = "1.14.0" } }  # very old pin
}
provider "vsphere" {
  vsphere_server = var.vsphere_vcenter
  user = var.vsphere_user
  password = var.vsphere_password
  allow_unverified_ssl = var.vsphere_unverified_ssl
}
provider "aws" { region = "us-west-2" }                       # EC2 ARM workers (t4g.xlarge)

data "vsphere_virtual_machine" "template_centos" {            # clone source
  name = var.centos7_vm_template
  datacenter_id = data.vsphere_datacenter.dc.id
}
resource "vsphere_virtual_machine" "master" {
  name             = var.vm_name_master
  resource_pool_id = data.vsphere_compute_cluster.cluster_centos.resource_pool_id
  datastore_id     = data.vsphere_datastore.datastore.id
  num_cpus = var.vm_cpu        # 12
  memory   = var.vm_ram        # 32 GB
  guest_id = "centos8_64Guest"
  # clone { template_uuid = data.vsphere_virtual_machine.template_centos.id ... }
}
resource "null_resource" "hosts_added_nodes" {                # writes Ansible inventory
  triggers = { always_run = timestamp() }                     # → diff on every apply
  provisioner "local-exec" {
    command = "rm -rf hosts-nodes-added && echo '[kubernetes_worker_nodes]' >> hosts-nodes-added"
  }
}
```

**Cluster facts**
- Worker counts: QA 3+2+1+1, PROD 7+2+1+1 (CentOS / RHEL / AWS groups).
- VM size: 12 vCPU / 32 GB / 500 GB.
- Pod network: Calico `10.244.0.0/16`.

**Anti-patterns to name in an interview, with the fixes**

| Problem here | Why it hurts | Fix |
|---|---|---|
| local tfstate committed to git, no locking | two operators corrupt state; secrets end up in git | remote backend (GCS, or S3 + DynamoDB lock), encrypted |
| one main.tf per env, no modules | the envs drift apart | `modules/k8s-cluster` + per-env tfvars, or Terragrunt |
| `null_resource` + `local-exec` + `timestamp()` | not idempotent; always shows a diff | `templatefile()` → `local_file`, or a dynamic inventory |
| vsphere provider 1.14.0 | missing features and fixes | pin a current 2.x |
| `-auto-approve` in a script | nobody reviews the plan | `plan -out` → review → `apply plan` |
| root password on the command line | shows up in the process list and logs | SSH keys + `become`; ansible-vault |

### 7.2 Ansible: kubeadm bootstrap (`create-cluster.sh`)
```bash
cd ${ENVIRONMENT}; terraform init; terraform apply -auto-approve
cd ansible/cluster
ansible-playbook -i ../../config/hosts -b -u root ... prerequisites.yml     # swap off, kernel mods, runtime, kubeadm/kubelet
ansible-playbook ... update_hosts.yml                                        # /etc/hosts
ansible-playbook ... extend-disk.yml                                         # grow LVM
ansible-playbook ... setup-master-node.yml                                   # kubeadm init + Calico; save join cmd
ansible-playbook ... setup-worker-node.yml                                   # kubeadm join (vSphere)
ansible-playbook -i ../../config/hosts_aws -u ec2-user --key-file=$pem setup-worker-node-aws.yml
cd ../jenkins
ansible-playbook ... install-worker-tools.yml    # Artifactory docker login, orbit-wrapper, gradle, cls
ansible-playbook ... create-jenkins-service.yml  # ServiceAccount + token → Jenkins cloud credential
ansible-playbook ... label-nodes.yml             # kubectl label node … nodeType=…  (matches nodeSelector)
```

**The join trick**
- The master playbook keeps the last two lines of the `kubeadm init` output (`tail -2`), i.e. the `kubeadm join … --token … --discovery-token-ca-cert-hash` command.
- It gpg-encrypts them to `join_token.gpg`.
- Join tokens expire after 24 h, which is why `refresh-join-token.yml` exists.

**Example: adding a RHEL worker to QA**
1. In `QA/variables.tf`, change the RHEL worker count from 2 to 3.
2. Run `./add-node.sh`. Terraform clones one VM, and the `null_resource` writes `hosts-nodes-added`.
3. `refresh-join-token.yml` and `setup-worker-node.yml` run against the new hosts only.
4. `install-worker-tools.yml` and `label-nodes.yml` run.
5. `kubectl get nodes -L nodeType` shows the new node, and Pending pods start scheduling.

### 7.3 Ansible vocabulary, with examples from this codebase

| Concept | Example |
|---|---|
| inventory groups and `--limit` intersection | `--limit 'qa:&radar_servers'` |
| ordered roles | Packer: `centos → compliance → jenkins → agent → geerlingguy.jenkins → orbit` |
| Galaxy role | `geerlingguy.jenkins` |
| `template` (Jinja2) vs `copy` | `shared-libraries.j2`, `radar-backend.env.j2`, `kubernetes.j2` |
| handlers | `notify: Restart radar-backend` |
| ansible-vault | `group_vars/<env>/*_secrets.yml` |
| idempotency guard | `when: "'rabbitmq.service' in ansible_facts.services"` |
| `synchronize` with file modes | pipeline-common copied read-only (`D555,F444`) |
| one-shot container | `docker_container … command: migrate, detach: no` |
| bug to spot | the retirement role deletes `rabbitmq.service` / `.env` **twice** and never deletes `provisioner.service` / `.env` |

---

## 8. Build capacity B: NPS/CDA dynamic VM provisioning

### 8.1 Components
- **CDA**: the inventory and lease API (machine "pods" per label).
- **NPS**: the provisioning engine (Java, 437+ classes; see [orbit-nps-internals.md](orbit-nps-internals.md)).
  - JQM job queue → `prov.sh` → **ProvJob `ORBIT_PROV`**.
  - On vSphere it runs `cloneVM_Task` from **Reference-cda-gold**. On GCP it uses the newest image labelled `prod-ready` / `stage-ready`.
- **orbit-pypeline**: a Python CLI in the pypeline container. It calls CDA/NPS on behalf of `node()`.
- **NRA**: the Windows in-VM agent that pulls and launches the Jenkins JNLP agent (`connect-node`, **port 9092**). Port 7071 belongs to AASDK, not NRA.

### 8.2 Sequence (Linux label, e.g. `rhel81_latest`)
```
node('rhel81_latest')   (no K8s template matched)
  ├─[pypeline container] orbit-pypeline nps provision
  │     POST CDA createPod {label, lease}  → 202 + JobGuid
  │        └─ NPS JQM → prov.sh → ProvJob ORBIT_PROV
  │              vSphere cloneVM_Task(Reference-cda-gold) | GCP insert from newest prod-ready image
  │              customise, power on, wait for IP   (HotSpare may hand over a pre-warmed VM)
  │     poll getJobStatus every CDA_POLLING_WAIT=60 s × CDA_POLLING_RETRIES=60  → QA max 60 min
  │     getPodBuildJsonForJob → { ip, vsphereName, … }
  ├─ agent.CreateNode → DumbSlave
  │     Linux/Mac: SSHLauncher(ip, cred 'orbit_node_ssh', user orbit)  — no NRA wait
  │     Windows  : JNLP — NRA :9092 connect-node pulls agent.jar, connects outbound
  ├─ Radar POST Build/BuildRecord   ← AFTER the VM is up (provisioning time invisible in Radar)
  ├─ body runs as `orbit`
  └─ finally: remove node → CDA freeLease(JobGuid)
        unless KeepFailedNode && failed → VM kept for debugging (lease held!)
```
- **GCP node names** follow `{pod}-{env}-{yyyyMMdd}`, e.g. `a9n-stage-20261204`.
- **Size caps on QA:** `CDA_MAX_CPU=8`, `CDA_MAX_MEMORY=64` (GB).

### 8.3 Lease leaks (interview: "what goes wrong with dynamic infra?")

| Path | Effect |
|---|---|
| NPS ends `COMPLETED_WITH_ERROR` but the VM exists | the caller treats it as a failure and never frees the lease → orphan VM |
| controller dies or reboots mid-build | the `finally` never runs → lease held until someone cleans it up by hand |
| `KeepFailedNode` | an intentional leak; needs a human to free it |
| no watchdog after `CreateNode` | an agent that never connects holds the lease up to the 24 h ceiling |
| server Destroy | **mitigated**: Radar calls `NpsFreeLeases` for the cancelled builds |

**Fix:** a reconciler that compares active leases with Radar/Jenkins builds and frees the orphans. This is the Kubernetes operator reconcile loop applied to VMs.

### 8.4 Pod vs VM: when to use which

| | K8s pod | NPS/CDA VM |
|---|---|---|
| Start time | seconds to about 1 minute | minutes; up to 60 minutes worst case on QA |
| Isolation | container (privileged, so weak) | full VM |
| OS | Linux only (x86 on GKE, ARM on EKS) | Linux, **Windows**, **macOS**, special kernels |
| Best for | stateless Linux builds and tests | Windows/Mac builds, signing, kernel modules, GUI or licensed tools |
| Scaling knob | cluster nodes | CDA pool, vSphere capacity / GCP quota, HotSpare |

**QA constraint:** most Windows labels (e.g. `w2k16_latest`) are not registered in QA CDA, so provisioning fails with "machine not found".
- `w2k22-csi-orbit` is the exception; it does provision on QA.
- Signing jobs run on `rhel81_latest` and offload the Windows part internally.

---

## 9. Credentials: where every secret flows
```
Ansible-vault (orbit-delivery group_vars/<env>/*_secrets.yml)
  └─► radar-backend.env (JWT_SECRET, DB conn strings, Provisioner__*, LDAP, AWS, signing…)
        └─► at provision/reconfigure Radar builds payload.json per product:
              product SA JWT (10 yr), CDA token, GKE/EKS tokens+CA, signing tokens, LDAP bind,
              Artifactory, Sendgrid, BMPM, AWS keys
              └─► SFTP → controller /home/orbit/payload.json (600) → configure.py → Jenkins credentials
                    └─► pipelines: withCredentials / pipeline-common lookups by id
Vault (AWS Secrets Manager backend) — extra runtime secrets (orbit-credentials.md)
Jenkins service accounts (e.g. svc-pdsval-test) — API tokens for our tooling
```

**Interview points**
- Secrets are **pushed over SSH at configure time**, not pulled at boot. So rotating a secret means running a Reconfigure (BulkReconfigure) on every controller.
- Secrets never land in GCE metadata: there is no external IP and no startup-script.

**Weak spots**
- Service-account tokens last 10 years.
- Radar SSHes as root to every controller, so compromising the Radar VM compromises every controller.
- The proxy uses one static `RADAR_TOKEN`.

---

## 10. End-to-end trace: one regression run, every hop

Release 4.45.0, `Master_Job/test` (masterjob-gchat) on QA ProTeTo.
```
1 Human: Build with params → jenkins-qa…/product/proteto/job/Master_Job/job/test
     proxy: memcached(proteto) → controller IP → :8080
2 masterjob-gchat (scripted): node(label)  [K8s or NPS via §5]
     BUILDVERSION = release_version ; withCredentials(pdsval_test)
     clone pdsValidation@exp-test/radar-test-tab-reporting ; python trigger_master_builds.py
3 Runner: for each child → POST buildWithParameters (crumb+token) → queue item → build URL
     console watch: "Waiting for next available executor" → executor wait (capacity §6.3)
                    provisioning text with no progress → STUCK_PROVISIONING (NPS §8)
                    overall cap → ABORTED_OVERALL_TIMEOUT (names the label)
4 Child (e.g. NPS_Tests/debian11): node('debian11') → mapLabel → K8s or NPS
     NPS: createPod → clone → poll ≤60 min → SSH agent
     Radar: BuildRecord → Milestone "Build started" → BuildStep per stage()
     teardown → freeLease
5 Runner aggregates SUCCESS/FAILURE/STUCK/ABORTED + _error_reason (≤300 chars)
     Radar auth (AuthenticateService or token) → POST /v1/api/Test/TestRecord
       {BuildRecordId: master BRID, suites:[{cases:[{name:"<job> [FAILURE] - <reason>", status}]}]}
       (per-child fallback when there is no master BRID)
6 Human: Radar → ProTeTo → build → Test tab
     radar-client epic → radar-backend → ReplicaContext (MSSQL replica)
```

**Where each fact is stored**

| Data | Stored in |
|---|---|
| products, components, jobs (ScmScriptPath), label maps, config groups | Radar DB |
| which controller IP serves a product | Radar `Server` row, cached in memcached for 4 h |
| K8s pod templates | controller JCasC, rendered from Radar at configure time |
| VM leases | CDA/NPS |
| build execution, console log | Jenkins controller |
| build record, milestones, steps, test records | Radar DB |
| images | Artifactory `orbit-docker-local`; GCE images built by Packer |

---

## 11. Scaling: every limit and where to change it

| Limit | QA value | Lives in | Symptom when hit |
|---|---|---|---|
| K8s `containerCap` | 200 | Radar `JENKINS_CONFIG` → JCasC | queued, no pods created |
| K8s `maxRequestsPerHost` | 200 | same | slow pod create/watch |
| cluster free CPU/RAM | ~9 pods per 12-vCPU worker | Terraform count, GKE/EKS pools | pods `Pending`, executor wait |
| pod `activeDeadlineSeconds` | 172800 (48 h) | `kubernetes.j2` | pod killed |
| `node()` ceiling | 24 h, fixed | pipeline-common `node.groovy` | build aborted |
| CDA polling | 60 s × 60 = 60 min | Radar `ORBIT_PYPELINE` | node() times out waiting for VM |
| CDA request size | 8 CPU / 64 GB | Radar config | request rejected |
| controller size | small/medium/large | Radar `MaxVmsize` per product | slow UI, GC pauses |
| controller heap | 3g / 8g / 16g | `configureHeapSize` | OOM; `/monitoring` memory near -Xmx |
| Radar provisioning workers | 20 threads, 10 min each | `appsettings.json` | bulk queueing, false timeouts |
| GCE zones | us-central1-a/b/c (env override ignored) | `GcpZoneNames` | zone stockout → Error |
| radar-backend memory | 6 GB | systemd `--memory=6g` | OOM → API down, provisions lost |
| proxy route cache | 4 h | `proxy.lua` | stale IP after a manual VM change |
| webhook relay runners | QA 1 / PROD 3 | orbit-delivery group_vars | webhook latency |

**Scaling story**
- **Controllers** scale *out by product* (isolation, small blast radius) and *up* by VM size.
- **Agents** scale elastically, as pods or leased VMs.
- **The control plane** is a single Radar VM per environment, so it is a single point of failure.
  - Apart from MSSQL it holds no state, so it could run as N replicas behind a load balancer.
  - That only works once the in-memory provisioning channel is replaced by a durable job table (outbox pattern). PDSBUIL-3653 moved in the opposite direction.

---

## 12. Risks and failure modes

1. **NPE in `getCloudTemplateDetails`** when no cloud is named `kubernetes` (§5). *Verified by reading the code.*
2. **10-minute BackgroundWorker timeout** covers destroy + insert (≤10 min) + configure (restart ≤10 min). `WaitAsync` gives up waiting but does not cancel the work, and the DI scope may be disposed while it's still running. *Inferred.*
3. **Zone config is ignored.** The env sets `Provisioner__GcpZones__N` / `GcpRegion`, but the code reads `GcpZoneNames` / `GcpShuffleZones`. QA's zone `f` is never used.
4. **Retirement role** never deletes `provisioner.service` / `.env`.
5. **All GETs are open** to any authenticated user, including `Provisioning/GetActiveVMs`.
6. **NPS lease leaks** (§8.3).
7. **Pods have requests but no limits**, and run privileged.
8. **Terraform state lives in git** with no locking.
9. **Executor starvation looked like a hang** in our runner. Fixed in 4dc517f ([failure-modes.md](failure-modes.md)).
10. **A Radar redeploy kills in-flight provisions**, because the work queue is in memory.

---

## 13. Interview Q&A

**Architecture**
1. *Describe Orbit end to end.* Give the §1 pitch, then walk through §10.
2. *Why one Jenkins per product?*
   - **Gains:** a crashed plugin or runaway job only hurts one team; per-team RBAC; independent sizing and cost labels; upgrade by reprovisioning.
   - **Cost:** N controllers to patch, hence immutable Packer images.
3. *How do you upgrade 100+ controllers?* New image (Packer + Ansible) → region template labelled name/version → promote dev→prod → BulkReconfigure or reprovision via Radar. pipeline-common ships inside the image.
4. *Where is the source of truth for jobs?* Radar `BuildSystemJob`, including `ScmScriptPath`. Jenkins is derived from it, and `createJobsForProduct` back-fills.

**Control plane**

5. *Who creates controller VMs, and how?* radar-backend's in-process `GcpProvisioner`: zone failover loop → `Instances.Insert` → SSH payload → configure.py. Previously this was RabbitMQ + orbit-provisioner.
6. *Why drop RabbitMQ, and what was lost?*
   - **Gained:** simplicity, no autoAck message loss, no callbacks.
   - **Lost:** durability across restarts, and scaling workers separately from the API.
   - **Better:** a DB job table (outbox pattern) gives both.
7. *How does the proxy route?* Lua + memcached cache-aside on Radar `getProductByShortName`: 4 h TTL, evicted on destroy.
8. *A job is in Radar but not in Jenkins. Why?* It was created while the server wasn't `ready`. Fix: Reconfigure, or call `createJobsForProduct`.
9. *How is Radar secured?* JWT, then a POST-only global permission filter, then product-scoped `[ProductAction]`. GETs only need authentication. Service accounts get 10-year tokens.

**Kubernetes**

10. *Builds queue even though `containerCap` is 200. Why?* Pods are Pending because requested CPU/RAM is exhausted on nodes that match the selector. Check the `kubectl describe pod` events. Fix: add nodes or pools, or right-size the requests.
11. *Requests vs limits?*
    - **Requests:** used for scheduling; guaranteed share.
    - **Limits:** cap usage (CPU is throttled, memory is OOM-killed).
    - **Here:** no limits → Burstable QoS → noisy neighbours.
12. *How does a K8s agent connect?* The jnlp container opens a WebSocket to `/product/<slug>/wsagents` through the proxy. The controller exposes no inbound agent port.
13. *Why an init container?* It injects orbit-pypeline through an `emptyDir`, so the pypeline version is independent of the build images.
14. *kubeadm vs managed?*
    - **kubeadm:** you own etcd, upgrades, certificates and 24 h join tokens.
    - **Managed:** the provider runs the control plane and autoscaling. Orbit is moving load to GKE (x86) and EKS (ARM).
15. *How would you autoscale?* Cluster Autoscaler or Karpenter reacting to Pending pods, a per-label `instanceCap` for fairness, and a warm pool for latency.

**Provisioning**

16. *Walk through dynamic VM provisioning.* §8.2.
17. *Why JNLP for Windows and SSH for Linux?* On Linux/Mac the controller pushes the agent over SSH. On Windows the NRA agent (port 9092) pulls `agent.jar` and connects outbound.
18. *How do leases leak, and how would you fix it?* See §8.3. Fix: a reconcile loop plus a watchdog on agent connection.
19. *Why does the Radar build record appear only after the VM exists?* `radar.buildRecord` runs inside the node body. Provisioning failures therefore show only in the Jenkins console, so monitor provisioning in Jenkins.

**IaC**

20. *What's wrong with this Terraform?* See the §7.1 table.
21. *Why Terraform and Ansible, plus Packer?*
    - **Terraform:** declarative infrastructure lifecycle (state + plan).
    - **Ansible:** procedural, agentless configuration over SSH.
    - **Packer:** bakes the Ansible result into an immutable image.
22. *Mutable or immutable?*
    - **Controllers:** hybrid; immutable image plus secrets and config pushed at configure time.
    - **kubeadm cluster and control-plane VMs:** mutable; managed by re-running Ansible.
23. *How do you deploy and roll back the control plane?* orbit-delivery Ansible deploys systemd-wrapped Docker containers. Release = version bump in group_vars; migrations run as a one-off container; rollback = old version (migrations only go forward).

**Debugging / QA**

24. *A child job "hangs". How do you triage?*
    1. In the console, tell an executor wait (§6.3) from NPS polling (§8) from a real stall.
    2. Check how the runner classified it.
    3. Check with `kubectl` or CDA.
    4. Look it up in [failure-modes.md](failure-modes.md).
25. *How do results reach Radar?* One `POST Test/TestRecord` with inline suites and cases on the master BRID. The error reason goes in the case name, because a case has no error field.

---

## 14. Corrections to older notes

| Old claim | Reality | Where it was wrong |
|---|---|---|
| orbit-provisioner provisions build agents | it provisioned **controllers**, and it is retired | `repos/orbit-provisioner/CLAUDE.md`, workspace CLAUDE.md row |
| NRA uses port 7071 | NRA uses **9092**; 7071 is AASDK | `orbit-nps-internals.md` §8 |
| NPS clones nodes from PDSTemplates | from **Reference-cda-gold** (vSphere) or prod-ready GCP images | `orbit-vm-templates.md:114` |
| K8s pod templates are managed in the UI | rendered at configure time by `jcasc.py` + `kubernetes.j2` from Radar `dockerImage/images` | `reference_provisioning_routing` memory |
| "GKE/EKS" are misnomers for kubeadm | there are three real clouds: kubeadm + managed GKE + managed EKS | old memory (rewritten 2026-12-14) |
| shared-libraries JCasC is rendered at boot | rendered at **bake** time by Ansible | `orbit-jenkins-masters.md` |
| prod lists only "Released" templates | filter is `name`/`version` labels and no `deprecated` label; there is no released filter | older knowledge doc |
| Radar 4.40 is deployed | 4.44.0.1 on QA and PROD (2026-12-10) | `orbit-delivery.md` |
| pipeline-common is loaded with `@Library('pipeline-common')` | it's the implicit library `orbit`; `@Library` **fails** | `repos/pipeline-common/CLAUDE.md` |

---

## 15. Hands-on exercises (QA-safe, read-only)

1. **Proxy redirect.** Run `curl -sk -o /dev/null -w '%{http_code} %{redirect_url}\n' https://jenkins-qa.orbit.corp.entsec.com/product/ProTeTo/` and look at the lowercase 301.
2. **Radar config.** Run the Radar MCP `list_build_config_values_for_group` for `JENKINS_CONFIG` and `ORBIT_PYPELINE`. Find `containerCap` and `CDA_POLLING_*`. Never print token or cert values.
3. **Templates.** Run `list_provisioning_templates`. Map each template to its Packer image name.
4. **Clouds on a controller.** In the QA script console, run `Jenkins.instance.clouds.each{ c -> println c.name; c.templates.each{ println "  "+it.label } }`. Is there a `kubernetes` cloud? (That's the §5 NPE question.)
5. **NPS sequence.** In an NPS_Tests console, find createPod → getJobStatus loop → getPodBuildJsonForJob → SSH launch → BuildRecord. Compare with [build-log-anatomy.md](build-log-anatomy.md).
6. **Capacity.** Queue 5 `mlos3_latest` jobs on QA, watch the 4th and 5th wait for an executor, and explain why using §6.3.
