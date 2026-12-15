# Ticket 3: Build Node Provisioning — How Fresh Compute Appears On Demand

> **Prerequisites:** [00 — Foundations](00-foundations.md) (VMs, containers, IaC, cloud), [01 — Orbit Universe](01-orbit-overview.md) (subsystems), [02 — Jenkins Multi-Tenancy](02-jenkins-multi-tenancy.md) (golden images, masters)

---

## Layer 1 — The Foundation (explain it to a 10th grader)

### The Staffing Agency Analogy

Imagine you run a chain of restaurants (product teams). Each restaurant has a head chef (Jenkins master) who plans the menu and coordinates the kitchen. But the head chef doesn't cook — they need line cooks (build nodes) to actually prepare the food.

Here's the problem: you can't keep 100 cooks on salary 24/7 when orders come in bursts. On Monday lunch rush, Restaurant A needs 15 cooks. By Tuesday morning, zero. Meanwhile Restaurant B gets slammed Tuesday afternoon.

The solution? **Two staffing agencies:**

```
                        ┌─────────────────────────┐
                        │   Restaurant Chain HQ    │
                        │   (Radar / Control Plane)│
                        └─────────┬───────────────┘
                                  │
                   ┌──────────────┴──────────────┐
                   │                             │
          ┌────────▼────────┐          ┌─────────▼────────┐
          │  Agency A       │          │  Agency B        │
          │  (orbit-        │          │  (NPS — Node     │
          │   provisioner)  │          │   Provisioning   │
          │                 │          │   Service)       │
          │  Handles GCP    │          │  Handles         │
          │  cloud workers  │          │  everything:     │
          │  (new system)   │          │  vSphere, AWS,   │
          │                 │          │  GCP, Mac, ARM   │
          │                 │          │  (legacy system) │
          └─────────────────┘          └──────────────────┘
                   │                             │
          ┌────────▼────────┐          ┌─────────▼────────┐
          │  GCP VMs with   │          │  VMs on VMware,  │
          │  pre-baked       │          │  AWS EC2, GCP,   │
          │  tools installed │          │  Mac Parallels   │
          └─────────────────┘          └──────────────────┘
```

**Agency A (orbit-provisioner)** is the new, modern agency. It only works with one venue type (GCP cloud VMs), but it's fast and automated. Radar sends it a message ("I need a Linux cook at 10 AM"), and it spins up a pre-trained cook from a template.

**Agency B (NPS)** is the veteran agency. It's been around forever, works with every kitchen type (Windows, Linux, macOS), can source from multiple staffing pools (VMware data centers, Amazon cloud, Google cloud, Mac Minis), and has a "hot standby" program — cooks who show up pre-dressed and ready to work in seconds instead of minutes.

When a restaurant needs a cook:
1. The head chef checks: "Do I already have a cook in the kitchen?" (K8s pod template match)
2. If yes → use the ready cook (container in Kubernetes — fast, cheap, like a prep cook already standing in the kitchen)
3. If no → call the staffing agency to hire a temporary cook (VM provisioning — slower but can handle any cuisine)

After the meal is served (build completes), the temporary cook leaves and the staffing agency reclaims them. The restaurant only pays for the time actually used.

### Why does this matter?

Without on-demand provisioning, Orbit would need to keep thousands of VMs running 24/7 — most sitting idle. That costs hundreds of thousands of dollars. On-demand provisioning means:
- **Cost**: only pay for what you use
- **Isolation**: every build gets a clean machine, no leftover state from previous builds
- **Scale**: handle 100 simultaneous builds across 43 different OS/tool combinations
- **Freshness**: every build starts with a known-good environment (no "works on my machine" problems)

---

## Layer 2 — How It Works (architecture and flows)

### The Two Provisioning Systems

Orbit has **two completely separate systems** for creating build nodes. This isn't a mistake — it's a migration in progress from the legacy VMware-based system to the modern GCP-based one.

| Aspect | orbit-provisioner (new) | NPS (legacy) |
|---|---|---|
| **Language** | C# / .NET 8 | Groovy / Java |
| **Cloud targets** | GCP only | vSphere, AWS, GCP, Parallels, WADK |
| **Trigger** | Radar → AMQP message | orbit-pypeline CLI → ePortal → CDA |
| **Scope** | GCP build-agent VMs only | All non-K8s build nodes + CDA test pods |
| **Speed** | ~2-3 min (GCE from template) | ~5-15 min (clone from vSphere snapshot) |
| **Scale** | Growing (GCP migration) | Hundreds of nodes/day (production workhorse) |
| **Pre-warming** | No (relies on fast GCE boot) | Yes — HotSpare pool of snapshot-ready VMs |

**Important clarification:** Despite what some docs say, orbit-provisioner does **NOT** provision Jenkins controller servers. It provisions build-agent VMs in GCP. Jenkins controller VMs are a separate (less documented) process.

### The Third Path — Kubernetes Containers

Most Linux builds don't use either provisioner. They run as **K8s pod containers** directly on the Jenkins cluster — no VM needed at all. This is the fastest path (~10-30 seconds to start):

```
                     Build request arrives
                            │
                     ┌──────▼──────┐
                     │ node.groovy │
                     │ mapLabel()  │
                     └──────┬──────┘
                            │
                 ┌──────────▼──────────┐
                 │  Is there a K8s     │
                 │  pod template for   │──── Yes ───┐
                 │  this label?        │            │
                 └──────────┬──────────┘            │
                            │ No                    │
                 ┌──────────▼──────────┐   ┌───────▼────────┐
                 │  NPS VM path        │   │  K8s container  │
                 │  pypeline calls     │   │  path           │
                 │  provisionNode()    │   │  Run inside     │
                 │  → full VM clone    │   │  build-container│
                 │  from template      │   │  of pod         │
                 └─────────────────────┘   └────────────────┘
```

### The 43 Build Node Labels

Every Orbit build specifies a **label** — a string that says what kind of machine it needs. There are 43 labels in the fleet:

