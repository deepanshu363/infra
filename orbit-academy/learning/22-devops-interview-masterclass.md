# 22 — DevOps Engineer Interview Masterclass (Fundamentals → What Orbit Does → AWS Bridge)

> **Who this is for:** you, walking into an interview for a **Cloud Operations / DevOps Engineer** role (AWS-heavy: Jenkins, GitHub, Harness, CloudFormation/Terraform, Ansible, Python/Shell, Linux, Docker, CI/CD). You've validated Orbit for years, so you already *live* inside a large real-world DevOps platform — this doc turns that lived experience into **language you can defend in an interview** and fills the gaps (AWS-native tooling, Harness, the "why" behind each layer).
>
> **How to read it:**
> - **Part 1 — Fundamentals from zero.** Each concept explained plainly (analogy → how it actually works → the "why"). Read this to *understand*, not memorize.
> - **Part 2 — How Orbit actually does it.** The same concepts, mapped onto your real platform. This is your "I have done this" evidence.
> - **Part 3 — Interview execution.** STAR stories, a Q&A bank, system-design whiteboards, rapid-fire cheat sheet.
>
> **The honesty rule:** never claim a tool you haven't touched. Orbit uses **GCP + vSphere + AWS(ARM) + Terraform + Ansible + Jenkins**, *not* CloudFormation or Harness. So when the JD asks about CloudFormation, you answer: *"My IaC is Terraform + Ansible in production; CloudFormation solves the same declarative-state problem and here's how the concepts map…"* That is a strong, truthful answer. Part 2 gives you the mapping.

---

## Table of contents

- **Part 0 — The mental model & how to frame 8 years**
- **Part 1 — Fundamentals from the ground up**
  - 1.1 Networking: DNS, ports, HTTP, forward vs reverse proxy, load balancers, TLS
  - 1.2 Linux that actually matters (systemd, processes, users, permissions, SSH)
  - 1.3 Containers & Docker under the hood
  - 1.4 Kubernetes from first principles
  - 1.5 Infrastructure as Code: Terraform & CloudFormation
  - 1.6 Configuration management: Ansible
  - 1.7 Jenkins under the hood
  - 1.8 CI/CD principles
  - 1.9 AWS (and OCI) essentials for this role
  - 1.10 Git/GitHub & Harness
- **Part 2 — How Orbit does it (your evidence)**
- **Part 3 — Interview execution**

---

# Part 0 — The mental model & how to frame 8 years

## 0.1 The one-sentence definition of DevOps you should be able to give

> "DevOps is the practice of shortening and automating the path from a developer's commit to running, healthy production software — by treating infrastructure, configuration, and delivery pipelines as versioned code, and by owning reliability after release, not just shipping."

Everything in this doc is a **mechanism that serves that sentence**. When an interviewer asks about any tool, connect it back: *reverse proxy* = how users reach the right service; *Terraform* = infra as versioned code; *Ansible* = configuration as versioned code; *Jenkins/Harness* = the automated path; *Kubernetes/Docker* = where it runs; *AWS* = where all of it lives.

## 0.2 The single diagram that holds it all together

```
   Developer                                                       Users
      │  git push                                                    ▲
      ▼                                                              │
 ┌─────────┐   webhook   ┌──────────────┐   deploy    ┌──────────────────────┐
 │ GitHub  │ ──────────► │   Jenkins    │ ──────────► │  Runtime environment │
 │ (SCM)   │             │  (CI engine) │             │  VMs / K8s / cloud   │
 └─────────┘             └──────┬───────┘             └──────────┬───────────┘
                                │                                │
                    builds/tests run on                    reached through
                    agents (Docker/K8s/VM)              reverse proxy + LB + DNS
                                │                                │
                                ▼                                ▼
                    ┌────────────────────┐          ┌────────────────────────┐
                    │ Artifact registry  │          │ Provisioned by IaC:     │
                    │ (Artifactory / ECR)│          │ Terraform (infra) +     │
                    └────────────────────┘          │ Ansible (config)        │
                                                     └────────────────────────┘
```

Memorize the flow: **commit → SCM → CI builds/tests on agents → artifact → CD deploys → runtime reached via proxy/LB/DNS → infra & config are themselves code (Terraform/Ansible)**. Every interview question lives somewhere on this picture. Practice pointing at where.

## 0.3 How to talk about "8 years" honestly and powerfully

You are a QA/validation engineer who validates a large internal CI/CD platform (Orbit) end-to-end. That means you have **operated, debugged, and reasoned about** production Jenkins fleets, build-node provisioning, Kubernetes build pods, reverse proxies, Terraform-built clusters, Ansible-deployed control planes, and the credential/secret flows — which is *exactly* the DevOps surface. Your framing:

- **Don't say** "I only tested it." **Say** "I own validation of the platform, which means I trace failures across the whole stack — from a developer's Jenkinsfile, through provisioning, to the build node and back to the artifact — and I confirm the infrastructure-as-code changes behave correctly before release."
- **Lead with systems, not tickets.** "Our platform provisions a dedicated Jenkins controller per product on cloud VMs baked with Packer + Ansible, and runs builds on a hybrid Kubernetes + VM node fleet." That sentence alone signals senior-level context.
- **Use the "why."** Senior engineers explain trade-offs. This doc gives you the *why* behind every design choice (Part 2 "Advanced" notes) so you can say "we chose X over Y because…".

Keep a running list (Part 3.1) of 6–8 concrete stories you can tell. Interviewers hire the person who can *narrate a real system*.

---

# Part 1 — Fundamentals from the ground up

## 1.1 Networking: DNS, ports, HTTP, proxies, load balancers, TLS

This is the layer most candidates are weakest on and where you can shine, because Orbit's routing is a great teaching example.

### 1.1.1 The basics, plainly

