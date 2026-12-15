# Ticket 11: Kubernetes — How Containerized Builds Run at Scale

> **Prerequisites**: [00-foundations](00-foundations.md) (K8s, containers, Terraform), [02-jenkins-multi-tenancy](02-jenkins-multi-tenancy.md) (Jenkins masters, JCasC), [03-build-node-provisioning](03-build-node-provisioning.md) (NPS vs K8s routing), [04-two-agent-dance](04-two-agent-dance.md) (pypeline pod concept)

---

## Layer 1 — The Automated Warehouse

### What Problem Does This Solve?

When a build needs a Linux or ARM environment, Orbit has two options: spin up a full virtual machine (slow — minutes) or schedule a lightweight container on a pre-existing server (fast — seconds). Kubernetes is the system that handles the fast path.

### The Analogy: A Fulfillment Center

Imagine an Amazon-style fulfillment center. Orders (builds) arrive constantly. Each order needs a specific packing station — some need the standard belt (Linux x86), others need the heavy-duty bay (RHEL), and some need the overseas annex (ARM).

- The **warehouse manager** (K8s scheduler) automatically picks which shelf (worker node) has space for the next package (pod)
- Workers in the warehouse (worker nodes) are permanent staff — they show up every day and handle whatever packages come their way
- Each package gets a temporary workbench (pod) that's set up, used, and torn down when the order ships
- The manager tracks what each worker can handle — some workers are strong (32 GB RAM, x86) and some are nimble (16 GB, ARM)
- There's **no automatic hiring** — if the warehouse is at capacity, packages queue up. A human manager must decide to add more workers

Critically: **Orbit's own control room is NOT in this warehouse.** Radar, the provisioner, and the UI all live in a separate building (Docker on GCP VMs). The K8s warehouse exists purely for build work.

### Key Takeaway

Kubernetes in Orbit is a **build execution engine**, not a general-purpose platform. It runs build agent containers and nothing else. Orbit's own services deliberately avoid K8s to prevent a dependency loop (can't use K8s to manage the thing that manages K8s).

---

## Layer 2 — Architecture and Flows

### Cluster Topology

Orbit runs **3 independent K8s clusters** — one per environment. No federation, no shared control plane, no cross-env communication.

```
                    DEV                         QA                          PROD
            ┌────────────────┐         ┌────────────────┐         ┌────────────────┐
            │  K8s v1.28.7   │         │  K8s v1.28.7   │         │  K8s v1.28.7   │
            │  Calico v3.25  │         │  Calico v3.25  │         │  Calico v3.25  │
            │                │         │                │         │                │
            │ MASTER (1)     │         │ MASTER (1)     │         │ MASTER (1)     │
            │ CentOS 9       │         │ CentOS 9       │         │ CentOS 9       │
            │ vSphere on-prem│         │ vSphere on-prem│         │ vSphere on-prem│
            │                │         │                │         │                │
            │ WORKERS:       │         │ WORKERS:       │         │ WORKERS:       │
            │ 3x CentOS (vS) │         │ 3x CentOS (vS) │         │ 7x CentOS (vS) │
            │ 1x RHEL   (vS) │         │ 2x RHEL   (vS) │         │ 2x RHEL   (vS) │
            │ 1x RHEL ARM(AWS)│        │ 1x RHEL ARM(AWS)│        │ 1x RHEL ARM(AWS)│
            │ 1x AL ARM (AWS)│         │ 1x AL ARM (AWS)│         │ 1x AL ARM (AWS)│
            │ ─────────────  │         │ ─────────────  │         │ ─────────────  │
            │ Total: 6 nodes │         │ Total: 7 nodes │         │ Total: 11 nodes│
            └────────────────┘         └────────────────┘         └────────────────┘
```

### Hybrid Infrastructure — Two Data Centers