| OS Family | Count | Examples | Dispatch |
|---|---|---|---|
| Windows | 10 | `w2k22-orbit`, `w2k16-ens-orbit`, `w2k22-docker-orbit` | Mostly NPS VMs; `w2k22-docker-orbit` is K8s |
| macOS | 7 | `osx11p52-x11-orbit`, `osx12p66-x14-trellix-orbit` | Always NPS VM (no macOS containers) |
| Mainstream Linux | 21 | `rhel81_latest`, `ubuntu2204`, `debian11` | Mix of K8s containers and NPS VMs |
| Amazon Linux | 2 | `amazon_linux2`, `amazon_linux2023` | NPS VMs (AWS EC2) |
| SLES | 2 | `sles12`, `sles15` | NPS VMs |
| Special Linux | 2 | `mlos3_latest`, `linux-mlos3-orbit` | K8s containers |

**Key insight:** The same label name can exist in BOTH K8s and vSphere. Whether a label dispatches to a container or a VM depends on the **live Jenkins controller's kubernetes cloud plugin config**, not on the label name alone. The platform team manages this mapping through the Jenkins UI — it's not in any code repo.

### How Label Routing Actually Works

The decision logic lives in `pipeline-common/vars/node.groovy`:

```
1. mapLabel(label)
   │  Consult Radar config group "CDA_TEMPLATES"
   │  Rewrite legacy aliases → canonical names
   │  (23 rewrites: e.g. "w2k16_latest" → "w2k16-orbit")
   │
2. utils.getCloudTemplateDetails(canonicalLabel)
   │  Query the live Jenkins kubernetes cloud plugin:
   │  Jenkins.getInstance().clouds
   │    .find{it.name=='kubernetes'}
   │    .templates.find{ it.label.split(' ').contains(label) }
   │
3. Branch:
   ├── Template found → K8s container path (fast, ~10-30s)
   │     Run inside the pod's build-container
   │
   └── No template → NPS VM path (slower, ~5-15 min)
         pypeline.provisionNode(label, osType, options)
         → orbit nps provision-node CLI
         → ePortal → CDA clones VM from template
```

**One pod template can bind multiple labels.** For example, one template with label `mlos3 mlos3_latest mlos3_latest-old mlos3_stable` serves four different label requests — all route to the same container image.

### The Build Node Lifecycle

```
┌──────────────────────────────────────────────────────────────┐
│                    BUILD NODE LIFECYCLE                       │
│                                                              │
│  ┌──────────┐  ┌───────────┐  ┌──────────┐  ┌────────────┐ │
│  │ Provision │→ │  Connect  │→ │  Execute │→ │  Teardown  │ │
│  │           │  │           │  │          │  │            │ │
│  │ Clone VM  │  │ SSH/JNLP  │  │ Build    │  │ Release    │ │
│  │ from      │  │ agent     │  │ steps    │  │ lease,     │ │
│  │ template  │  │ connects  │  │ run on   │  │ destroy    │ │
│  │ or start  │  │ back to   │  │ the node │  │ VM, remove │ │
│  │ K8s pod   │  │ Jenkins   │  │          │  │ Jenkins    │ │
│  │           │  │ master    │  │          │  │ agent      │ │
│  └──────────┘  └───────────┘  └──────────┘  └────────────┘ │
│                                                              │
│  ← 5-15 min →  ← 1-5 min →   ← varies →   ← 1-2 min →    │
│                                                              │
│  Hard ceiling: 24 hours total (node.groovy timeout)          │
└──────────────────────────────────────────────────────────────┘
```

---

## Layer 3 — Under the Hood (expert implementation details)

### 3.1 orbit-provisioner — The GCP Provisioning Service

orbit-provisioner is a C# ASP.NET Core 8 application that listens on RabbitMQ queues for VM lifecycle commands.

#### Architecture

```
Radar Backend
     │
     │  publishes AMQP messages
     ▼
┌─────────────────────────────────────────────────┐
│              orbit-provisioner                   │
│                                                  │
│  Program.cs → registers 4 BackgroundServices     │
│                                                  │
│  ┌──────────────┐  ┌──────────────────────────┐ │
│  │ MessageListener│ │  MessageListener         │ │
│  │ <Provision>    │ │  <Configure>             │ │
│  │ Queue: provision│ │  Queue: configure        │ │
│  └───────┬────────┘ └──────────┬───────────────┘ │
│          │                     │                  │
│  ┌───────┴────────┐  ┌────────┴───────────────┐ │
│  │ MessageListener│  │ MessageListener         │ │
│  │ <Destroy>      │  │ <Restart>               │ │
│  │ Queue: destroy │  │ Queue: restart           │ │
│  └───────┬────────┘  └────────┬───────────────┘ │
│          │                     │                  │
│          └──────────┬──────────┘                  │
│                     ▼                             │
│           ┌─────────────────┐                     │
│           │  GcpProvisioner │                     │
│           │  (IProvisioner) │                     │
│           └────────┬────────┘                     │
│                    │                              │
│           ┌────────▼────────┐                     │
│           │ GceInstanceUtils│                     │
│           │ Google.Cloud    │                     │
│           │ .Compute.V1 SDK│                     │
│           └─────────────────┘                     │
└─────────────────────────────────────────────────┘
```

#### Four AMQP Queues

Each queue has a dedicated `MessageListener<TMessage, TProcessor>` — a generic `BackgroundService` that deserializes JSON, calls the processor, and auto-acks.

| Queue | Message Type | Processor | GcpProvisioner Method |
|---|---|---|---|
| `provision` | `MachineProvisionRequest` | `ProvisionProcessor` | `CreateInstanceFromTemplate()` |
| `configure` | `MachineConfigureRequest` | `ConfigureProcessor` | `ConfigureVM()` |
| `destroy` | `MachineOperationRequest` | `DestroyProcessor` | `DestroyVM()` |
| `restart` | `MachineOperationRequest` | `RestartProcessor` | `RebootVM()` |