- **IP address** — the numeric street address of a machine (e.g. `10.17.183.15`). Private ranges (`10.x`, `172.16–31.x`, `192.168.x`) are internal-only; public IPs are internet-routable.
- **Port** — a numbered door on that machine. One IP, 65535 ports. Convention: `22`=SSH, `80`=HTTP, `443`=HTTPS, `8080`=alt-HTTP (Jenkins default), `5672`=AMQP (RabbitMQ), `6443`=Kubernetes API, `50000`=Jenkins JNLP agent port.
- **DNS** — the phone book. Translates a name (`jenkins.orbit.corp.entsec.com`) into an IP. A browser first asks DNS "what IP is this name?", *then* connects to that IP:port.
- **HTTP request** — method (`GET`/`POST`/…) + path (`/api/products`) + headers (`Authorization: Bearer …`) + optional body. The server returns a status code (`2xx` ok, `3xx` redirect, `4xx` your fault, `5xx` server's fault) + body.

**Interview soundbite:** *"A URL is name→DNS→IP, then a TCP connection to a port, then an HTTP request on top. Debugging 'the site is down' means asking: does DNS resolve? is the port open? does the app answer HTTP? — in that order."*

### 1.1.2 Forward proxy vs reverse proxy (a classic interview question)

Both sit *between* a client and a server, but they face opposite directions:

```
FORWARD PROXY  (protects/serves the CLIENTS)
  [your laptops] ──► [forward proxy] ──► [the internet]
  "One outbound door for the whole office. Filters, caches, hides who's browsing."
  Example: corp proxy at proxy.ess.gslb.entsec.com:9090 that all Orbit VMs use for egress.

REVERSE PROXY  (protects/fronts the SERVERS)
  [the internet] ──► [reverse proxy] ──► [pool of backend servers]
  "One inbound door for many services. Routes by URL, terminates TLS, load-balances, hides the backends."
  Example: Orbit's OpenResty proxy routing /product/<name>/ to the right Jenkins master.
```

| | Forward proxy | Reverse proxy |
|---|---|---|
| Sits in front of | clients | servers |
| Client knows it's there? | yes (configured) | no (transparent) |
| Typical jobs | egress control, caching, filtering | routing, TLS termination, load balancing, hiding backends |
| Tools | Squid, corporate proxy | **nginx, HAProxy, Envoy, OpenResty**, ALB/ELB |

**Why reverse proxies exist (the "why" that wins points):** you want *one* stable public hostname, but *many* backends that can change IP, scale up/down, or be reprovisioned. The reverse proxy decouples "what users type" from "where the service actually is." It also gives you one place to do TLS, auth, rate-limiting, and observability.

### 1.1.3 Load balancer

A **load balancer (LB)** spreads incoming requests across multiple identical backends so no single one is overwhelmed and so one dying instance doesn't take the service down. A reverse proxy often *is* a load balancer.

- **Layer 4 (transport)** — balances raw TCP/UDP by IP:port. Fast, dumb. (AWS **NLB**.)
- **Layer 7 (application)** — understands HTTP, can route by path/host/header, do TLS, sticky sessions. (AWS **ALB**, nginx, Envoy.)
- **Algorithms:** round-robin, least-connections, IP-hash (sticky).
- **Health checks:** the LB pings each backend (`GET /health`); unhealthy ones are pulled out of rotation automatically. *This is how "self-healing" traffic works.*

### 1.1.4 TLS / SSL (HTTPS)

TLS encrypts the connection and proves the server's identity via a **certificate** signed by a **Certificate Authority (CA)**. Key ideas for interviews:

- **TLS termination** — the reverse proxy/LB holds the cert and decrypts HTTPS, then talks plain HTTP to backends inside the trusted network. One place to manage certs; backends stay simple.
- **TLS passthrough / re-encryption** — for stricter zero-trust, the proxy re-encrypts to the backend too.
- **Cert = public cert + private key.** Never commit the private key. Rotate before expiry (expired certs are a top outage cause).
- **mTLS (mutual TLS)** — both sides present certs; used for service-to-service auth (e.g. Kubernetes components authenticate to the API server with client certs).

---

## 1.2 Linux that actually matters

The JD says "Proficiency in Linux." You don't need kernel internals — you need the operational surface.

### 1.2.1 Processes, and how services stay running: systemd

A **process** is a running program. A **daemon/service** is a long-running background process (a web server, Docker, Jenkins). On modern Linux, **systemd** is the init system (PID 1) that starts, stops, supervises, and orders services.

A systemd **unit file** declares a service:

```ini
[Unit]
Description=Radar backend
Requires=docker.service          # won't start unless docker is up (ordering + dependency)

[Service]
Restart=always                   # crash → systemd relaunches it, forever (self-healing)
ExecStart=/usr/bin/docker run --rm --name radar-backend ...   # the actual command

[Install]
WantedBy=default.target          # start automatically at boot
```

Commands you should say fluently: `systemctl start/stop/restart/status <svc>`, `systemctl enable <svc>` (start on boot), `journalctl -u <svc>` (its logs), `systemctl daemon-reload` (re-read unit files after editing).

**Why it matters:** `Restart=always` is *why a service comes back after a crash without a human*. `Requires=`/`After=` are *why services start in the right order*. This is the simplest form of orchestration — and (Part 2) it's literally how Orbit runs its control plane instead of Docker Compose.

### 1.2.2 Users, permissions, SSH

- **Users & groups** — every process runs *as* a user. Services run as dedicated low-privilege users (e.g. `jenkins`, `orbit`) so a compromise can't do everything.
- **File permissions** — `rwx` for owner/group/other. `chmod 600 file` = only owner can read/write (used for secrets/keys). `chmod 644` = owner writes, everyone reads. `chown user:group file` sets ownership.
- **sudo** — run one command as root. "Passwordless sudo for the orbit user" means automation can escalate without a prompt.
- **SSH** — encrypted remote shell. **Key-based auth** is the norm: you generate a keypair (`ssh-keygen`), put the **public** key in the server's `~/.ssh/authorized_keys`, keep the **private** key secret. Ansible and Jenkins reach machines this way. `scp`/`sftp` copy files over SSH.

**Interview soundbite:** *"Least privilege everywhere: services run as their own users, secrets are `chmod 600`, and automation authenticates with SSH keys, never passwords."*

### 1.2.3 Shell scripting (the JD explicitly wants this)

Be ready to read/write a Bash script. Core idioms:

```bash
#!/bin/bash
set -euo pipefail        # -e exit on error, -u error on unset var, -o pipefail catch errors mid-pipe
                         # ← saying THIS line in an interview signals you write safe scripts

for host in web1 web2 web3; do
  ssh "$host" 'systemctl is-active nginx' || echo "$host DOWN"   # loop + remote check + fallback
done

# wait for a condition (readiness gate)
until curl -sf http://localhost:8080/health; do
  echo "waiting for app..."; sleep 2
done
```

Know: variables (`$VAR`, `"${VAR}"`), `if [ ... ]`, `for`, `while`/`until`, exit codes (`$?`, `0`=success), pipes `|`, redirects `>`/`2>&1`, command substitution `$(...)`, and *why `set -euo pipefail` matters* (fail fast instead of silently continuing on error).

---

## 1.3 Containers & Docker under the hood

### 1.3.1 The problem containers solve

"It works on my machine" — because the app's dependencies differ from the server's. A **container** packages the app **plus its entire userland** (libraries, runtime, files) into one immutable image that runs identically anywhere a container runtime exists.

**Container vs VM (guaranteed question):**

```
VM:                              Container:
┌───────────────┐               ┌───────────────┐
│ App           │               │ App           │
│ Libs          │               │ Libs          │
│ Guest OS ⟵ heavy              │ (shares host kernel) ⟵ light
│ Hypervisor    │               │ Container runtime (Docker/containerd)
│ Host OS       │               │ Host OS
│ Hardware      │               │ Hardware
└───────────────┘               └───────────────┘
Boots in ~minutes, GBs.         Boots in ~ms, MBs.
Full isolation (own kernel).    Process-level isolation (shared kernel).
```

A VM virtualizes **hardware**; a container virtualizes the **OS**. Containers are lighter and faster because they *share the host kernel* — but that also means weaker isolation than a VM.

### 1.3.2 How a container is actually made (the "under the hood")

A container is just a **Linux process** with three kernel features applied:

1. **Namespaces** — give the process its own *view* of the system: its own PIDs, network stack, mounts, hostname. (This is the "isolation.") The process thinks it's alone on the machine.
2. **cgroups (control groups)** — *limit* what it can use: CPU, memory, I/O. (This is the "resource capping" — `--memory=512m`.)
3. **Union filesystem (overlayfs)** — stacks read-only image **layers** with a thin writable layer on top. (This is why images are small and shareable.)

**Interview gold:** *"A container isn't magic — it's a normal process the kernel has boxed in with namespaces for isolation and cgroups for resource limits, running on a layered filesystem. Docker just orchestrates those kernel primitives."*

### 1.3.3 Images, layers, registries, Dockerfile

- **Image** — the immutable template. Built from a **Dockerfile**. Composed of **layers** (each instruction = a cached layer). Layers are shared across images → efficient storage/pulls.
- **Container** — a running instance of an image (image + writable layer + process).
- **Registry** — where images live: Docker Hub (public), **AWS ECR**, JFrog **Artifactory** (Orbit's). `docker push`/`docker pull`.
- **Tag** — a version label: `myapp:4.40.0.1`. Under the hood images are content-addressed by a **digest** (`sha256:…`) — the tag is a friendly pointer.

```dockerfile
FROM python:3.12-slim              # base layer (small!)
WORKDIR /app
COPY requirements.txt .            # copy deps first...
RUN pip install -r requirements.txt  # ...so this layer is cached until deps change (layer caching!)
COPY . .                           # app code changes often → keep it last
EXPOSE 8080
CMD ["python", "app.py"]           # what runs when the container starts
```

**Why order matters (a great detail to mention):** Docker caches layers top-down and invalidates everything below the first changed line. Copy rarely-changing dependencies *before* frequently-changing source, so day-to-day code edits don't re-run `pip install`. This is real build-speed engineering.

Key commands: `docker build -t name:tag .`, `docker run`, `docker ps`, `docker logs`, `docker exec -it <c> sh` (shell into a running container), `docker images`, `docker system prune`.

**Multi-stage builds** (worth naming): use a heavy "builder" stage to compile, then `COPY --from=builder` only the artifact into a tiny runtime image → small, secure production images with no build tools inside.

---

## 1.4 Kubernetes from first principles

Docker runs *one* container on *one* host. **Kubernetes (K8s)** runs *thousands* of containers across *many* hosts, and keeps them running — the "container orchestrator." This is the deepest topic; pace yourself.

### 1.4.1 The mental model: desired state

You don't tell K8s "start this container." You **declare** "I want 3 replicas of this running" (in YAML), and K8s' **control loop** continuously works to make reality match. A node dies → K8s notices the count dropped to 2 → schedules a replacement. **Declarative + self-healing = the whole point.**

### 1.4.2 The building blocks (learn these nouns cold)

**Cluster** = control plane + worker nodes.

**Control plane (the brain):**
- **kube-apiserver** — the front door. *Everything* (kubectl, kubelets, controllers) talks to it over REST. The single source of truth's gateway.
- **etcd** — the database. A distributed key-value store holding the entire cluster state. (Lose etcd = lose the cluster; back it up.)
- **kube-scheduler** — decides *which node* a new pod runs on (based on resources, labels, affinity).
- **controller-manager** — runs the control loops (e.g. "keep 3 replicas alive").

**Worker nodes (the muscle):**
- **kubelet** — the agent on each node. Talks to the apiserver, starts/stops containers via the runtime, reports health.
- **container runtime** — actually runs containers (**containerd** now; Docker/dockershim is deprecated).
- **kube-proxy** — programs the node's networking so **Services** work (routes traffic to the right pods).

**Workload objects:**
- **Pod** — the smallest unit: *one or more* containers that share a network/IP and storage. Usually 1 app container (+ optional **sidecar**/**init** containers). Pods are **ephemeral** — they die and are replaced, getting new IPs.
- **ReplicaSet** — keeps N identical pods running.
- **Deployment** — manages ReplicaSets and gives you **rolling updates** and **rollbacks**. What you actually create for a stateless app.
- **Service** — a *stable* virtual IP + DNS name in front of a set of pods (selected by **labels**), because pod IPs churn. Types: `ClusterIP` (internal only), `NodePort` (opens a port on every node), `LoadBalancer` (provisions a cloud LB), plus `Ingress` (L7 HTTP routing, the K8s reverse proxy).
- **Namespace** — a virtual partition of the cluster (e.g. `dev`, `prod`, `team-a`) for isolation and quotas.

**Config & identity:**
- **ConfigMap** — non-secret config injected as env vars/files.
- **Secret** — base64 config for sensitive values (encrypt at rest; not truly secret by default).
- **ServiceAccount** — an *identity for a pod/process* to call the API server (as opposed to a human user).
- **RBAC** — **Role** (a set of allowed verbs on resources) + **RoleBinding** (grant a Role to a user/ServiceAccount). *Least privilege for the API.*

**Scheduling controls:**
- **Labels & selectors** — arbitrary key=value tags; how everything finds everything (`app=radar`).
- **nodeSelector / affinity** — "run this pod only on nodes labeled `nodeType=arm`." (Orbit uses exactly this to send a build to the right OS/arch node.)
- **taints & tolerations** — a node repels pods unless they "tolerate" the taint (reserve nodes for special workloads).
- **requests & limits** — how much CPU/memory a pod *wants* vs its hard *cap* (drives scheduling and OOM-kills).

### 1.4.3 CNI — pod networking

Pods on different nodes must reach each other by IP as if on one flat network. That's the job of a **CNI (Container Network Interface) plugin** — **Calico**, Flannel, Cilium, Weave. It assigns pod IPs from the **pod network CIDR** (e.g. `10.244.0.0/16`) and programs routes. **Without a CNI installed, nodes stay `NotReady` and pods never get IPs** — a classic "why is my cluster broken" answer.

### 1.4.4 How a cluster gets *built*: managed vs self-managed (kubeadm)

- **Managed** — the cloud runs the control plane for you: **AWS EKS**, Google **GKE**, Azure **AKS**, Oracle **OKE**. You just add worker nodes. Less ops burden; you pay for it and give up some control.
- **Self-managed with `kubeadm`** — *you* stand up the control plane on your own VMs:
  1. On the master: `kubeadm init --pod-network-cidr=10.244.0.0/16` → boots apiserver/etcd/scheduler, prints a **join command with a token**.
  2. Install a **CNI** (`kubectl apply -f calico.yaml`) → nodes go `Ready`.
  3. On each worker: run the `kubeadm join <master>:6443 --token …` command → it registers with the control plane.
  4. `kubectl label node <n> nodeType=…` → tag nodes so pods can target them.

You should be able to sketch this. **Orbit builds its build-node clusters exactly this way** (Part 2.3) — so this isn't theory for you, it's your platform.

### 1.4.5 The request path inside K8s (impress them)

*"`kubectl apply` → apiserver validates & writes desired state to etcd → the relevant controller notices the gap → scheduler binds new pods to nodes → each node's kubelet pulls images and starts containers via containerd → kube-proxy wires the Service so traffic reaches the new pods → readiness probes gate them into rotation."* That single sentence demonstrates you understand the control loop end to end.

---

## 1.5 Infrastructure as Code (IaC): Terraform & CloudFormation

### 1.5.1 What & why

**IaC** = describe your infrastructure (networks, VMs, clusters, LBs, IAM) in **version-controlled text files** and have a tool create/update it, instead of clicking in a console. Benefits: **repeatable** (same code → same infra in dev/qa/prod), **reviewable** (PRs, diffs, history), **auditable**, **recoverable** (rebuild from code), **self-documenting**.

**Declarative vs imperative** (know this distinction):
- **Imperative** = "run these steps" (a shell script: create VM, then attach disk, then…). You manage order and current state.
- **Declarative** = "here is the desired end state" (Terraform/CloudFormation). The tool figures out the diff and the steps. **IaC tools are declarative.**

### 1.5.2 Terraform (the JD's primary + what you actually use)

Terraform (HashiCorp, **cloud-agnostic**) uses **HCL**. Core concepts:

- **Provider** — a plugin that knows an API: `aws`, `google`, `vsphere`, `azurerm`. You can mix them in one config.
- **Resource** — one thing to manage: `resource "aws_instance" "web" { … }`.
- **State** — Terraform records what it created in a **state file** (`terraform.tfstate`), mapping your code to real-world IDs. This is *the* central Terraform concept.
- **Plan/Apply** — `terraform plan` shows the diff (what will add/change/destroy); `terraform apply` executes it. `terraform destroy` tears down.
- **Variables & outputs** — parameterize (`var.instance_type`) and export results (`output "ip"`).
- **Modules** — reusable, parameterized bundles of resources (DRY infra).

```hcl
provider "aws" { region = "us-west-2" }

resource "aws_instance" "web" {
  ami           = "ami-0abc123"
  instance_type = var.instance_type      # parameterized
  tags = { Name = "web-${var.env}" }
}

output "public_ip" { value = aws_instance.web.public_ip }
```

**The state file — the #1 Terraform interview topic:**
- It's how Terraform knows the *current* world to diff against desired. Delete it and Terraform thinks nothing exists (and may try to recreate everything).
- **Never commit state with secrets to a public repo**; it can contain sensitive attributes in plaintext.
- **Remote backend + locking** — teams store state in **S3 + DynamoDB lock** (or Terraform Cloud/GCS). The lock prevents two people running `apply` at once and corrupting state. *"Local state is fine for one operator; the moment a team shares infra you move to a remote backend with locking."*
- **`terraform import`** brings existing (click-created) infra under management. **Drift** = someone changed infra outside Terraform; `plan` reveals it.

### 1.5.3 CloudFormation (the JD names it; here's how to speak to it)

**CloudFormation (CFN)** is AWS's *native* IaC — YAML/JSON **templates** that create a **stack** (a managed group of resources). You'll be truthful: *"I use Terraform + Ansible in production; CloudFormation is the AWS-native equivalent of Terraform and the concepts map directly."*

| Concept | Terraform | CloudFormation |
|---|---|---|
| Scope | multi-cloud + on-prem | AWS only |
| Language | HCL | YAML/JSON template |
| Unit of deployment | working dir + state | **Stack** |
| Preview changes | `terraform plan` | **Change Set** |
| State | you manage (`tfstate` + backend) | **AWS manages it for you** (no state file to babysit) |
| Reuse | Modules | Nested stacks / **StackSets** (multi-account/region) |
| Drift | `plan` | **Drift detection** feature |
| Rollback | manual (re-apply prior) | **automatic rollback** on failed create/update |

Talking points: CFN's advantage is *managed state + automatic rollback + deep AWS integration*; Terraform's advantage is *multi-cloud, richer module ecosystem, explicit plan*. Also mention **AWS CDK** (write CFN in Python/TypeScript) and **AWS SAM** (CFN flavored for serverless) if pushed.

### 1.5.4 IaC vs configuration management (crucial distinction)

- **IaC (Terraform/CFN)** = *provision* infrastructure — create the VM, network, cluster, LB. Answers "what infrastructure exists?"
- **Config management (Ansible)** = *configure* what's inside — install packages, write config files, start services on an existing machine. Answers "what's set up on it?"
- They compose: **Terraform makes the VMs → Ansible configures them.** That's a standard, senior-sounding pipeline (and exactly Orbit's cluster build — Part 2.3).

---

## 1.6 Configuration management: Ansible

### 1.6.1 What it is & why it's pleasant

**Ansible** configures existing machines: installs software, templates config files, starts services — **declaratively and idempotently**, over plain **SSH** (no agent to install on targets). You describe the desired state in **YAML playbooks**; Ansible makes it so.

- **Agentless** — just needs SSH + Python on the target. (vs Puppet/Chef which install agents.)
- **Idempotent** — running a playbook twice is safe: tasks that report "changed" only when they actually change something; a second run is all "ok/unchanged." This is *the* property that makes re-running deploys safe.
- **Push model** — you run `ansible-playbook` from a control machine; it pushes config out. (Pull-model tools like Puppet have nodes fetch config.)

### 1.6.2 The pieces

- **Inventory** — the list of hosts, grouped:
  ```ini
  [web]
  web1.example.com
  web2.example.com
  [web:vars]
  http_port=8080
  ```
- **Play** — maps a group of hosts to a list of roles/tasks.
- **Task** — one action, using a **module** (`apt`, `yum`, `copy`, `template`, `service`, `docker_container`, `git`…). Modules are idempotent.
- **Role** — a reusable bundle of tasks + templates + files + defaults (the unit of organization).
- **Handler** — a task that runs *only when notified* by a changed task (e.g. "restart nginx" only if its config changed). This is why re-runs don't needlessly bounce services.
- **Template** — a **Jinja2** file (`.j2`) with `{{ variables }}`, rendered per-host. How you generate config files with per-environment values.
- **Variables** — `group_vars/`, `host_vars/`, role defaults, `--extra-vars`.
- **Ansible Vault** — encrypts secret files (`ansible-vault encrypt secrets.yml`) so they can live *encrypted in git*, decrypted at run time with a password.

```yaml
- hosts: web
  become: true                       # sudo to root
  roles:
    - docker
  tasks:
    - name: Template nginx config
      template:
        src: nginx.conf.j2           # Jinja2 → rendered with this host's vars
        dest: /etc/nginx/nginx.conf
      notify: Restart nginx          # only fires the handler if the file changed

  handlers:
    - name: Restart nginx
      service: { name: nginx, state: restarted }
```

**Interview soundbite:** *"Ansible gives me idempotent, agentless config management over SSH. Handlers mean a no-op run changes nothing and only real drift triggers a restart — so I can re-run a deploy anytime safely. Secrets live encrypted in git via Vault and are decrypted only in memory at deploy time."*

### 1.6.3 Terraform vs Ansible (they'll ask)

| | Terraform | Ansible |
|---|---|---|
| Job | provision infra (create VMs/clusters/LBs) | configure machines (packages/files/services) |
| Model | declarative, state-tracked | declarative tasks, idempotent, no central state |
| Strength | lifecycle of cloud resources | in-machine config, orchestration, ad-hoc ops |
| Weakness | not for in-machine config | not for tracking cloud resource lifecycle |
| Together | **Terraform builds it → Ansible configures it** | ← the standard combo |

---

## 1.7 Jenkins under the hood

The JD wants "Proficiency with Jenkins Pipeline." You have deep real exposure; here's the vocabulary to make it explicit.

### 1.7.1 Architecture: controller + agents

- **Controller (master)** — the brain. Serves the UI, stores job config, schedules builds, orchestrates. **Should not run builds itself** (security + load).
- **Agent (node/slave)** — a worker that executes build steps. Connected to the controller.
- **Executor** — a single build slot on an agent (an agent with 4 executors runs 4 builds at once).
- **How agents connect:**
  - **SSH** — controller SSHes into the agent and launches the agent process. (Linux/Mac.)
  - **JNLP / inbound** — the agent dials *out* to the controller on port **50000** (used when the controller can't reach in, e.g. Windows/behind-firewall).
  - **Kubernetes plugin** — the controller creates a **pod per build** as an ephemeral agent, then deletes it. (Modern, elastic — Orbit's K8s lane.)

### 1.7.2 Pipelines: declarative vs scripted

A **Pipeline** is your CI/CD-as-code, stored in a **`Jenkinsfile`** in the repo.

**Declarative** (structured, preferred for most):
```groovy
pipeline {
  agent { label 'linux' }            // where it runs
  stages {
    stage('Build') { steps { sh 'make build' } }
    stage('Test')  { steps { sh 'make test' } }
    stage('Deploy'){ when { branch 'main' }
                     steps { sh './deploy.sh' } }
  }
  post { failure { mail to: 'team@x', subject: 'build failed' } }
}
```

**Scripted** (full Groovy, more flexible, more rope):
```groovy
node('linux') {
  stage('Build') { sh 'make build' }
  stage('Test')  { sh 'make test' }
}
```

Know the anatomy: **agent** (where), **stages/steps** (what), **post** (always/success/failure hooks), **environment** (vars), **when** (conditional stages), **parallel** (fan-out), **parameters** (inputs), **credentials()** (inject secrets safely).

### 1.7.3 Shared libraries (the senior detail)

Instead of copy-pasting pipeline code into every repo's Jenkinsfile, you put reusable steps in a **shared library** (a git repo of Groovy under `vars/` and `src/`). A `vars/deploy.groovy` becomes a global step `deploy(...)` any Jenkinsfile can call. Loaded via `@Library('name')` or configured as an *implicit global library*. **This is Orbit's `pipeline-common`** (Part 2) — every team's Jenkinsfile calls shared steps like `node()`, `stage()`, `signing()`.

### 1.7.4 JCasC and multibranch (name-drop these)

- **JCasC (Configuration as Code)** — a plugin that configures the *whole Jenkins controller* (security, clouds, credentials, tools) from a YAML file instead of clicking the UI. Makes controllers reproducible. (Orbit bakes controllers and renders JCasC at boot — Part 2.2.)
- **Multibranch Pipeline** — auto-discovers branches/PRs in a repo and creates a job per branch, driven by a webhook. (Orbit uses these — and it's why an accidental push can fire real builds; you know this operationally.)

### 1.7.5 How a build actually flows

*"A commit fires a GitHub webhook → Jenkins controller queues the job → the scheduler assigns it to an agent/executor (or spins up a K8s pod agent) → the agent checks out the code, runs the Jenkinsfile stages (build/test/scan/package) → publishes artifacts to the registry → runs post steps (notify, cleanup) → the pod/agent is torn down."*

---

## 1.8 CI/CD principles

### 1.8.1 The three terms (don't blur them)

- **CI — Continuous Integration:** developers merge to a shared branch frequently; every merge triggers an **automated build + tests**. Goal: catch integration bugs in minutes, keep `main` always releasable.
- **CD — Continuous Delivery:** every change that passes CI is **automatically prepared for release** and can be deployed to production **with one manual approval**. The pipeline goes all the way to "ready," a human clicks "go."
- **CD — Continuous Deployment:** same, but **no human gate** — every green change goes straight to prod automatically.

**Soundbite:** *"CI keeps main releasable; Continuous Delivery keeps a deployable artifact one click away; Continuous Deployment removes even that click. Most enterprises run CI + Continuous Delivery with a gate on prod."*

### 1.8.2 A canonical pipeline & its principles

```
commit → build → unit tests → static analysis/security scan → package artifact
       → deploy to staging → integration/smoke tests → [approval gate] → deploy prod → post-deploy verify
```

Principles interviewers listen for:
- **Fail fast** — cheap/fast checks first (lint, unit) before slow ones (integration).
- **Build once, promote the same artifact** — build the artifact *once*, then move that *identical* artifact dev→qa→prod. Never rebuild per environment (rebuilds introduce drift). Environment differences come from **config**, not new builds.
- **Immutable artifacts + versioning** — every build produces a uniquely versioned, stored artifact (traceability, rollback).
- **Everything in version control** — app, IaC, pipeline, config.
- **Fast feedback + notifications** — the team knows within minutes.
- **Idempotent, repeatable deploys** — same input → same result.

### 1.8.3 Deployment strategies (know at least these three)

- **Rolling** — replace instances a few at a time (K8s default). No extra capacity, but mixed versions briefly.
- **Blue-Green** — run new version ("green") alongside old ("blue"), flip the LB/DNS when ready, instant rollback by flipping back. Needs double capacity.
- **Canary** — send a small % of traffic to the new version, watch metrics, ramp up if healthy. Best risk control.
- (Also: **feature flags** to decouple deploy from release.)

---

## 1.9 AWS (and OCI) essentials for this role

The JD is AWS-centric ("Sound knowledge of any public cloud AWS & OCI"). Learn the core services and *what problem each solves*. You'll map Orbit's GCP/vSphere usage onto these (Part 2.8).

### 1.9.1 The must-know AWS services

| Service | What it is | Mental model |
|---|---|---|
| **EC2** | virtual machines | a rented Linux/Windows server |
| **VPC** | your private network in AWS | subnets, route tables, gateways, security groups |
| **Security Group** | stateful firewall on an instance/ENI | "allow 443 from these CIDRs" |
| **S3** | object storage | infinitely scalable file bucket (artifacts, state, backups) |
| **IAM** | identity & access | users, **roles**, policies — *who can do what* |
| **ELB/ALB/NLB** | load balancers | L7 (ALB) / L4 (NLB) traffic distribution + health checks |
| **Route 53** | DNS | name → resource, health-checked routing |
| **EKS** | managed Kubernetes | K8s control plane run by AWS |
| **ECR** | container registry | AWS's Docker registry |
| **CloudFormation** | native IaC | stacks (see 1.5.3) |
| **Secrets Manager** / **SSM Parameter Store** | secrets/config | store & rotate secrets, fetched by apps/pipelines |
| **CloudWatch** | monitoring & logs | metrics, logs, alarms, dashboards |
| **Lambda** | serverless functions | run code without managing servers |
| **AWS Batch** | batch compute | run containerized jobs at scale (Orbit uses it for AV scanning) |

### 1.9.2 IAM — the one to understand deeply

IAM is the AWS interview minefield. Core ideas:
- **Policy** — a JSON document listing allowed/denied **actions** on **resources** (`s3:GetObject` on `arn:aws:s3:::mybucket/*`).
- **User** — a human/long-lived identity (has access keys). Prefer *not* to use for apps.
- **Role** — an identity you **assume** temporarily; grants short-lived credentials. **EC2 instance roles / IRSA (IAM Roles for Service Accounts on EKS)** let workloads get AWS permissions **without hard-coded keys.** *"Prefer roles over static access keys — they rotate automatically and there's nothing to leak."*
- **Least privilege** — grant only what's needed; the default is deny.

### 1.9.3 OCI (Oracle Cloud) — one-paragraph fluency

OCI mirrors AWS with different names. If asked, say: *"OCI maps concept-for-concept to AWS — **Compute Instances** ≈ EC2, **VCN** ≈ VPC, **Object Storage** ≈ S3, **OKE** ≈ EKS, **Resource Manager** is OCI's managed Terraform ≈ CloudFormation, **Vault** ≈ Secrets Manager, **IAM policies** are written in a human-readable policy language. Because my IaC is Terraform, which has an OCI provider, the same code approach carries across."* That answer shows adaptability without overclaiming.

### 1.9.4 The 12-factor / cloud-native reflexes

Be ready to name principles cloud teams live by: **stateless services** (state in DB/S3, not on the box), **config in the environment** (not baked in images), **treat servers as cattle not pets** (rebuild, don't hand-fix), **immutable infrastructure** (replace, don't mutate), **observability** (logs/metrics/traces), **automate everything**.

---

## 1.10 Git/GitHub & Harness

### 1.10.1 Git (you use it, but nail the vocabulary)

- **Commit / branch / merge / rebase**, **remote** (`origin`), **pull request** (propose + review + merge).
- **Merge vs rebase:** merge preserves history with a merge commit; rebase replays your commits on top for a linear history. *"Rebase for a clean local feature history, merge to integrate — never rebase shared/public branches."*
- **GitFlow vs trunk-based:** GitFlow = long-lived `develop`/`release` branches; trunk-based = short-lived branches merged to `main` frequently (pairs best with CI/CD). Know both; modern CI/CD favors trunk-based.
- **`.gitignore`** keeps secrets/build junk out of the repo. **Never commit secrets.**

### 1.10.2 GitHub as CI/CD glue

- **Webhooks** — GitHub notifies Jenkins/Harness on push/PR → triggers pipelines.
- **Branch protection** — require PR reviews + green checks before merge to `main`.
- **GitHub Actions** — GitHub's own CI/CD (YAML workflows). Know it exists and how it compares to Jenkins (hosted, YAML, marketplace actions vs Jenkins' self-hosted flexibility + plugins).
- **GitHub Enterprise** — self-hosted GitHub (Orbit's `github.trellix.com`).

### 1.10.3 Harness (the JD names it; give an honest, informed answer)

**Harness** is a modern CD/delivery platform — think "next-gen deployment automation" that many teams put *after* Jenkins CI. Be truthful: *"I haven't run Harness in production, but I understand its model and it maps to what I do today."* Then show you get it:

- **What it does:** pipelines for **deployment** (to K8s, ECS, VMs, serverless), with first-class **deployment strategies** (canary/blue-green/rolling), **automated rollback**, **approval gates**, and secret/connector management.
- **Its differentiators:** built-in **Continuous Verification** (uses metrics/logs from CloudWatch/Prometheus to auto-detect a bad deploy and roll back), a **GitOps** option, and a template/pipeline-as-code model.
- **How it fits:** Jenkins/GitHub build and test → produce an artifact → **Harness deploys and verifies it** with strategy + rollback. *"In Orbit that 'deploy + verify + rollback' role is filled by Ansible playbooks driven from Jenkins plus our validation suite; Harness productizes that same responsibility."*

That framing — *"here's the responsibility, here's how I do it today, here's how the named tool packages it"* — is exactly how to handle any tool you haven't personally operated.

---

# Part 2 — How Orbit does it (your evidence)

> This is the payoff. Everything in Part 1 shows up here in a real, running, multi-tenant platform you validate. When an interviewer asks "have you done X?", these are your true stories. Deeper source-grounded detail lives in sibling files — this part is the *interview-ready synthesis* with pointers.

## 2.0 The 90-second Orbit overview (memorize this)

> "Orbit is my company's internal CI/CD platform built on Jenkins. Instead of one shared Jenkins, **every product team gets its own dedicated Jenkins controller**, provisioned automatically on a cloud VM. Users reach all of them through **one hostname** via a **reverse proxy** that routes `/product/<name>/` to the right controller. Builds don't run on the controllers — they run on an **elastic fleet of build nodes**: a **self-managed Kubernetes** cluster for containerizable builds and **ephemeral VMs** for OS-specific ones (Windows/Mac/kernel). Every team shares a **Groovy shared library** (`pipeline-common`) so their Jenkinsfiles stay tiny. A central service, **Radar**, is the system of record — it knows every product, controller IP, build record, and node image. The whole thing is **infrastructure-as-code**: **Packer + Ansible** bake the golden Jenkins image, **Terraform + Ansible** build the Kubernetes clusters, and **Ansible** deploys the control plane. Secrets live **encrypted in git** (Ansible Vault) for deploy-time and in **AWS Secrets Manager** for build-time."

That paragraph touches: multi-tenancy, reverse proxy, K8s + VM agents, shared libraries, system-of-record, Packer/Ansible/Terraform IaC, secrets. It *is* the JD.

## 2.1 The architecture, mapped to Part 1

| Part 1 concept | Orbit's implementation |
|---|---|
| Reverse proxy (1.1.2) | **orbit-reverse-proxy** — OpenResty (nginx+Lua) routing `/product/<name>/` to per-product Jenkins controllers; **radar-proxy** (stock nginx) path-routes the Radar app |
| Load balancer / health (1.1.3) | reverse proxy + Radar lookup; build-node health via provisioner + Radar milestones |
| systemd services (1.2.1) | the entire **control plane** runs as `systemd` units that `docker run` (no Compose) |
| Docker (1.3) | build images + all control-plane services are containers in **Artifactory** |
| Kubernetes (1.4) | **self-managed kubeadm** clusters (vSphere + AWS ARM) = the containerized build lane |
| Terraform (1.5.2) | **orbit-k8s-clusters-terraform** provisions the cluster VMs (vSphere + AWS providers) |
| Ansible (1.6) | **golden-image bake**, **cluster bootstrap**, and **control-plane deploy** (orbit-delivery) |
| Jenkins controller/agent (1.7) | per-product controllers; K8s-pod agents + VM agents; **JCasC** at boot |
| Shared library (1.7.3) | **pipeline-common** — the implicit global `orbit` library every Jenkinsfile uses |
| CI/CD (1.8) | trigger → provision node → build/test/sign → publish artifact → deploy; build-once-promote |
| AWS (1.9) | AWS Secrets Manager (build secrets), AWS Batch (AV scanning), EC2 ARM (build nodes), S3 |

Sibling deep-dives if asked to go further: [[01-orbit-overview]], [[02-jenkins-multi-tenancy]], [[05-networking]], [[11-kubernetes]], [[19-provisioning-deepdive]], [[20-jenkins-infrastructure]], [[21-infrastructure-as-code]].

## 2.2 How a Jenkins master (controller) server gets provisioned — end to end

This is the crown-jewel story: **you provision a whole configured Jenkins server automatically.** Two phases: **bake once** (golden image) + **boot per product** (configure.py).

### Phase A — Bake the golden image (Packer + Ansible), from `orbit-jenkins-master-legacy`

The "why": booting a Jenkins VM and *then* installing Jenkins + 86 plugins + tools over the internet would be slow and fragile. Instead, bake an **immutable golden image** with everything pre-installed; boot is then just "apply this product's config."

1. **Pre-package offline** (`packaging/pack.sh`) — because the bake VMs have *no internet*, first download the Jenkins RPM and resolve all 86 plugins (via the plugin-installation-manager tool) on an internet-connected box, add custom Orbit `.hpi` plugins, and upload the bundle to **Artifactory**. *This is "build-once, air-gapped, reproducible" in practice.*
2. **Packer** (`packer.pkr.hcl`) boots a base cloud VM and runs **Ansible** against it, then snapshots the result into a reusable image.
3. **Ansible playbook (6 roles)** configures the image:
   - `centos` — OS foundation: create the low-privilege **`orbit` user**, install Java, configure firewall (only internal CIDRs may reach `:8080`/`:50000`).
   - `compliance` — McAfee agent (corp policy).
   - `jenkins` — install the **pre-downloaded** RPM + rsync the plugin bundle from Artifactory (never from jenkins.io).
   - `agent` — GCP Ops Agent with a log pipeline that groups Java stack traces (observability).
   - `geerlingguy.jenkins` — community role used *only* to start the service and wait for init.
   - `orbit` — the core: stage the **JCasC** YAML templates (with `%PLACEHOLDER%` tokens), place **`configure.py`** + its 10 Python modules, and **bake `pipeline-common`** into the image read-only (so every controller has the shared library locally, mounted via FSSCM — *this is why Orbit Jenkinsfiles never need `@Library`*).

> Interview line: *"We bake an immutable Jenkins image with Packer and Ansible — Jenkins, 86 plugins, tools, and the shared pipeline library are all pre-installed from Artifactory so the bake is fully offline and reproducible. Boot-time work is then minimal."*

### Phase B — Boot a controller for a specific product (`configure.py`)

When a team requests a Jenkins instance, **orbit-provisioner** (C#) creates a VM from the golden image and **SFTPs a `payload.json`** (`chmod 600`) describing this product: `product_id`, `product_name`, `ip_address`, `action` (PROVISION/RECONFIGURE/RENAME), `vm_size`, and 19 secrets. Then `configure.py` runs its 10 modules **in order**:

1. `payload.py` — load & validate `payload.json`, expose it as `options.*` everywhere.
2. `disk.py` — extend the root partition (PROVISION only).
3. `secrets.py` — copy the staged JCasC from `/home/orbit/jenkins_config` → the live `/var/jenkins_config`, then **replace every `%PLACEHOLDER%` token** with real secret values, and lock file permissions.
4. `ssh_keys.py` — **generate a fresh RSA-4096 keypair** for this controller; the private key becomes a Jenkins credential, the public key goes into build nodes' `authorized_keys`. *This is how each controller gets a unique identity to SSH into its build nodes.*
5. `jenkins.py` — patch the systemd override, restart Jenkins, poll `http://localhost:8080` until ready.
6. `auth.py` — fetch this product's authorized LDAP users **from Radar** and patch the authorization YAML.
7. `jcasc.py` — render the `kubernetes.j2` and `artifactory.j2` templates → the **kubernetes-plugin** config (pod templates + `nodeSelector`s) and Artifactory creds.
8. `radar.py` — the Radar API client (Bearer token) used by the others.
9. `jobs.py` — call Radar `createJobsForProduct` to create the team's jobs.
10. `pypeline.py` — fetch the pinned pypeline version from Radar and install it.

> Interview line: *"Boot-time configuration is a 10-module Python app driven by a signed payload. It templates the controller's Configuration-as-Code, generates a unique SSH identity, wires it to Kubernetes and Artifactory, pulls its authorized users and jobs from our system of record, and doesn't finish until Jenkins answers on 8080. The controller is now a fully configured, product-specific CI server with zero manual clicks."*

**The two-path staging trick (a great "why" detail):** Ansible drops files in `/home/orbit/` (owned by the orbit user) and `configure.py` copies them to `/var/jenkins_config/` (what Jenkins reads). This lets boot-time code control *exactly when* live config updates — and keeps the staging copy pristine for RECONFIGURE.

> Note on terminology: the JD/interviewer may say "Jenkins master." Orbit VMs here are **Jenkins controllers** (per product). Separately, `orbit-provisioner` also provisions **build-agent VMs** — don't conflate. (Your memory note [[reference_orbit_provisioner_corrected]] captures this.)

## 2.3 How VMs and the K8s cluster get *connected* to Jenkins

Two lanes, chosen per build by `vars/node.groovy` in pipeline-common.

### Lane 1 — Kubernetes build pods (containerizable builds)

**How the cluster is built** (`orbit-k8s-clusters-terraform`) — this is your live Terraform-**and**-Ansible story:

1. **Terraform** (`create-cluster.sh` → `terraform apply`) with **two providers, no GCP, no GKE**:
   - `vsphere` provider clones VMs from templates: 1 CentOS control-plane master + N CentOS/RHEL workers.
   - `aws` provider launches **EC2 ARM** (`t4g.xlarge`, Graviton) workers (RHEL-ARM + Amazon-Linux-ARM).
   - **State is committed to git** (`terraform.tfstate` per env) — *no remote backend*. You can speak to *why that's unusual and its trade-offs* (single operator, rare changes; but no locking, secrets-in-state risk → they gpg-encrypt the join token separately).
   - Terraform's `local-exec` provisioners and `local_file` + `templatefile` **generate the Ansible inventory** from the just-created IPs — the classic "Terraform builds it, Ansible configures it" handoff.
2. **Ansible chain** (kubeadm bootstrap):
   - `prerequisites.yml` — firewalld ports (6443 API, 2379-2380 etcd, 10250 kubelet, overlay/NodePort), `ip_forward=1`, `br_netfilter` + `bridge-nf-call-iptables=1`, containerd as the crictl runtime. *(Every one of these is a "why is my cluster broken" answer.)*
   - `setup-master-node.yml` — `kubeadm reset -f` (idempotency) → `kubeadm init --pod-network-cidr=10.244.0.0/16` → save the **join token** → install **Calico** CNI (`kubectl apply calico.yaml`) → without CNI nodes stay `NotReady`.
   - `setup-worker-node.yml` / `-aws.yml` — replay the saved `kubeadm join` on each worker (RHEL workers register a Red Hat subscription first).
   - `label-nodes.yml` — `kubectl label node … nodeType=centos|rhel|arm-rh|arm-al`. **This label is the OS↔pod contract.**
   - `create-jenkins-service.yml` — create the **Jenkins ServiceAccount + RBAC Role** (pods, pods/exec, pods/log, secrets:get) and the Artifactory image-pull secret.

**How Jenkins uses it at build time:**
- The controller's **kubernetes-plugin** (configured by `jcasc.py`) authenticates to the cluster's API server using the **Jenkins ServiceAccount token** against the **cluster CA cert** (mounted into the provisioner by orbit-delivery: `kubernetes.crt`/`-gke.crt`/`-eks.crt`).
- A build requests an agent → the plugin creates a **pod** whose `nodeSelector.nodeType` matches the build image's required OS/arch → the scheduler places it on a node carrying that label → an **init container** copies the `orbit` binary in, the build container sleeps, and Jenkins **`kubectl exec`s** build steps into it (that's why the RBAC needs `pods/exec`) → pod deleted after.

> The chain to memorize: **Radar NodeKey → JCasC pod-template nodeSelector → node label → scheduled node.** Mislabel a node and its pods sit `Pending` forever.

### Lane 2 — Ephemeral build-node VMs (OS-specific: Windows/Mac/kernel)

For builds that can't run in a Linux container, **NPS** (Node Provisioning Service) spins up a real VM, and the controller connects to it as an agent:
- **Linux/Mac** — the controller **SSHes in** using the RSA key generated in 2.2 Phase B step 4.
- **Windows** — HTTP bootstrap on `:9092`, then the agent connects back via **JNLP on :50000** (inbound, because the controller can't SSH into Windows). *This is a perfect concrete example of the SSH-vs-JNLP distinction from 1.7.1.*
- Node has a hard **24h lifetime ceiling**; teardown releases it. (Your memory note [[reference_provisioning_routing]].)

> Interview line: *"We run a hybrid agent fleet. Containerizable builds get an ephemeral Kubernetes pod chosen by nodeSelector against OS-labeled nodes; OS-specific builds get a real VM the controller reaches over SSH, or JNLP inbound for Windows. The decision is made in our shared pipeline library."*

## 2.4 The reverse-proxy layer (concrete routing)

Two nginx-family proxies (1.1.2 made real):

- **orbit-reverse-proxy** (custom **OpenResty** image, built in its own repo): the front door for *all* Jenkins traffic. Flow: user hits `https://jenkins.orbit.corp.entsec.com/product/acme/` → DNS → proxy host → **Lua** extracts `acme` → **memcached** lookup (product→IP, TTL **4h**) → on miss, call **Radar** for the controller's IP, cache it → `proxy_pass` to `http://<ip>:8080`. A `:9999` admin endpoint flushes the cache when a controller moves IP.
  - *Why OpenResty not plain nginx?* The backend set is **dynamic and unbounded** (100+ controllers, IPs change on reprovision) and only Radar knows the mapping — that needs a real language (Lua) + a cache (memcached) in the request path.
- **radar-proxy** (stock nginx): path-routes the Radar app itself — `/` → radar-client (React), `/api/` → radar-backend, `/provisioner/` → orbit-provisioner. Static `location` blocks suffice because the backends are a *fixed* same-host set.

> Interview line: *"Our edge is a Lua-scripted reverse proxy that does dynamic service discovery — it turns one stable hostname into routing across 100+ backend Jenkins controllers by looking up the target in our system-of-record and caching it, with a flush API for when a backend's IP changes."*

## 2.5 IaC & config management in Orbit (the exact tools the JD lists)

Three IaC surfaces — be able to say which tool owns which:

1. **Golden image** = **Packer + Ansible** (2.2 Phase A).
2. **Kubernetes clusters** = **Terraform (vSphere + AWS) + Ansible/kubeadm** (2.3 Lane 1).
3. **Control plane deploy** = **Ansible** (`orbit-delivery`): SSH into the 6 control-plane VMs (2 per env), pull versioned Docker images from Artifactory, template **systemd unit + env files**, restart services. **systemd *is* the orchestrator** — `Restart=always`, `Requires=`, boot enablement — deliberately *no Docker Compose and no control-plane K8s* because it's ~7 long-lived singletons where systemd already gives restart/ordering/boot. **Handlers** make re-runs idempotent (only a changed image tag or secret bounces a service). Deploy is driven by a **Jenkins job** whose `Limit` parameter maps to `ansible-playbook --limit dev|qa|prod`.

**Build-once-promote in Orbit:** the same Artifactory image **digest** flows dev→qa→prod; promotion is just editing the version var in the next env's `group_vars` and re-running — *no image is rebuilt between environments.* That's exactly the CI/CD principle from 1.8.2, and a strong thing to claim.

> Interview line: *"We use the right IaC tool per layer: Packer+Ansible for immutable images, Terraform+Ansible for the Kubernetes clusters, and Ansible with systemd for the control plane. The same versioned artifact is promoted across environments — environments differ only by config, never by a rebuild."*

## 2.6 The end-to-end CI/CD flow (say it as one arc)

> "A developer pushes to GitHub Enterprise → a webhook triggers their product's Jenkins controller → the Jenkinsfile calls shared `pipeline-common` steps → `node()` decides K8s-pod vs VM and provisions an agent → `stage()`s build/test → `signing()` signs artifacts → `artifacts()`/`delivery()` upload to Artifactory with SHA-256 and record a **BOM** → Radar tracks the whole build as a record with milestones → notifications fire → the agent/pod is torn down." Deeper: [[07-build-lifecycle-e2e]], [[08-pipeline-common]].

## 2.7 Secrets & security (two tiers — a sophisticated answer)

Orbit has **two distinct secret systems**; conflating them is a mistake, distinguishing them is a flex:

- **Deploy-time tier — Ansible Vault.** Every control-plane secret lives **AES-256-encrypted in git** (`*_secrets.yml`). One master password (a Jenkins credential, `local_admin`) is written to a temp file, used as `--vault-password-file`, and `rm`'d at the end. Decryption happens **only in memory**; the plaintext lands on the VM exactly once, in a `chmod 600` root-only env-file. Trace: `git ciphertext → vault password → ansible decrypt (memory) → 0600 env-file → container env`.
- **Build-time tier — AWS Secrets Manager fronted by Vault.** Product build secrets (signing certs, etc.) are fetched by pypeline at build time — a *different* system. Rotating a build cert never touches the deploy-time files, and vice-versa.

Plus: least-privilege throughout — services run as the `orbit`/`jenkins` users; the Docker API is bound to **loopback only** (`127.0.0.1:2375`) so containers can manage containers without exposing a root-equivalent RCE; the DB **migration** uses an *admin* connection string with DDL rights while the runtime uses a restricted one. Deeper: [[09-credentials-security]].

> Interview line: *"Secrets are encrypted at rest in git via Ansible Vault for deploy-time, and in AWS Secrets Manager for build-time — decrypted only in memory, written only to root-only files, and separated so a rotation in one tier can't affect the other."*

## 2.8 The AWS bridge — answer AWS questions using your Orbit experience

The interview is AWS-flavored but your platform is GCP/vSphere-flavored. Pre-load these honest mappings so any AWS question has a real-experience answer:

| They ask about (AWS) | You answer with (Orbit reality) → bridge |
|---|---|
| **CloudFormation** | "My IaC is **Terraform** (multi-provider: vSphere + AWS) plus **Ansible**. CloudFormation is AWS-native IaC — same declarative-state idea; CFN manages state for you and auto-rolls-back, Terraform gives me multi-cloud + explicit `plan`. I already write Terraform *against the AWS provider* for our ARM EC2 build nodes." |
| **EKS (managed K8s)** | "We run **self-managed kubeadm** on hybrid vSphere + AWS EC2, so I know Kubernetes at the control-plane level — kubeadm init, Calico CNI, ServiceAccount RBAC, node labels/selectors. EKS removes the control-plane ops I currently do by hand; the workload concepts are identical." |
| **EC2** | "We launch **EC2 ARM (Graviton `t4g`)** instances via Terraform as Kubernetes workers, with security groups, gp3 volumes, and `instance-status-ok` waits before configuration. I also work daily with ephemeral build-node VMs." |
| **Secrets Manager** | "Our **build-time secrets are in AWS Secrets Manager** (fronted by Vault); deploy-time secrets are Ansible Vault. I understand fetch-at-runtime and rotation." |
| **S3 / artifacts** | "We use **Artifactory** as our artifact + Docker registry with SHA-256 and BOM tracking; S3 is the AWS equivalent for objects/artifacts/Terraform state, ECR for images." |
| **IAM roles** | "We use per-controller SSH identities and Kubernetes ServiceAccount RBAC — least-privilege identities for workloads. IAM roles / IRSA are the AWS form: assumeable, short-lived, no static keys." |
| **ALB / Route 53** | "Our edge is a Lua reverse proxy doing dynamic discovery + a stable hostname. On AWS that's ALB (L7 routing, health checks, TLS) + Route 53 (DNS). Same responsibilities." |
| **AWS Batch** | "We already use **AWS Batch** for AV scanning of build outputs." |
| **CloudWatch** | "Our observability is GCP Ops Agent + Jenkins logs; CloudWatch is the AWS equivalent for metrics/logs/alarms — I know the observability *gaps* to close (dashboards, alerting)." |

The meta-skill: **name the responsibility, state how you do it today, name the AWS service that owns it.** That converts "I haven't used that exact service" into "I've solved that exact problem."

---

# Part 3 — Interview execution

## 3.1 Your STAR stories (build these into 6–8 you can tell cold)

Interviews are won by **specific narratives**, not definitions. STAR = **S**ituation, **T**ask, **A**ction, **R**esult. Draft each below in your own words and rehearse out loud until it's ~90 seconds.

1. **Automated Jenkins provisioning.** *S:* teams needed isolated CI without manual setup. *T:* validate that a new product controller comes up fully configured. *A:* traced the Packer/Ansible golden image + `configure.py` boot flow — JCasC token replacement, per-controller SSH key generation, Radar-driven auth/jobs, K8s wiring. *R:* zero-touch controller provisioning; caught/verified failure modes before release. → *demonstrates: IaC, Jenkins internals, automation.*
2. **Hybrid build-node fleet.** K8s pods (nodeSelector by OS label) vs ephemeral VMs (SSH/JNLP); the decision logic; the 24h lease ceiling and teardown. → *K8s, provisioning, cost/lifecycle thinking.*
3. **Terraform + Ansible cluster build.** kubeadm on vSphere + AWS ARM, Calico, ServiceAccount RBAC, Terraform→Ansible inventory handoff, state-in-git trade-offs. → *IaC depth, "why" reasoning.*
4. **Reverse-proxy dynamic routing.** One hostname → 100+ controllers via Lua + memcached + Radar lookup; the 4h cache + flush API and the stale-IP bug it prevents. → *networking, service discovery, caching.*
5. **Debugging a cross-stack failure.** Pick a real one you've done via `/find-bug-source` — symptom → traced through Jenkinsfile → provisioning → build node → root cause → fix. → *operational excellence, systems thinking.*
6. **Secrets architecture.** Two tiers (Ansible Vault deploy-time vs AWS Secrets Manager build-time); in-memory-only decryption; 0600 files; loopback-only Docker socket. → *security.*
7. **Build-once-promote release validation.** Same artifact digest dev→qa→prod; you validate the release end-to-end (your `validate-release` workflow). → *CI/CD principles, quality gates.*
8. **A framework/automation you drove forward.** The JD explicitly wants "drive automation frameworks forward" — tell the story of a validation/automation improvement you built (e.g. the master-run fanout runner, or a reusable pipeline/script). → *initiative, "become SME quickly."*

**Delivery tips:** lead with the system, quantify where you can ("100+ controllers," "6 control-plane VMs, 2 per env," "86 plugins," "24h lease"), and always end on the *why* or the *result*.

## 3.2 Q&A bank — likely questions with strong, concise answers

**Fundamentals**

- *Difference between CI and CD?* → 1.8.1 verbatim. Add: "most enterprises run CI + Continuous Delivery with a prod gate."
- *Forward vs reverse proxy?* → 1.1.2. Give the "one outbound door for clients / one inbound door for servers" line + Orbit's OpenResty example.
- *Container vs VM?* → 1.3.1. "VM virtualizes hardware, container virtualizes the OS by sharing the host kernel via namespaces + cgroups."
- *What actually is a container?* → "a normal Linux process boxed in with namespaces (isolation) and cgroups (limits) on a layered filesystem."
- *Declarative vs imperative IaC?* → 1.5.1. "Terraform/CFN are declarative — you state desired end-state, the tool computes the diff."
- *Terraform vs Ansible?* → 1.6.3 table. "Terraform provisions infra, Ansible configures machines; Terraform builds it, Ansible configures it."
- *Terraform vs CloudFormation?* → 1.5.3 table. Be honest you use Terraform; CFN = AWS-native, managed state, auto-rollback.
- *What's in the Terraform state file and why does it matter?* → 1.5.2. "Maps code to real resources; needed for diffs; use remote backend + locking for teams; never leak it."
- *How does Ansible stay safe to re-run?* → idempotency + handlers (1.6.1/1.6.2).

**Kubernetes**

- *Walk me through what happens on `kubectl apply`.* → 1.4.5 control-loop sentence.
- *Pod vs Deployment vs Service?* → 1.4.2. Pod = ephemeral unit; Deployment = keeps N replicas + rolling updates/rollback; Service = stable IP/DNS in front of pods.
- *Why does a Service exist if pods have IPs?* → pod IPs churn; Service gives a stable virtual IP + DNS, selects pods by label.
- *Node stuck NotReady / pod stuck Pending — why?* → NotReady: no CNI installed (1.4.3); Pending: no node matches nodeSelector/resources/taints (1.4.2). *You've literally seen the label-mismatch case in Orbit.*
- *How did you build a cluster?* → kubeadm story (2.3): init + token + Calico + join + label.
- *Managed vs self-managed K8s?* → 1.4.4. "We self-manage with kubeadm, so I know the control-plane ops EKS abstracts."

**Jenkins / CI-CD**

- *Declarative vs scripted pipeline?* → 1.7.2.
- *How do agents connect?* → SSH vs JNLP(:50000) vs K8s-pod plugin (1.7.1) — give Orbit's Windows-JNLP / Linux-SSH / pod examples.
- *What's a shared library and why?* → 1.7.3 + pipeline-common. "Keeps 100+ Jenkinsfiles tiny and consistent; one place to fix a step for everyone."
- *How do you keep environments consistent?* → build-once-promote + JCasC + IaC (1.8.2 / 2.5).
- *Blue-green vs canary vs rolling?* → 1.8.3.
- *How do you handle secrets in a pipeline?* → `credentials()`/`withCredentials`, never echo, injected as masked env; at platform level the two-tier model (2.7).

**AWS / cloud**

- *IAM user vs role?* → 1.9.2. "Prefer roles — assumeable, short-lived, no static keys to leak; EC2 instance roles / IRSA for workloads."
- *How would you deploy a containerized app on AWS?* → ECR (image) → ECS/EKS (run) → ALB (traffic) → Route 53 (DNS) → Secrets Manager (secrets) → CloudWatch (observe) → CloudFormation/Terraform (all of it as code).
- *Security group vs NACL?* → SG = stateful, instance-level, allow-only; NACL = stateless, subnet-level, allow+deny.
- *Have you used OCI?* → 1.9.3 mapping + "Terraform's OCI provider means my IaC approach carries across."

**Behavioral / role-fit** (the JD stresses these)

- *"Drive automation frameworks forward"* → story #8. 
- *"Quickly become an SME on a new tool"* → "I onboard by tracing a real end-to-end flow through the source, then documenting it so the team gains the knowledge" (literally what orbit-academy is — you can mention you build internal knowledge bases).
- *"Operational excellence / on-call"* → story #5 (cross-stack debugging), plus "I think in terms of failure modes and root cause, and I write the fix back into a runbook so we don't relearn it."
- *"Collaborate with dev teams"* → "our platform is consumed by every product team; I validate their pipelines and help them map file changes to the right jobs."

## 3.3 System-design whiteboards (practice drawing these)

Expect an open-ended "design X." Structure every answer: **clarify requirements → sketch components → data/traffic flow → scaling → failure/rollback → security → observability.** Three you're primed for:

**(a) "Design a CI/CD pipeline for a microservice."**
> SCM (GitHub) + branch protection → webhook → CI (Jenkins/Actions): build → unit → static analysis + **security scan** → package immutable versioned artifact → push to registry (ECR/Artifactory) → CD: deploy to staging → integration/smoke tests → **approval gate** → deploy prod via **rolling/canary** → post-deploy verification + **auto-rollback** on health regression. Cross-cutting: IaC for envs (Terraform), secrets from Secrets Manager, everything versioned, notifications, dashboards/alerts. *Name the principles: fail-fast, build-once-promote, immutable artifacts.*

**(b) "Design multi-tenant Jenkins for 100+ teams."** → This is Orbit; you have the reference architecture. Isolated controller per team (blast-radius + noisy-neighbor isolation) → golden image (Packer/Ansible) + boot-time config (JCasC) → one hostname via reverse proxy with dynamic discovery + cache → elastic agent fleet (K8s pods + ephemeral VMs) → central system-of-record (Radar) → shared library for consistency → IaC + encrypted secrets. Discuss the trade-off vs one big shared Jenkins (isolation & customization vs more infra to manage).

**(c) "Provision and configure a fleet of servers from scratch."** → Terraform provisions VMs/network/LB/security groups → outputs feed Ansible inventory → Ansible configures (packages, users, config templates, services) idempotently → immutable-image variant (Packer bake, then boot = apply config) → secrets via Vault/Secrets Manager → health checks + observability agent → the whole thing in git, applied from CI. *Mention drift detection and re-runnability.*

## 3.4 The "why" rationale bank (senior signal)

Interviewers separate senior from mid by whether you can justify choices. Keep these ready:

- **Why immutable golden images?** Reproducible, fast boot, no config drift, offline/air-gapped builds, easy rollback (boot the old image). Cattle not pets.
- **Why a controller per team instead of one shared Jenkins?** Blast-radius isolation, per-team plugins/config, independent scaling — at the cost of more infra (justified by scale + isolation needs).
- **Why systemd + docker run instead of Compose/K8s for the control plane?** ~7 long-lived singletons; systemd already gives restart/ordering/boot; adding an orchestrator is weight for no benefit. *Right-sizing the tool.*
- **Why self-managed kubeadm instead of GKE/EKS for build nodes?** Hybrid on-prem vSphere + cloud ARM in one cluster, corp-network constraints, cost/control — accept the ops burden for the flexibility.
- **Why build-once-promote?** A rebuild per environment introduces drift; promoting one digest guarantees prod runs exactly what staging tested.
- **Why two secret tiers?** Separation of concerns + blast radius: rotating a build cert can't break the control plane and vice-versa.
- **Why a reverse proxy with a cache + flush API?** Decouples one stable hostname from churning backend IPs; cache for speed, flush for correctness when an IP moves.
- **Why RBAC/ServiceAccount least-privilege?** A compromised build pod can only do pods/exec/log in one namespace, not run the cluster.
- **Trade-off you should volunteer:** "state committed to git has no locking — fine for one operator and rare changes, but I'd move to a remote backend with locking the moment more than one person applies."

## 3.5 Rapid-fire cheat sheet (last-minute glance)

- **Ports:** 22 SSH · 80/443 HTTP(S) · 8080 Jenkins · 50000 JNLP · 5672 AMQP · 6443 K8s API · 2379-2380 etcd · 10250 kubelet · 11211 memcached.
- **HTTP codes:** 2xx ok · 3xx redirect · 401 unauth · 403 forbidden · 404 not found · 500 server error · 502/503 bad gateway/unavailable (proxy can't reach backend — a *you'll debug this* one).
- **Terraform:** provider · resource · state · plan/apply · module · remote backend + lock.
- **Ansible:** inventory · playbook · role · task/module · handler · template(Jinja2) · vault · idempotent · agentless/SSH.
- **K8s nouns:** pod · deployment · replicaset · service · ingress · namespace · configmap · secret · serviceaccount · RBAC(role+binding) · node · kubelet · apiserver · etcd · scheduler · CNI · nodeSelector · taint/toleration · requests/limits.
- **Jenkins:** controller · agent · executor · Jenkinsfile · declarative/scripted · stage/step/post · shared library · JCasC · multibranch · credentials().
- **CI/CD:** CI=integrate+test · CDelivery=one-click-to-prod · CDeployment=no-gate · fail-fast · build-once-promote · rolling/blue-green/canary.
- **Docker:** image=layers · container=running instance · Dockerfile · registry · tag/digest · multi-stage · namespaces+cgroups · `docker build/run/exec/logs/ps`.
- **AWS:** EC2 · VPC · SG(stateful)/NACL(stateless) · S3 · IAM(role>user) · ALB(L7)/NLB(L4) · Route53 · EKS · ECR · CloudFormation(stack/changeset) · Secrets Manager · CloudWatch · Batch · Lambda.
- **Orbit one-liners:** per-product Jenkins controllers · OpenResty proxy + memcached(4h) + Radar lookup · Packer+Ansible golden image · configure.py 10-module boot · kubeadm(vSphere+AWS-ARM)+Calico · pipeline-common shared lib · Ansible Vault + AWS Secrets Manager · systemd+docker control plane · build-once-promote dev→qa→prod.

## 3.6 Final prep checklist

- [ ] Can I give the 90-second Orbit overview (2.0) without notes?
- [ ] Can I draw the single diagram (0.2) and the K8s control loop (1.4.5)?
- [ ] Do I have 6–8 STAR stories rehearsed out loud (3.1)?
- [ ] Can I explain Terraform state, Ansible idempotency, and reverse vs forward proxy cleanly?
- [ ] For every AWS service in the JD, do I have the "responsibility → how I do it → AWS name" bridge (2.8)?
- [ ] Can I honestly frame Harness and CloudFormation ("haven't operated it, here's the responsibility and how it maps")?
- [ ] Do I have 3 "why/trade-off" answers ready to volunteer unprompted (3.4)?
- [ ] Questions to ask *them*: team's IaC maturity? Jenkins vs Harness split? on-call model? biggest reliability pain? — asking these signals seniority.

---

## Cross-references

- [[00-foundations]] — DNS/proxy/TLS/API primitives in more depth.
- [[01-orbit-overview]] · [[02-jenkins-multi-tenancy]] — the platform and multi-tenancy.
- [[05-networking]] — full traffic flow + the OpenResty routing algorithm.
- [[11-kubernetes]] — cluster topology, pod-template generation, init-container pattern.
- [[19-provisioning-deepdive]] — orbit-provisioner + NPS VM provisioning.
- [[20-jenkins-infrastructure]] — golden image, configure.py, JCasC, plugins at source level.
- [[21-infrastructure-as-code]] — orbit-delivery (Ansible), reverse proxies, Terraform K8s clusters at source level.
- [[07-build-lifecycle-e2e]] · [[08-pipeline-common]] — the build arc and shared library.
- [[09-credentials-security]] — the two secret tiers in full.

> **Remember the frame:** you don't just *know* these concepts — you *operate a platform that embodies every one of them*. Speak from the system. The fundamentals in Part 1 are your vocabulary; Orbit in Part 2 is your proof; Part 3 is how you deliver it.