```
┌─────────────────────────────────────────┐     ┌──────────────────────────┐
│         ON-PREMISES (vSphere)           │     │     AWS (us-west-2)      │
│         INTEROP Datacenter              │     │                          │
│                                         │     │                          │
│  ┌─────────┐  ┌─────────┐ ┌─────────┐  │     │  ┌──────────┐           │
│  │ Master  │  │ CentOS  │ │  RHEL   │  │     │  │ RHEL ARM │           │
│  │ (API    │  │ Workers │ │ Workers │  │     │  │ Workers  │           │
│  │ Server) │  │ 12 CPU  │ │ 12 CPU  │  │     │  │ t4g.xl   │           │
│  │         │  │ 32 GB   │ │ 32 GB   │  │     │  │ 4 CPU    │           │
│  │         │  │ 500 GB  │ │ 500 GB  │  │     │  │ 16 GB    │           │
│  │         │  │         │ │ (DNV-   │  │     │  │ 50 GB    │           │
│  │         │  │ (VLAN   │ │  RedHat │  │     │  │          │           │
│  │         │  │  3700)  │ │  cluster)│  │     │  ├──────────┤           │
│  │         │  │         │ │         │  │     │  │ AL ARM   │           │
│  │         │  │         │ │         │  │     │  │ Workers  │           │
│  │         │  │         │ │         │  │     │  │ (same    │           │
│  │         │  │         │ │         │  │     │  │  specs)  │           │
│  └─────────┘  └─────────┘ └─────────┘  │     │  └──────────┘           │
│          Pod CIDR: 10.244.0.0/16        │     │   Joined via kubeadm    │
│          Calico VXLAN overlay           │     │   over corporate VPN    │
└─────────────────────────────────────────┘     └──────────────────────────┘
```

### How a Build Gets a K8s Pod

```mermaid
sequenceDiagram
    participant JM as Jenkins Master
    participant NG as node.groovy
    participant KP as Kubernetes Plugin
    participant KS as K8s Scheduler
    participant WN as Worker Node
    participant BC as build-container

    JM->>NG: Build starts, label = "rhel81_latest"
    NG->>NG: utils.getCloudTemplateDetails("rhel81_latest")
    Note over NG: Queries kubernetes cloud plugin<br/>for pod template matching this label

    alt Template found → K8s path
        NG->>KP: Request pod from kubernetes cloud
        KP->>KS: Create pod (nodeSelector: nodeType=rhel)
        KS->>WN: Schedule pod on matching worker
        WN->>BC: Start init container (copies pypeline tools)
        WN->>BC: Start build-container (sleep 9999999)
        WN->>BC: Start jnlp sidecar (connects to Jenkins)
        BC-->>JM: Agent online, ready for work
        JM->>BC: Execute build steps inside container('build-container')
        Note over JM,BC: Build runs...
        JM->>KP: Build done, release pod
        KP->>KS: Delete pod
    else Template NOT found → NPS/VM path
        NG->>NG: Fall through to pypeline.provisionNode()
        Note over NG: Full VM provisioned via NPS<br/>(see Ticket 3)
    end
```

### The Decision Gate — What Routes Where

The **single line of code** that determines K8s vs VM routing lives in `pipeline-common/vars/utils.groovy`:

```
getCloudTemplateDetails(label) → queries Jenkins kubernetes cloud plugin
    → found? → K8s pod
    → null?  → NPS VM
```

This is entirely runtime-driven. The same label can route differently across Jenkins masters if their pod template configuration differs.

| Category | Labels | Path | Why |
|---|---|---|---|
| K8s Docker labels | `mlos3_latest`, `rhel81_latest`, `linux-centos9x64-orbit-image-builder`, etc. | K8s | Docker images exist in Radar's dockerImage catalog |
| macOS (all) | `osx*`, `osxarm*` | Always VM | No macOS containers in K8s |
| Windows (all) | `w2k*` | VM (mostly) | Windows K8s is limited; `w2k22-docker-orbit` is the exception |
| ARM builds | ARM-labeled images | K8s (EKS) | Scheduled on AWS ARM workers |

---

## Layer 3 — Deep Implementation Details

### Terraform Infrastructure-as-Code

Each environment has its own directory in `orbit-k8s-clusters-terraform/` with identical `main.tf` + `variables.tf` but different `terraform.tfvars`.

#### Resource Types Managed

| Resource | Provider | Count (PROD) | Specs |
|---|---|---|---|
| `vsphere_virtual_machine.master` | vSphere | 1 | CentOS 9, K8s control plane |
| `vsphere_virtual_machine.worker_centos` | vSphere | 7 | 12 vCPU, 32 GB, 500 GB LVM |
| `vsphere_virtual_machine.worker_rhel` | vSphere | 2 | 12 vCPU, 32 GB, 500 GB LVM |
| `aws_instance.rhel_arm_instance` | AWS | 1 | t4g.xlarge (4 vCPU, 16 GB, 50 GB gp3) |
| `aws_instance.al_arm_instance` | AWS | 1 | t4g.xlarge (same specs) |
| `local_file` (inventory) | local | 2 | Ansible inventory from templates |