#### Provision Flow

```
1. Radar publishes MachineProvisionRequest to "provision" queue
     { Name, Version, VMSize, Active, ProductId, ... }

2. GcpProvisioner.CreateInstanceFromTemplate()
     │  Template name = "{Name}-{Version-with-dashes}" (pre-baked GCE image)
     │  Uses Google.Cloud.Compute.V1.InstancesClient
     │  Polls operation up to 10 minutes via PollUntilCompletedAsync
     │  Reports status to Radar: ReportSuccessAsync(id, "Provisioning", ip)
     ▼
3. If Active=true:
     │  Re-enqueue self to CONFIGURE queue
     │  GcpProvisioner.ConfigureVM()
     │    SSH into VM as 'orbit' user
     │    Upload payload.json to /home/orbit/payload.json (chmod 600)
     │    Run: /home/orbit/configure.py | tee /tmp/configure.log
     │  Report to Radar: ReportSuccessAsync(id, "Ready", ip)
     │
   If Active=false:
     Report to Radar: ReportSuccessAsync(id, "StandBy", ip)
```

#### payload.json — The Birth Certificate

orbit-provisioner writes a `payload.json` via SFTP before running configure.py. This file is the bridge between the provisioning system and the Jenkins golden image's configure.py boot script (covered in [Ticket 2](02-jenkins-multi-tenancy.md)):

```json
{
  "action": "PROVISION",
  "orbit_environment": "qa",
  "product_id": 365,
  "product_name": "ProTeTo",
  "ip_address": "10.128.0.42",
  "vm_size": "e2-standard-8",
  "secrets": {
    "aws_access_key_id": "...",
    "aws_secret_access_key": "...",
    "cda_token": "...",
    "ldap_password": "...",
    "kubernetes_token": "...",
    "signing_token": "...",
    "radar_service_password": "...",
    "artifactory_password": "...",
    "bmpm_service_account": "...",
    // ~18 credentials total
  }
}
```

The secrets block contains approximately 18 credentials needed by the Jenkins master and its build infrastructure — AWS keys, LDAP, K8s, signing service, Radar, Artifactory, and more. These are the actual secrets (not references to a vault) — making payload.json extremely sensitive (hence chmod 600).

#### State Machine

```
                    ┌──────────┐
     provision ───→ │Provisioning│
     queue msg      └─────┬────┘
                          │
              ┌───────────┴───────────┐
              │                       │
        Active=true              Active=false
              │                       │
        ┌─────▼─────┐          ┌──────▼───┐
        │Configuring │          │ StandBy  │
        └─────┬──────┘          └──────────┘
              │
        ┌─────▼────┐
        │  Ready   │
        └─────┬────┘
              │
     destroy  │    restart
     queue msg│    queue msg
              │         │
        ┌─────▼────┐   │
        │ Destroyed│   │
        └──────────┘   │
                  ┌────▼─────┐
                  │Restarting│ → Ready
                  └──────────┘
```

All state transitions are reported back to Radar via `ReportSuccessAsync()`.

---

### 3.2 NPS — The Node Provisioning Service (Legacy Workhorse)

NPS is a Groovy/Java monolith with **437+ classes** in the `com.mcafee.mis.aasdk` package. It's the production workhorse that handles all non-K8s build node provisioning.

#### Core Architecture

```
┌──────────────────────────────────────────────────────────────┐
│                        NPS (ProvJob)                         │
│                                                              │
│  Entry: java -jar nps.jar --guid {guid} --step {step}       │
│                           --jqmFqdn {host}                   │
│                                                              │
│  ┌─────────────┐    ┌──────────┐    ┌──────────────────┐    │
│  │   ProvJob    │    │  OSLayer │    │  Machine (per VM)│    │
│  │  (2960 lines)│───→│ pod-level│───→│  ┌────────────┐ │    │
│  │  main entry  │    │ orchestr.│    │  │ Provision  │ │    │
│  │  step dispatch│   │          │    │  │ interface  │ │    │
│  └──────┬───────┘    └──────────┘    │  └─────┬──────┘ │    │
│         │                            │        │        │    │
│         │ fetches PBJ from JQM       │   ┌────┴────┐   │    │
│         ▼                            │   │Cloud    │   │    │
│  ┌─────────────┐                     │   │Provider │   │    │
│  │  JQM (Job   │                     │   │Factory  │   │    │
│  │  Queue Mgr) │                     │   └────┬────┘   │    │
│  │  orchestrator│                    │        │        │    │
│  └─────────────┘                     │   ┌────┴────┐   │    │
│                                      │   │vSphere │   │    │
│                                      │   │AWS     │   │    │
│                                      │   │GCP     │   │    │
│                                      │   │Parallels│  │    │
│                                      │   │WADK    │   │    │
│                                      │   │NoOp    │   │    │
│                                      │   └────────┘   │    │
│                                      └──────────────────┘    │
│                                                              │
│  ┌────────────┐  ┌────────────┐  ┌──────────────────────┐   │
│  │ NRA Client │  │ AppLayer   │  │ AASDK HTTP Servlet   │   │
│  │ (remote    │  │ (software  │  │ (Jetty REST API      │   │
│  │  execution)│  │  deploy)   │  │  for external calls) │   │
│  └────────────┘  └────────────┘  └──────────────────────┘   │
└──────────────────────────────────────────────────────────────┘
```

#### Step Dispatch

NPS is invoked with a `--step` parameter that determines what it does:

| Step | Method | Purpose | Used by |
|---|---|---|---|
| `ORBIT_PROV` | `ORBIT_PROV()` | Provision Jenkins build node VM | Orbit builds |
| `NPS_PROV` | `NPS_PROV()` | Provision CDA test pod (multi-VM) | CDA testing |
| `BUILD_CTRL` | `jobBuildController()` | Deploy software after pod is up | CDA testing |
| `CLEAN_ENV` | `jobReapPod()` | Tear down environment | Both |
| `NPS_DESTROY` | `NPS_DESTROY()` | Destroy pod VMs | Both |
| `RED_MOVE` | `RED_MOVE()` | Migrate VMs to isolated red-zone | Security testing |
| `RED_CONF` | `RED_CONF()` | Configure in red zone | Security testing |
| `NPS_SNAPSHOT_*` | `createPodReuseSnapshot()` | Create snapshot for reuse | CDA testing |

For Orbit builds, the key step is `ORBIT_PROV`.

#### The PBJ — Pod Build JSON

NPS's central data document is the **PBJ (Pod Build JSON)**, fetched from JQM by GUID at startup. It's a comprehensive description of what to build:

```json
{
  "jobGuid": "abc-123-def",
  "aasdkPort": 7071,
  "automationDir": "C:\\Automation",
  "machines": [
    {
      "name": "build-node-01",
      "masterVM": "RHEL81-Base-Template",
      "role": "client",
      "provisioning": "gcp",
      "os_type": "LINUX",
      "os_version": "REDHAT8X",
      "memory": 8192,
      "cpus": 4,
      "ip": "10.x.x.x"
    }
  ],
  "VCenterInfo": { "host": "...", "datacenter": "...", "cluster": "..." },
  "networks": [ ... ],
  "appLayer": [ ... ]
}
```

The `provisioning` field in each machine entry determines which cloud provider implementation gets used.

#### Cloud Provider Abstraction

All cloud providers implement the same `Provision` interface:

```groovy
interface Provision {
    boolean provision()        // create VM from template/AMI
    boolean delete()           // destroy VM
    boolean powerOn(...)       // start VM
    boolean powerOff()         // stop VM
    boolean reboot()           // restart VM
    boolean isValid()          // health check
    boolean isPoweredOn()      // power state
    String getIpAddress(...)   // get VM IP
    int checkIfVMExists()      // -1=error, 0=absent, 1=exists
    // + snapshot, network adapter, guest program execution methods
}
```

**Six implementations:**

| Provider | Class | SDK/API | Used For |
|---|---|---|---|
| **vSphere** | `VSphere.groovy` | yavijava VIM25 (local JAR) | Legacy Windows/Linux VMs in VMware data centers |
| **AWS** | `AWS.groovy` | AWS SDK v2 EC2 | Amazon Linux builds, some special workloads |
| **GCP** | `GCP.groovy` | Google Cloud Compute v1 | GCP-migrated Linux builds |
| **Parallels** | `Parallels.groovy` | Parallels API | macOS builds on Mac Mini hosts |
| **WADK** | `WADK.groovy` | Windows ARM Dev Kit API | Windows ARM builds |
| **NoOperation** | `NoOperation.groovy` | None | Testing/passthrough |

#### ORBIT_PROV Flow — How a Build Node VM Gets Created

Three sub-modes exist, from fastest to slowest:

**HotSpare Consume (instant — seconds):**
```
ORBIT_PROV (isHotSpareConsume=true)
  │
  findVMByMoRefId()         ← locate pre-baked warm VM by managed-object ID
  rename VM to target name  ← claim it for this build
  waitForNra()              ← NRA already running from bake step
  → node immediately available (~seconds)
```

**HotSpare Create (pre-baking for later consumption):**
```
ORBIT_PROV (isHotSpareCreate=true)
  │
  setupNraFiles()           ← stage NRA (Native Rest Agent) binaries
  checkVMExists()           ← skip if already baked
  provisionEntirePod()      ← clone + configure VM from template
  createSnapshotEx(HOTSPARE)← snapshot the ready state
  powerOn()                 ← boot the VM
  waitForNra()              ← wait for NRA HTTP endpoint on port 7071
  freeLease()               ← store as warm spare in ePortal
```

**Standard Provision (full clone — minutes):**
```
ORBIT_PROV (neither flag set)
  │
  provisionEntirePod()      ← full VM clone from vSphere/AWS/GCP template
  waitForNra()              ← wait for NRA HTTP endpoint
  → node ready (~5-15 minutes)
```

**Critical detail:** NPS does NOT register the agent with Jenkins. NPS confirms the VM is alive by checking NRA responds on port 7071. The Jenkins connect-back (JNLP agent or SSH connection) is handled externally by orbit-pypeline / the Jenkins controller after NPS signals completion.

#### 3.2a — The orbit-pypeline CDA `createPod` Payload (Annotated)

When `pypeline.groovy` calls `orbit nps provision-node`, Python constructs this dict in `orbit_pypeline/lib/nps/helpers.py` and POSTs it to CDA as `createPod`. Every field annotated:

```python
# orbit_pypeline/lib/nps/helpers.py — get_payload(options)
{
    'Config_Id': config.get_value(f'CDA_{node_os}_CONFIGID'),
    # ^ Radar-fetched UUID that selects the VM template (vSphere snapshot)
    #   CDA_WIN_CONFIGID  → Windows image; CDA_LINUX_CONFIGID → CentOS/RHEL.
    #   Per-environment: QA and PROD point to different vSphere clusters.
    #   Comes from the lazy Radar config singleton (fetched once, cached in memory).

    'Execute_Inputs': {
        'Type': 'LEASE',
        # ^ Requests a time-limited VM, NOT a permanent allocation.
        #   CDA enforces 24 h max on all LEASE requests.
        #   Complemented by node.groovy's timeout(24h) on the Groovy side.
    },

    'Modify_Inputs': {
        'Cost_Center_Info': {
            'Cost_Center':    cost_center_details['CostCenter'],
            'Business_Group': cost_center_details['BusinessGroup'],
            'Business_Unit':  cost_center_details['BusinessUnit'],
            # ^ Required for billing attribution. Fetched from a separate CDA
            #   cost-center API using the product's cost-center ID from Radar.
            #   Missing or wrong → CDA HTTP 400 before any VM is created.
        },

        'Product_Changes': [],
        # ^ Always empty in the standard Orbit flow. Exists for product-layer
        #   software customization that Orbit doesn't use.

        'Machine_Changes': [{
            'Name':   options['label'],
            # ^ The build-node label string from the Jenkinsfile, e.g. 'win10-x64',
            #   'debian11-x64'. CDA maps this to a vSphere template name.
            #   Wrong label → CDA silently provisions the default template,
            #   which may lack the required tools. No error is raised.

            'Action': 'singlevm',
            # ^ Always 'singlevm'. CDA also supports 'multivm' (for NPS test pods
            #   with multiple machines), but Orbit builds only ever use one VM.

            'Attributes': {
                'cpus':   cpu,           # int — from Jenkinsfile machineAttributes or default
                'memory': memory * 1024, # Groovy passes GB; Python converts to MB here.
                                         # CDA requires MB. Missing conversion = wrong-sized VM.
            }
        }],

        'User_Parameters': {
            'OrbitProduct': options['product_name'],
            # ^ Human-readable product name (e.g. 'ProTeTo', 'ENS'). Shows up in
            #   CDA audit logs and cost reports for charge-back to product teams.

            'ORBIT_ENV': options['vsphere_folder'],
            # ^ One of: DEV, STAGE, PROD, TEST.
            #   Controls which vSphere folder/cluster the VM lands in.
            #   Set from $ORBIT_ENV in the Jenkinsfile / Radar environment config.

            'PUBLIC_KEY': os.getenv('ORBIT_NODE_PUBLIC_SSH'),
            # ^ SSH public key injected into the VM's authorized_keys during boot.
            #   The pypeline pod holds the matching private key ('orbit_node_ssh'
            #   Jenkins credential). Missing → VM provisions, but SSH connection
            #   fails silently; pypeline hangs waiting for the agent to come online.
        }
    }
}
```

**Where the response goes:** CDA returns a `JobGuid`. Python polls `getJobStatus?jobGuid=<guid>` until status is `COMPLETED` (then parses IP + hostname from a double-JSON-encoded PBJ in the response body), or `COMPLETED_WITH_ERROR` / timeout (triggers `freeLease` + raises). The parsed IP and hostname return to Groovy as a JSON object on stdout.

#### 3.2b — NPS Groovy Code Paths (Annotated)

The following code is from the actual NPS source in `repos/PDS-NPS/`. Full deep-dive in [Ticket 19 — Part B](19-provisioning-deepdive.md).

**ProvJob.main() entry point and finally block:**

```groovy
// repos/PDS-NPS/src/main/groovy/com/mcafee/mis/aasdk/ProvJob.groovy
static void main(String[] args) {
    // Parse CLI args: --guid, --step, --jqmFqdn, --radarfqdn, ...
    def parsedArgs = parseArgs(args)
    m_jobGuid  = parsedArgs.guid    // e.g. "abc-123-def"
    m_stepName = parsedArgs.step    // e.g. "ORBIT_PROV"

    // Initialize Core: sets up Config (reads properties.json),
    // Log (writes to /npsjobs/{guid}/), Helper, Splunk
    m_aasdk = new Core(m_jobGuid, m_stepName, parsedArgs.jqmFqdn)

    // Fetch the full PBJ from JQM — this is the provisioning specification
    // GET http://{jqmFqdn}:9090/api/PodBuildJSON/findByJobID?id={guid}
    theWork = m_aasdk.Helper.getJobQueueData(m_jobGuid)

    try {
        bigTryCatch(args)  // dispatches to ORBIT_PROV(), NPS_PROV(), etc. based on --step
    } finally {
        // Always runs — updates JQM step status, notifies Resource Manager
        m_aasdk.Helper.addJobQueueData(m_jobGuid, m_stepName, exitCode)
        // → PATCH http://{jqmFqdn}:9090/api/JobQueueManagement/update
        //   { jobGuid, stepName, status: "SUCCESS"|"FAILURE"|"EXCEPTION", exitCode }

        BuildDone.callBuildDone()   // releases build slot in Resource Manager
        doEportalReportIn()         // notifies ePortal this step completed
        finishStep()                // JQM finalization

        // HotSpare-specific: register the baked VM as a warm spare
        if (0 == exitCode && callFreeLeaseInEportal && !isDev()) {
            Helper.doEportalFreeLease(m_aasdk, m_aasdk.Config.getJobGuid())
            // → GET https://{eportalHost}/Services/Provisioning/CDAAPI/freeLease/{jobGuid}
        }
    }
}
```

**GCP.groovy provision() and power-on — the actual Groovy:**

```groovy
// repos/PDS-NPS/src/main/groovy/com/mcafee/mis/aasdk/os/provision/GCP.groovy

// checkIfVMExists — idempotency check before provision
int checkIfVMExists() {
    try {
        def instance = m_gcpRest.executeRest("instances", "get")
        // → GET https://compute.googleapis.com/compute/v1/projects/{project}/zones/{zone}/instances/{name}
        return instance ? 1 : 0
    } catch (NotFoundException ex) {
        return 0   // GCP 404 = not found, not an error
    } catch (Exception ex) {
        return -1  // real error
    }
}

// provision() — called from provisionEntirePod() in ORBIT_PROV
boolean provision() {
    def exists = lookupInstanceAllZones()  // searches all configured zones
    if (exists) {
        m_log.info("${m_machineName} already exists — skipping provision")
        return true
    }
    return createInstance()
}

// _shutdown() — graceful stop with poll
boolean _shutdown(boolean waitForShutdown) {
    m_gcpRest.executeRest("instances", "stop")
    // → POST https://compute.googleapis.com/.../instances/{name}/stop

    if (!waitForShutdown) return true

    // Poll max 120s, 5s interval (24 polls) for TERMINATED state
    def elapsed = 0
    while (elapsed < 120) {
        def status = m_gcpRest.executeRest("instances", "get")?.status
        if (status == "TERMINATED") return true
        Thread.sleep(5000)
        elapsed += 5
    }
    return false  // timeout — may still be running
}

// _powerOnSingleVm() — start VM and wait for guest agent
boolean _powerOnSingleVm(boolean waitForRunning) {
    m_gcpRest.executeRest("instances", "start")
    // → POST https://compute.googleapis.com/.../instances/{name}/start

    if (!waitForRunning) return true

    // Poll max 180s, 5s interval (36 polls) for guest agent
    def elapsed = 0
    while (elapsed < 180) {
        if (isGuestAgentRunning()) return true  // checks GCP GuestAttributes
        Thread.sleep(5000)
        elapsed += 5
    }
    return false
}
```