#### Terraform Variables (30 total)

| Category | Key Variables |
|---|---|
| **vSphere** | vcenter_server, vsphere_user/password, datacenter, cluster, datastore, resource_pool, network, template |
| **AWS** | region, AMI IDs, instance_type, key_name, security_groups, subnet_id |
| **VM Specs** | cpu_count, memory, disk_size, linked_clone |
| **Counts** | centos_worker_count, rhel_worker_count, rhel_arm_worker_count, al_arm_worker_count |
| **Control** | `action` = create \| add_worker \| remove_worker |

#### Lifecycle Scripts

```
create-cluster.sh          → terraform apply → kubeadm init → Calico → join workers → tools → labels
add-node.sh                → terraform apply -var 'action=add_worker' → refresh join token → setup new workers only
remove-node.sh             → terraform apply -var 'action=remove_worker' → drain → delete
destroy-cluster.sh         → full teardown (interactive confirmation)
```

**Important:** These scripts are **interactive** — they prompt for confirmation and expect `ROOT_PASSWORD` as an environment variable. Cluster operations are manual, not CI/CD automated.

#### Terraform Lifecycle Hooks

When a worker is **created**: its hostname is appended to `hosts-nodes-added`, which becomes the Ansible inventory for the `add-node.yml` setup playbook.

When a worker is **destroyed**:
- RHEL workers trigger `unsubscribe-rhel.yml` to deregister the RHEL subscription
- All workers inject the hostname into the `remove_nodes:` list in `env_variables`

### Pod Template Generation (JCasC)

Pod templates are **not static YAML** — they're dynamically generated at Jenkins master boot time by `configure.py`.

#### Generation Flow

```
Jenkins master boots
    → configure.py step 6 (configureJenkins)
    → GET /dockerImage/images (Radar API)
    → Each image → Jinja2 template (kubernetes.j2)
    → Two kubernetes clouds rendered:
        1. GKE (x86 Linux) — serverUrl from credentials
        2. EKS (ARM)       — serverUrl from credentials
    → Pod templates injected into JCasC YAML
    → Jenkins reloads configuration
```

#### Routing Logic in jcasc.py

```
Image NodeKey          → Cloud Target
──────────────────     ───────────────
arm-rh                 → EKS
arm-al                 → EKS
linux-arm64            → EKS
centos                 → GKE
rhel                   → GKE
linux-amd64            → GKE
(unknown)              → GKE (fallback, warning logged)
```

#### Pod Template Specification

Each Radar Docker image becomes a pod template with:

```yaml
kind: Pod
metadata:
  labels:
    # Label from Radar's dockerImage catalog
spec:
  activeDeadlineSeconds: 172800  # 48 hours max
  nodeSelector:
    nodeType: <from Radar NodeKey>  # centos | rhel | arm-rh | arm-al
  imagePullSecrets:
    - name: artifactorycred  # Docker registry auth
  initContainers:
    - name: k8-init-tools  # (or k8-init-tools-arm for ARM)
      # Copies orbit-pypeline into shared volume
  containers:
    - name: jnlp
      resources:
        requests: { cpu: 200m, memory: 256Mi }
    - name: build-container
      image: <from Radar>
      command: ["sleep", "9999999"]
      securityContext:
        privileged: true
        runAsUser: 1000
      resources:
        requests: { cpu: 1, memory: 2Gi }
        limits: { ephemeral-storage: 5Gi }
```

**Why `sleep 9999999`?** The build-container doesn't run a specific command. It starts sleeping, and Jenkins uses `kubectl exec` to run build commands inside it. This is the K8s equivalent of SSH-ing into a VM.

**Why privileged?** Build containers need Docker-in-Docker (building container images during CI), which requires privileged mode.

### The k8-init-tools Image — Annotated Dockerfile

The init container pattern requires a dedicated Docker image that carries only the `orbit` binary. Here's the actual Dockerfile for amd64 (the ARM variant is identical with `--platform=linux/arm64` added):