**JQM step status update pattern** — NPS calls this after every major operation:

```groovy
// Helper.groovy — JQM status update
void updateStepStatus(String jobGuid, String stepName, String status, int exitCode) {
    def url = "http://${m_jqmFqdn}:9090/api/JobQueueManagement/update"
    def body = [
        jobGuid:  jobGuid,
        stepName: stepName,
        status:   status,    // "IN_PROGRESS", "SUCCESS", "FAILURE", "EXCEPTION"
        exitCode: exitCode
    ]
    doHttpPatch(url, toJson(body))
}

// Snapshot step injection — queues a follow-up step for next build
void injectSnapshotStep(String jobGuid, String snapshotName) {
    def url = "http://${m_jqmFqdn}:9090/api/JobQueueManagement/inject"
    def body = [
        jobGuid:   jobGuid,
        stepName:  "NPS_SNAPSHOT_${snapshotName}",  // e.g. "NPS_SNAPSHOT_POSTPROV"
        stepType:  "SNAPSHOT"
    ]
    doHttpPost(url, toJson(body))
}
```

**Constants.groovy key enums for Orbit:**

```groovy
// repos/PDS-NPS/src/main/groovy/com/mcafee/mis/aasdk/common/Constants.groovy

// Pod type — determines which ProvJob step handles this request
enum POD_TYPE {
    NPS_POD,          // CDA multi-VM test pod (multi-machine PBJ)
    ORBIT_NODE,       // ← Orbit build node (single VM, routes to ORBIT_PROV)
    ORBIT_CONTROLLER, // Jenkins controller VM
    HOTSPARE_POD
}

// Snapshot names — the tiers of VM reuse
enum PODREUSE_SNAPSHOTNAMES {
    POSTPROVISION,    // After VM clone, before deploy — skip clone next time
    POSTDEPLOY,       // After full deploy — skip everything next time
    HOTSPARE          // Pre-baked warm VM — instant (seconds vs minutes)
}

// Network type for ORBIT builds
enum NETWORK_TYPE {
    ORBIT_IPv4,   // Orbit-specific vSphere VLAN for legacy VMs
    ORBIT_GCP     // GCP subnet (us-central1) for GCP-migrated VMs
}
```

#### NRA — Native Rest Agent

NRA is the remote execution mechanism deployed onto every provisioned VM. It's a lightweight HTTP server that accepts command execution and file transfer requests:

| OS | NRA Location | Port |
|---|---|---|
| Windows | `{automationDir}\NRA\` | 7071 (default) |
| Linux | `{automationDir}/` | 7071 |
| macOS | `{automationDir}/NRA/` | 7071 |

Key operations:
- `waitForNra(timeoutSeconds)` — polls the NRA HTTP endpoint until it responds (the "NRA has arrived" / "NRA never appeared" log messages)
- `execute(cmd, timeoutMin, waitForResult)` — run a command on the remote VM
- File upload/download — transfer files to/from the remote VM

#### HotSpare and Snapshot System

NPS maintains three snapshot tiers for VM reuse:

| Snapshot Name | When Created | Purpose | Speed |
|---|---|---|---|
| `HOTSPARE` | During HotSpare bake | Pre-provisioned VM ready for instant assignment | Fastest — seconds |
| `POSTPROVISION` | After VM clone, before software install | Reuse OS baseline for new builds | Fast — skip clone step |
| `POSTDEPLOY` | After full software deployment | Reuse full stack (OS + tools + products) | Fastest for CDA — skip everything |

For CDA test pods (not Orbit builds), NPS dynamically injects `NPS_SNAPSHOT_POSTPROV` and `NPS_SNAPSHOT_POSTDEPLOY` steps into the JQM queue after initial provisioning. On subsequent builds, `handlePodReuse()` reverts to a snapshot instead of reprovisioning from scratch.

Snapshot concurrency is gated by the Resource Manager (RM) — NPS calls `GET /snapshotpermission` before creating any snapshot.

#### External Service Dependencies

NPS talks to four external services:

```
┌────────────┐     ┌──────────────┐     ┌───────────────┐
│    JQM     │     │   ePortal    │     │ Resource Mgr  │
│ (Job Queue │     │ (Secondary   │     │ (Concurrency  │
│  Manager)  │     │  coordinator)│     │  gating)      │
│            │     │              │     │               │
│ - PBJ fetch│     │ - Status     │     │ - Build mutex │
│ - Step     │     │   reports    │     │ - Pod storage │
│   status   │     │ - HotSpare   │     │ - Snapshot    │
│ - Step     │     │   free-lease │     │   permission  │
│   injection│     │              │     │ - Host slot   │
└────────────┘     └──────────────┘     │   release     │
                                        └───────────────┘
                                                │
                            ┌───────────────────┘
                            ▼
                   ┌──────────────┐
                   │    Radar     │
                   │ (Build       │
                   │  tracking    │
                   │  via RM)     │
                   └──────────────┘