```dockerfile
# repos/orbit-docker/k8-init-tools/Dockerfile
# syntax = artifactory.trellix.com/orbit-dockerhub-remote/edrevo/dockerfile-plus

# Stage 1: Use Alpine (musl libc, curl available) to download the orbit binary
FROM alpine:3.20 AS downloader
RUN apk add --no-cache curl

# The binary URL can be overridden at build time for different versions
ARG PYPELINE_URL=https://files.orbit.corp.entsec.com/pypeline/orbit

RUN mkdir -p /staging/usr/local/orbit/pypeline \
    # Download with 3 retries — internal file server can be slow
 && curl -fsSL --retry 3 -o /staging/usr/local/orbit/pypeline/orbit "${PYPELINE_URL}" \
    # Make executable (downloaded as 0644 by curl)
 && chmod 0755 /staging/usr/local/orbit/pypeline/orbit \
    # Ensure all directories in staging are readable
 && chmod -R a+rX /staging

# Stage 2: Minimal runtime image
# busybox:1.36-musl is ~1.3 MB compressed — contains only shell utilities + cp
# We need 'cp' for the init container command (cp -rp /usr/local/orbit/pypeline/. /shared-pypeline/)
FROM busybox:1.36-musl

LABEL org.opencontainers.image.title="k8-init-tools"
LABEL org.opencontainers.image.source="https://github.trellix.com/trellix-utilities/orbit-docker"
LABEL org.opencontainers.image.description="initContainer for Jenkins build pods. Carries orbit-pypeline binary."

# Only copy the /staging tree (one file: /usr/local/orbit/pypeline/orbit)
# No ENTRYPOINT, no CMD — Kubernetes pod spec specifies the command:
#   command: ["cp", "-rp", "/usr/local/orbit/pypeline/.", "/shared-pypeline/"]
COPY --from=downloader /staging/ /
```

**How this connects to the pod spec** — the actual JCASC pod template wiring:

```yaml
# In kubernetes.yaml (rendered by configure.py from kubernetes.j2)
spec:
  volumes:
    # emptyDir: a temporary directory that exists only while the pod is running
    # memory: false means it lives on disk, not in RAM
    - name: shared-pypeline
      emptyDir:
        medium: ""   # disk, not memory
  
  initContainers:
    - name: init-tools
      image: "artifactory.trellix.com/orbit-docker-local/k8-init-tools:v1.0.3"
      # ARM pods use k8-init-tools-arm instead
      command: ["cp", "-rp", "/usr/local/orbit/pypeline/.", "/shared-pypeline/"]
      resources:
        requests:
          cpu: "50m"
          memory: "64Mi"
        # No limits — init containers are ephemeral (run once and exit)
      volumeMounts:
        - name: shared-pypeline
          mountPath: /shared-pypeline   # destination for the copy

  containers:
    - name: build-container
      image: "artifactory.trellix.com/orbit-docker-local/orbit-slave/centos7:v2.1"
      command: ["sleep", "9999999"]
      volumeMounts:
        - name: shared-pypeline
          mountPath: /usr/local/orbit/pypeline   # orbit binary appears here after init runs
      # ... resource requests, securityContext, etc.
```

**Startup sequence within a pod:**

```
K8s schedules pod on worker node
    ↓
1. Init container starts: k8-init-tools
   command: cp -rp /usr/local/orbit/pypeline/. /shared-pypeline/
   (copies 1 file, exits with code 0)
    ↓
2. Init container complete → K8s moves to regular containers
    ↓
3. jnlp container starts: connects back to Jenkins master via JNLP (port 50000)
   Registers this pod as an available agent
    ↓
4. build-container starts: sleep 9999999
   orbit binary is available at /usr/local/orbit/pypeline/orbit
   Jenkins uses kubectl exec to run pipeline steps inside this container
    ↓
5. Build completes → Jenkins signals pod release → K8s deletes pod
```

**Why this design instead of baking orbit into every build image?**

| Option | Problem |
|---|---|
| Bake `orbit` into every build image | Every time orbit-pypeline releases, all ~10 build images must be rebuilt and pushed |
| Download `orbit` at pod startup (RUN curl) | Network failure → build failure; startup latency on every build |
| Init container pattern | **orbit version is pinned per-master via Radar** (`ORBIT_PYPELINE_VERSION`), init container is tiny and fast (~100ms to `cp` one file), build images stay stable and rebuild rarely |

The `map_image()` function in `jcasc.py` overrides `orbit-slave/pypeline:latest` tag with the version from Radar, so the init container always carries the exact version Radar says this environment should use.

### K8s Networking

#### Calico CNI

| Setting | Value |
|---|---|
| CNI plugin | Calico v3.25.0 |
| Pod CIDR | `10.244.0.0/16` |
| Overlay | VXLAN (ports 8285, 8472 UDP) |
| Network policies | None configured |
| Service mesh | None |
| Ingress controller | None |

The clusters have **no HTTP routing infrastructure** — no ingress controller, no load balancer, no service mesh. Build pods don't serve HTTP traffic; they execute builds and report results back to Jenkins via the JNLP protocol.

#### Firewall Rules

| Node Type | Ports | Purpose |
|---|---|---|
| Master | 6443/tcp | K8s API server |
| Master | 2379-2380/tcp | etcd |
| Master | 10250-10252/tcp | kubelet, controller-manager, scheduler |
| All | 8285, 8472/udp | Calico VXLAN overlay |
| Workers | 10250/tcp | kubelet |
| Workers | 30000-32767/tcp | NodePort range (unused — no services exposed) |

#### Cross-Network Communication

AWS ARM workers in `us-west-2` join the on-prem K8s master over the corporate VPN. This means:
- Pod-to-pod communication between vSphere and AWS workers traverses the VPN
- Calico VXLAN overlay encapsulates traffic across the network boundary
- Latency between on-prem and AWS is higher than intra-datacenter

### K8s Authentication and RBAC

#### Service Account

A single `jenkins` ServiceAccount in the `default` namespace:

```yaml
apiVersion: v1
kind: ServiceAccount
metadata:
  name: jenkins
  namespace: default
---
apiVersion: v1
kind: Secret
metadata:
  name: jenkins-token
  annotations:
    kubernetes.io/service-account.name: jenkins
type: kubernetes.io/service-account-token
---
apiVersion: rbac.authorization.k8s.io/v1
kind: Role
metadata:
  name: jenkins-role
  namespace: default
rules:
  - apiGroups: [""]
    resources: [pods]
    verbs: [create, get, list, watch, delete]
  - apiGroups: [""]
    resources: [pods/exec]
    verbs: [create, get, list, watch]
  - apiGroups: [""]
    resources: [pods/log]
    verbs: [get, list, watch]
  - apiGroups: [""]
    resources: [secrets]
    verbs: [get]
```

**All build pods run in `default` namespace** with a single service account. There's no per-team namespace isolation — any build pod can `kubectl exec` into any other build pod in the same cluster (security gap, mitigated by short pod lifetimes and no intentional cross-pod access).

#### Three K8s Credentials Per Environment

| Credential | Target | Stored In |
|---|---|---|
| `kubernetes.crt` + token | Default (kubeadm on-prem cluster) | JCasC string-credentials |
| `kubernetes-gke.crt` + token | GKE cluster | JCasC string-credentials |
| `kubernetes-eks.crt` + token | EKS cluster | JCasC string-credentials |

These are also mounted read-only into the orbit-provisioner container (via `orbit-delivery` Ansible).

#### Image Pull Secret

`create-jenkins-service.yml` creates a docker-registry secret named `artifactorycred`:

```bash
kubectl create secret docker-registry artifactorycred \
  --docker-server=artifactory.trellix.com \
  --docker-username=$DOCKER_LOGIN_USERNAME \
  --docker-password=$DOCKER_LOGIN_PASSWORD
```

Every pod template references this secret. If Artifactory is unreachable, pods fail to start.

### Worker Node Setup Chain

When a new worker is added via `add-node.sh`:

```
1. Terraform creates VM (vSphere) or EC2 instance (AWS)
2. prerequisites.yml:
   - Disable swap
   - Enable kernel modules (br_netfilter, overlay, ip_forward)
   - Open firewall ports
   - Install containerd
3. setup-worker-node.yml:
   - kubeadm join <master>:6443 --token <refreshed-token>
4. extend-disk.yml (vSphere only):
   - Extend LVM: pvresize + lvextend to fill 500 GB disk
   - Handles two VG names: 'cs' (CentOS) or 'rhel' (RHEL)
5. install-worker-tools.yml:
   - Gradle 4.5.1
   - CLS/uvscan 7.0.2 (antivirus binary)
   - orbit-pypeline wrapper
6. label-nodes.yml:
   - kubectl label node <hostname> nodeType=<type>
   - Type determined by Terraform resource type (centos/rhel/arm-rh/arm-al)
```