```

#### The 24-Hour Hard Ceiling

`node.groovy` wraps the entire provision-execute-teardown cycle in:
```groovy
timeout([time: 1, unit: 'DAYS']) { ... }
```

This is **not overridable** from pipeline options. If a build + its node provisioning takes more than 24 hours, it's killed. This is the ultimate safety valve against runaway builds or stuck VMs.

#### Known Lease Leak Paths

When things go wrong, VMs can get "leaked" — provisioned but never cleaned up. Known leak conditions:

| Condition | Leaks? | Why |
|---|---|---|
| `provisionNode` throws after lease but before returning JSON | Yes | `nps` variable never assigned, finally block skips release |
| `create_pod` returns non-OK (`RuntimeError`) | Yes | No release on this code path in pypeline |
| `is_node_ready` returns `COMPLETED_WITH_ERROR` | Yes | Only the `TimeoutError` path releases |
| `wait_for_node` throws `TimeoutError` | No | pypeline calls `release_node` best-effort |
| `radar.getProductByShortName()` throws inside finally | Yes | Entire finally block aborts before reaching releaseNode |
| `releaseNode` itself throws | Partial | DumbSlave leaks in Jenkins, but VM is freed |
| Normal success or failure | No | Proper cleanup runs |

**Triage tip:** When investigating an orphan VM, grep the failed build's console log for `pypeline.releaseNode` — its absence means one of the leak paths above fired. Manual cleanup: `nps release-node --job-guid <guid>`.

#### Common Failure Modes

| Symptom | NPS Code | Root Cause |
|---|---|---|
| "NRA never appeared" | `NRADEPLOY` | VM booted but NRA binary failed to start; firewall blocking port 7071; wrong `automationDir` path |
| DNS check timeout | `DEPENDENT_INFRASTRUCTURE` | vCenter DHCP not registering IP in DNS within 10-minute window |
| Clone failed | `PROVISION` / `VSPHERE` | Template snapshot locked, insufficient datastore space, vCenter API timeout |
| AppLayer deploy timeout | `APPLAYER_TIMEOUT` | Installer hung (1800s / 30-min default); check if REBOOT flag needed mid-install |
| RM builddone fails | `JQM_FAILURE` | Resource Manager unreachable; retries 5x with 3s sleep |
| Snapshot permission denied | (RM returns non-200) | Too many concurrent snapshots; RM concurrency limit hit |
| HotSpare VM not found | — | moRefId points to deleted/renamed VM; HotSpare bake step may have failed |

---

### 3.3 orbit-docker — Container Image Factory

For builds that run in Kubernetes containers (the fast path), orbit-docker provides the pre-built Docker images.

#### Image Catalog

**62 Dockerfiles** covering 48 OS-variant images + 14 shared fragments:

| OS Family | Variants | Examples |
|---|---|---|
| RHEL/UBI | 8 versions | rhel7.2, 7.6, 7.9, 8.0, 8.1, 9, 9-arm, 10 |
| CentOS | 5 variants | centos6, centos6-32bit (x3), centos7 |
| Ubuntu | 10 variants | 14.04, 16.04, 18.04, 20.04, 22.04, 24.04 + ARM variants |
| Debian | 4 versions | debian9, 10, 11, 12 |
| Amazon Linux | 4 variants | AL2, AL2-arm, AL2023, AL2023-arm |
| SLES | 4 variants | sles12 (x2), sles15 (x2) |
| Others | 8+ | AlmaLinux, Oracle Linux, Rocky, Fedora, MLOS 2/3, SLOS, minideb |
| Utility | 2 | `k8-init-tools` (amd64 + arm) — initContainer carrying orbit-pypeline binary |

**No Windows Docker images** — Windows builds needing containers use the `w2k22-docker-orbit` K8s pod template, which is configured separately.

#### Two Dockerfile Patterns

**Older images (monolithic):** A single Dockerfile that does everything inline.

Using rhel81 as a representative example:
```dockerfile
FROM artifactory.trellix.com/orbit-base/rhel-base/ubi8:8.1

# Create orbit user (UID/GID 1000) — the Jenkins agent connection point
RUN groupadd -g 1000 orbit && useradd -u 1000 -g orbit -m orbit

# Install build toolchain
RUN yum install -y gcc cmake make git-lfs perl cpanminus ...

# Compile git 2.21 from source (distro git too old)
RUN curl https://github.com/.../git-2.21.0.tar.gz | tar xz && \
    make prefix=/usr/local all install

# Install Java, Maven 3.3.9, Ant 1.9.4, Groovy 2.5.6, Python3
RUN yum install -y java-11-openjdk-devel ...

# Install Bullseye code coverage tool
RUN rpm -ivh bullseye-*.rpm

# Configure SSH (port 22, key auth) — how Jenkins connects
RUN ssh-keygen -A && \
    mkdir /home/orbit/.ssh && \
    cat config/authorized_keys > /home/orbit/.ssh/authorized_keys

# Passwordless sudo for orbit user
RUN echo "orbit ALL=(ALL) NOPASSWD: ALL" >> /etc/sudoers

# Corporate proxy env vars
ENV http_proxy=http://proxy.trellix.com:3128
ENV https_proxy=http://proxy.trellix.com:3128