### The `runOnDockerhost` Escape Hatch

Even when a label has a K8s pod template, `node.groovy` checks for a `runOnDockerhost` flag:

```
if cloudTemplateDetails is null:
    → NPS VM path (always)
elif runOnDockerhost flag is set:
    → NPS VM path (override — run Docker image on a VM instead of K8s)
else:
    → K8s pod path (normal)
```

This lets teams force a K8s-capable label onto the NPS/VM path. Use case: debugging builds that fail in K8s but work on VMs, or builds that need capabilities not available in K8s (like GPU access or high disk I/O).

### The `mapLabel` Function

Before the K8s lookup, `node.groovy` runs `mapLabel(label)` which can remap labels via the `CDA_TEMPLATES` config group. This means the label a Jenkinsfile requests might not be the label that hits the K8s cloud query.

### Mismatched Timeout Ceilings

| Scope | Timeout | Set By |
|---|---|---|
| Pod active deadline | 172800s (48 hours) | Pod template in kubernetes.j2 |
| node.groovy timeout | 86400s (24 hours) | `timeout([time: 1, unit: 'DAYS'])` in node.groovy |
| NPS lease ceiling | 86400s (24 hours) | Hard-coded in NPS, unoverridable |

The pod can live for 48 hours, but `node.groovy` kills the Jenkins build after 24 hours. The orphaned pod would eventually hit its own 48-hour deadline and self-terminate — but that's a 24-hour window where a zombie pod consumes resources.

### Design Trade-Offs

| Decision | Benefit | Cost |
|---|---|---|
| **Hybrid vSphere + AWS** | x86 on-prem (cheap, low latency) + ARM in AWS (no on-prem ARM hardware) | Cross-network pod communication, two providers to manage |
| **Static worker counts** | Predictable costs, no surprise scaling | Can't handle burst loads; builds queue |
| **Single namespace** | Simple RBAC, simple pod template generation | No per-team isolation; any pod can exec into any other |
| **kubeadm (not managed K8s)** | Full control, no cloud vendor lock-in for control plane | Manual upgrades, manual cert rotation, no SLA |
| **Dynamic pod templates from Radar** | Single source of truth for Docker images | Adds runtime dependency on Radar API during Jenkins boot |
| **Privileged pods** | Docker-in-Docker works, full host access for builds | Any build can escape the container (acceptable given trusted internal builds) |
| **No autoscaler** | Simple, predictable | Queue depth grows silently; no automated response to demand spikes |

### Known Gaps

| Gap | Risk Level | Description |
|---|---|---|
| **No cluster monitoring** | High | No dashboards, no alerts, no visibility into node utilization or pod scheduling failures |
| **No autoscaling** | Medium | Worker counts are static; burst builds queue silently |
| **No namespace isolation** | Medium | All pods in `default`; no per-team resource quotas |
| **No network policies** | Low | Any pod can talk to any other pod; mitigated by short lifetimes |
| **Stale vSphere provider** | Low | Terraform vSphere provider v1.14.0 is very old; newer versions have bug fixes |
| **No upgrade automation** | Medium | K8s version bumps are manual; no documented runbook |
| **Artifactory SPOF for image pulls** | High | If Artifactory is down, no pods can start |
| **Linked clones for vSphere** | Low | Workers tied to source template datastore; template deletion breaks provisioning |
| **ARM kube-proxy separate lifecycle** | Low | Deployed as static manifest, not managed by kubeadm; easy to forget during upgrades |

---

## Cross-References

- **How pods get their build work**: [04-two-agent-dance](04-two-agent-dance.md) — pypeline pod orchestration
- **The routing decision point**: [08-pipeline-common](08-pipeline-common.md) — `node.groovy` and `utils.groovy`
- **What happens when K8s can't handle a label**: [03-build-node-provisioning](03-build-node-provisioning.md) — NPS VM provisioning
- **Where K8s credentials come from**: [09-credentials-security](09-credentials-security.md) — credential storage and delivery
- **How K8s certs reach the provisioner**: [10-self-deployment](10-self-deployment.md) — Ansible role deploys certs
- **Jenkins masters that talk to K8s**: [02-jenkins-multi-tenancy](02-jenkins-multi-tenancy.md) — JCasC pod template generation
- **The 43 build node labels**: [03-build-node-provisioning](03-build-node-provisioning.md) — label catalog and classification