CMD ["/usr/sbin/sshd", "-D"]
```

**Newer images (composable fragments):** Use `INCLUDE+` (dockerfile-plus syntax) to compose from `__common__/` shared fragments:

```dockerfile
INCLUDE+ __common__/Dockerfile           # proxy env vars
INCLUDE+ __common__/Dockerfile.before    # orbit user, apt packages
# ... distribution-specific packages ...
INCLUDE+ __common__/Dockerfile.ssh       # sshd config
INCLUDE+ __common__/Dockerfile.after     # Bullseye, Ant, Maven, sudo, CMD
```

**Key observation:** No Jenkins agent JAR is baked into these images. The `orbit` user with SSH key auth is the connection point — Jenkins connects via SSH, not JNLP. This decouples the container image from the Jenkins version.

#### k8-init-tools — The InitContainer

The `k8-init-tools` image (built for both amd64 and arm64) is used as an **initContainer** in K8s pod templates. It carries the `orbit-pypeline` binary and copies it into a shared volume before the main build container starts. This is how pypeline gets onto K8s-based build nodes without baking it into every OS image.

#### Build Pipeline and Promotion

- **Jenkinsfile** at repo root: parameterized by `distribution` (folder name) and `projNodeLabel` (which node to build on)
- Logs into `artifactory.trellix.com` with stored credentials
- Uses `orbitDocker()` pipeline-common step for build/test/publish
- Images are pushed to `artifactory.trellix.com/orbit-docker-local/orbit/orbit-slave/`
- **Promotion is tag-based** within a single Artifactory repo — `ArtifactoryPromotion.groovy` re-tags a specific version as `latest`. There are no separate dev/QA/prod registries.

---

### 3.4 PDS-templates — VM Template Baking

PDS-templates creates vSphere VM templates using Packer and Ansible. These templates are the "master copies" from which NPS clones build-node VMs.

#### Scope and Limitations

This repo is **small and focused** — only 3 Linux templates:

| Template | Base ISO | Builder |
|---|---|---|
| CentOS 7 | `CentOS-7-x86_64-DVD-1810.iso` | vsphere-iso |
| CentOS Stream 9 | `CentOS-Stream-9-latest-x86_64-dvd1.iso` | vsphere-iso |
| RHEL 8 | `rhel-8.3-x86_64-dvd.iso` | vsphere-iso |

**No Windows or macOS templates** live here. Windows VM templates and macOS Parallels images are managed through separate (less visible) processes.

#### Packer Configuration

All templates use the `vsphere-iso` builder targeting:
- vCenter: `interop-vc01.beaeng.mfeeng.org`
- Datacenter: `INTEROP`
- Cluster: `DNV-K8-Cluster-Test`
- VM specs: 4 CPU / 8 GB RAM / 80 GB thin-provisioned disk

Each template injects a **kickstart file** (`ks.cfg`) that:
1. Partitions the disk (/, /boot, swap)
2. Creates an admin user with passwordless sudo
3. Configures the corporate proxy in `/etc/yum.conf` and `/etc/profile.d/proxy.sh`
4. For RHEL: activates the Red Hat subscription with an activation key

After kickstart, Packer runs the **Ansible provisioner** calling a playbook from the external `pds-k8s-setup-ansible` repo — the actual software installation (Kubernetes prerequisites, container runtimes, tooling) is defined there, not in this repo.

#### Build and Promotion

The Jenkinsfile uses Orbit pipeline-common steps (`prebuild{}`, `delivery{}`) and runs on a node labeled `ubuntu_with_packer`. The build creates a VM named `{OS}-{BUILD_VERSION}.{ORBIT_BUILD_NUMBER}`, converts it to a template (`convert_to_template: true`), and marks it complete in Radar.

There is **no visible MasterImage → Stage → Prod promotion tier** in this repo. Templates are built and used directly. If tier-based promotion exists, it's managed outside this repo.

---

### 3.5 Design Decisions and Trade-offs

#### Why Two Provisioning Systems?

| Decision | Rationale |
|---|---|
| **Keep NPS** (legacy) | Supports 5 cloud providers, HotSpare, CDA test pods — replacing it is a multi-year effort |
| **Add orbit-provisioner** (new) | GCP-native, cleaner architecture (AMQP + .NET 8), purpose-built for the GCP migration |
| **Run both in parallel** | Migration strategy: new labels go to orbit-provisioner, legacy labels stay on NPS, gradual cutover |

The risk of this dual system: two codebases doing similar things, two sets of failure modes to debug, two teams maintaining provisioning logic.

#### Why K8s Containers When You Have VMs?

| Containers (K8s) | VMs (NPS/provisioner) |
|---|---|
| Start in ~10-30 seconds | Start in ~5-15 minutes |
| Shared kernel, lightweight | Full OS, heavyweight |
| Perfect for standard Linux builds | Required for Windows, macOS, special hardware |
| Can't run Windows or macOS | Can run anything |
| Ephemeral by default | Can persist (HotSpare, snapshots) |

The K8s path handles the **volume** (most Linux builds), while VMs handle the **variety** (10 Windows labels, 7 macOS labels, special Linux variants like SLES and ARM).

#### Why No Jenkins Agent JAR in Docker Images?

Decoupling. If the Jenkins agent JAR were baked in, every Jenkins upgrade that changes the remoting protocol would require rebuilding all 48 Docker images. By using SSH-based connection, the container image is independent of the Jenkins version. The trade-off: SSH setup adds complexity (key management, sshd configuration) compared to the simpler JNLP approach.

#### Why FSSCM Instead of Building Tools into Images?

Same reasoning as the Jenkins multi-tenancy decision in Ticket 2 — FSSCM lets pipeline-common update without rebuilding images. The trade-off: the build node depends on the Jenkins master's filesystem mount being available and current.

---

### 3.6 Quick Reference

| Question | Answer |
|---|---|
| How does a build get a machine? | `node.groovy` checks K8s pod templates first (fast), falls back to NPS VM (slow) |
| Who decides K8s vs VM? | The live Jenkins controller's kubernetes cloud plugin config — not code, not Radar |
| What is NPS? | Groovy/Java monolith (437+ classes) that provisions VMs across 5 cloud providers |
| What is orbit-provisioner? | C# .NET 8 AMQP consumer that provisions GCP VMs only |
| What is HotSpare? | Pre-provisioned VMs sitting ready for instant assignment (seconds vs minutes) |
| What is NRA? | Native Rest Agent — HTTP server deployed on VMs for remote command execution |
| What is PBJ? | Pod Build JSON — NPS's input document describing what to provision |
| How many OS variants? | 43 labels across Windows, macOS, Linux, ARM |
| What is orbit-docker? | 62 Dockerfiles building container images for K8s-based builds |
| What's the hard timeout? | 24 hours — `node.groovy`'s `timeout([time: 1, unit: 'DAYS'])` |
| How do leaked VMs happen? | 5+ code paths where provisioning fails after lease but before cleanup |
| How to clean up a leaked VM? | `nps release-node --job-guid <guid>` |

---

*Next: [04 — The Two-Agent Dance](04-two-agent-dance.md) — How the provisioned node and the Jenkins controller actually coordinate: the pypeline pod, the build node, two execution lanes, and the decorator chain that wires it all together.*
