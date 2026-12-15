# Ticket 0: The World Before Orbit — Foundational Concepts

> **Purpose**: Before we can explain Orbit, we need to make sure you understand the building blocks it's made of. This file covers every foundational technology concept that Orbit uses. If you already know what CI/CD, Jenkins, Docker, and Kubernetes are, skip to the [Orbit Mapping Table](#how-these-map-to-orbit) at the end.

---

## Layer 1 — What Does a Software Company Need to Deliver Code?

### The Problem

Imagine you're writing a recipe app. You write code on your laptop, it works, you're happy. Now imagine 100 developers are writing code for 100 different security products — antivirus engines, firewalls, email scanners, endpoint protection. Each product needs to:

1. **Compile** the source code into runnable software (`.exe`, `.dll`, `.so` files)
2. **Test** it — does it actually work? Does it break anything?
3. **Sign** it — put a digital stamp on it saying "this software is genuine and hasn't been tampered with"
4. **Scan** it — make sure the software itself doesn't accidentally contain a virus (yes, even antivirus software gets scanned!)
5. **Package** it — bundle everything together for delivery
6. **Deliver** it — put it in a warehouse where customers can download it

Now do this **hundreds of times a day**, across **multiple operating systems** (Windows, macOS, Linux, and 10+ Linux flavors), with **different compilers and tools** for each.

Doing this manually? Impossible. You need a **factory** — an automated system that does all of this, every time someone pushes code.

### The Factory Analogy

Think of software delivery like a car manufacturing plant:

```
Raw Materials (code)
    ↓
Assembly Line (CI/CD pipeline)
    ↓
Quality Inspection (testing, scanning)
    ↓
Certification (code signing)
    ↓
Warehouse (artifact repository)
    ↓
Dealer (deployment to customers)
```

**Orbit is this entire factory**, built for Trellix (a cybersecurity company with 100+ products).

---

## Layer 2 — The Technology Building Blocks

### CI/CD — Continuous Integration / Continuous Delivery

**What it is:** An automated system that builds, tests, and ships code every time a developer makes a change.

- **Continuous Integration (CI)**: Every time code is pushed, it's automatically compiled and tested. This catches bugs early — "you broke something" within minutes, not weeks.
- **Continuous Delivery (CD)**: After CI passes, the software is automatically packaged and delivered to a warehouse (artifact repository), ready for deployment.

**Why it matters:** Without CI/CD, a team of 50 developers would spend weeks manually building and testing before a release. With CI/CD, every code push triggers the entire build-test-deliver pipeline automatically.

**Real-world example:** You push a bug fix at 2 PM. By 2:30 PM, the code is compiled, tested, signed, scanned, and sitting in the artifact warehouse — without you doing anything except pushing the code.

---

### Jenkins — The Automation Server

**What it is:** An open-source automation server written in Java. It's one of the oldest and most widely-used CI/CD tools. Think of Jenkins as a **factory floor manager** — it doesn't compile code itself, but it orchestrates WHO compiles WHAT, WHEN, and WHERE.

#### Key Jenkins Concepts

**Jobs and Pipelines:**
- A **job** is a single task Jenkins can run (e.g., "compile product X")
- A **pipeline** is a sequence of jobs/steps that form a complete workflow (compile → test → sign → deliver)
- A **Jenkinsfile** is a text file that defines a pipeline — think of it as the **recipe** for building a product

```groovy
// Simplified Jenkinsfile example
pipeline {
    agent any
    stages {
        stage('Compile') {
            steps { sh 'make build' }
        }
        stage('Test') {
            steps { sh 'make test' }
        }
        stage('Deliver') {
            steps { sh 'make deliver' }
        }
    }
}
```

**Master and Agent Architecture:**
- The **master** (also called controller) is the brain — it schedules jobs, stores configuration, and serves the UI
- **Agents** (also called nodes or workers) are the machines that actually execute the work
- Why separate? The master manages dozens of agents. If compilation takes 2 hours of CPU, you don't want that running on the master and blocking everything else

```
Jenkins Master (the boss)
    ├── Agent 1 (Windows machine - compiles .exe files)
    ├── Agent 2 (Linux machine - compiles .so files)
    ├── Agent 3 (macOS machine - compiles .app files)
    └── Agent 4 (another Linux machine - runs tests)
```

**Plugins:**
- Jenkins is **extremely modular** — it has 1,800+ plugins
- Plugins add capabilities: Git integration, Docker support, Slack notifications, Kubernetes connectivity, etc.
- Think of plugins like apps on a phone — the phone (Jenkins) is useful on its own, but plugins make it powerful

**Shared Libraries:**
- Reusable code that every pipeline can use
- Instead of copying-pasting the same "sign the software" code into 100 Jenkinsfiles, you write it once in a shared library
- Every Jenkinsfile just calls `signing()` and the shared library does the work

**Multi-branch Pipelines:**
- Jenkins can automatically detect branches in a Git repository
- Each branch gets its own pipeline: `main`, `feature/new-login`, `bugfix/crash-on-startup`
- When a new branch is pushed, Jenkins automatically creates a pipeline for it

---

### Virtual Machines vs Containers

These are two ways to create **isolated computing environments**. Both are critical to Orbit.

#### Virtual Machines (VMs)

**What it is:** A full computer simulated inside another computer. A VM has its own operating system, its own memory, its own disk — it's like running a complete PC inside your PC.

```
Physical Server (Host)
├── VM 1: Windows Server 2022 (8 GB RAM, 100 GB disk)
├── VM 2: Red Hat Linux 8.4 (4 GB RAM, 50 GB disk)
└── VM 3: macOS 12 (16 GB RAM, 200 GB disk)
```

**Advantages:**
- Complete isolation — VMs can't affect each other
- Can run any operating system (Windows VM on a Linux host, etc.)
- Behaves exactly like a real computer

**Disadvantages:**
- Heavy — each VM includes a full OS (several GB just for the OS)
- Slow to start — booting a full OS takes minutes
- Resource-intensive — needs its own RAM, CPU, disk allocation

**Hypervisor:** The software that creates and manages VMs.
- **vSphere (VMware):** The most popular enterprise hypervisor. Runs on physical servers in a data center (on-premises).
- **GCP Compute Engine:** Google's cloud VM service. Same concept, but Google owns the physical servers.
- **AWS EC2:** Amazon's cloud VM service.

#### Containers

**What it is:** A lightweight, isolated process that shares the host operating system's kernel. Think of a VM as a full house, and a container as an apartment in a building — apartments share walls and plumbing, but each has its own space.

```
Physical Server (Host OS: Linux)
├── Container 1: CentOS 7 + build tools (200 MB)
├── Container 2: Ubuntu 22 + Python (150 MB)
└── Container 3: Debian 10 + Java (180 MB)
```

**Advantages:**
- Lightweight — no full OS, just the app and its dependencies (MBs, not GBs)
- Fast — starts in seconds, not minutes
- Efficient — dozens of containers can run on a single host

**Disadvantages:**
- Less isolation than VMs (they share the host kernel)
- Can only run Linux containers on Linux hosts (mostly — Windows containers exist but are rare)
- Some software needs full VM-level access (e.g., kernel drivers, certain security tools)

#### Docker

**What it is:** The most popular container technology. Docker does three things:
1. **Dockerfile** — a recipe for building a container image (like a Jenkinsfile for containers)
2. **Image** — the built container package (like an ISO file for a VM)
3. **Container** — a running instance of an image

```dockerfile
# Example Dockerfile
FROM ubuntu:22.04           # Start with Ubuntu base
RUN apt-get install gcc     # Install C compiler
RUN apt-get install git     # Install Git
COPY build.sh /build.sh     # Copy our build script in
CMD ["/build.sh"]           # Run this when the container starts
```

**Docker Registry:** A warehouse for container images. Like an app store, but for container images. Images are pushed to a registry and pulled from it when needed.

#### Kubernetes (K8s)

**What it is:** An orchestration system that automatically manages thousands of containers. If Docker is a shipping container, Kubernetes is the **entire port** — cranes, scheduling, routing, load balancing.

**Key concepts:**
- **Pod:** The smallest unit in K8s — one or more containers running together. Think of it as a workspace.
- **Node:** A machine (VM or physical) that runs pods. Think of it as a shelf in the warehouse.
- **Cluster:** A group of nodes managed together.
- **Scheduler:** The brain that decides which pod runs on which node (based on available resources).
- **Service:** A stable network endpoint for a group of pods (pods come and go, the service address stays the same).

```
K8s Cluster
├── Node 1 (8 CPU, 32 GB RAM)
│   ├── Pod A (build agent for Product X)
│   └── Pod B (build agent for Product Y)
├── Node 2 (8 CPU, 32 GB RAM)
│   ├── Pod C (build agent for Product Z)
│   └── Pod D (monitoring agent)
└── Node 3 (4 CPU, 16 GB RAM)
    └── Pod E (pypeline proxy agent)
```

**Why K8s instead of just Docker?** Docker runs containers on ONE machine. K8s runs containers across THOUSANDS of machines, automatically handling:
- Where to run each container (scheduling)
- What to do if a container crashes (restart it)
- How to scale up when there's more work (add more containers)
- How containers find each other (service discovery)

---

### Infrastructure as Code (IaC)

**What it is:** Managing servers and infrastructure by writing code instead of clicking buttons in a web console. Just like you version-control your application code in Git, you version-control your infrastructure in Git.

**Why it matters:** If your server catches fire (literally or figuratively), and you set it up by clicking buttons, you need to remember every click to rebuild it. If you set it up with code, you just run the code again.

#### Terraform

**What it does:** Declares "I want these resources to exist" and creates them.

```hcl
# Example: Create a GCP VM
resource "google_compute_instance" "jenkins_master" {
  name         = "jenkins-master-proteto"
  machine_type = "n1-standard-4"
  zone         = "us-central1-a"
  
  boot_disk {
    initialize_params {
      image = "projects/my-project/global/images/jenkins-master-4-19-0"
    }
  }
}
```

Terraform tracks what exists (in a "state file") and only creates/changes what's different. You don't say "create this VM" — you say "this VM should exist" and Terraform figures out the delta.

#### Ansible

**What it does:** Runs setup commands on servers automatically. You write a "playbook" that says "install Java, configure Jenkins, copy certificates" and Ansible SSHes into the server and does it.

```yaml
# Example Ansible playbook
- hosts: jenkins_servers
  roles:
    - base          # Install OS packages, create users
    - jenkins       # Install Jenkins, configure JVM
    - plugins       # Install 85 Jenkins plugins
    - security      # Set up TLS certificates, auth plugins
```

**Difference from Terraform:**
- Terraform creates the VM (infrastructure)
- Ansible configures what's ON the VM (software, settings, files)
- They work together: Terraform creates a blank VM, Ansible turns it into a Jenkins server

#### Packer

**What it does:** Creates pre-configured VM or container images (called **golden images**).

Instead of:
1. Create blank VM
2. Run Ansible to install everything (takes 20 minutes)

You do:
1. **Once:** Create blank VM → run Ansible → snapshot the configured VM → save as an image
2. **Every time after:** Create new VM from the pre-configured image (takes 2 minutes)

Think of it like cooking: instead of making bread from scratch every morning, you prepare frozen dough ahead of time. When you need bread, just bake the prepared dough.

---

### Networking Fundamentals

How computers talk to each other.

#### DNS (Domain Name System)

**What it is:** A phone book for the internet. Translates human-readable names into machine addresses.

- You type `jenkins.orbit.corp.entsec.com` in your browser
- DNS translates that to `10.128.0.45` (an IP address)
- Your browser connects to that IP address

**Why it matters:** Without DNS, you'd have to memorize IP addresses for every server.

#### Reverse Proxy

**What it is:** A traffic cop that sits between users and backend servers. Users talk to the proxy, and the proxy decides which backend server to forward the request to.

```
User's browser → Reverse Proxy → Jenkins Master A (product X)
                               → Jenkins Master B (product Y)
                               → Jenkins Master C (product Z)
```

**Why it matters:** Users see ONE hostname (`jenkins.orbit.corp.entsec.com`). Behind that hostname, there could be 100 different Jenkins servers. The reverse proxy routes each request to the correct one.

**Common reverse proxy software:** nginx, HAProxy, Apache, OpenResty (nginx + Lua scripting)

#### TLS/HTTPS

**What it is:** Encrypted communication. When you see the padlock in your browser, that's TLS.

- **HTTP:** Plain text — anyone on the network can read what you're sending
- **HTTPS:** Encrypted with TLS — only the sender and receiver can read the data
- **Certificate:** A digital document that proves "this server is who it claims to be"

#### Ports

**What they are:** Different services on the same machine listen on different port numbers. Think of a port like an apartment number in a building — the IP address is the building, the port is the apartment.

- Port 80: HTTP (web traffic)
- Port 443: HTTPS (encrypted web traffic)
- Port 8080: Common for Jenkins UI
- Port 22: SSH (secure shell — remote command line access)
- Port 50000: Jenkins JNLP (how Jenkins agents connect to the master)
- Port 5672: RabbitMQ (message queue)

---

### APIs and Message Queues — How Services Communicate

#### REST API

**What it is:** A way for programs to talk to each other over HTTP. One program sends a request, the other sends a response. Like a conversation.

```
GET /api/products/42          →  Returns product #42's details
POST /api/builds              →  Creates a new build record
PUT /api/builds/123/status    →  Updates build #123's status
```

**Real example:** When a Jenkins build finishes compiling, it calls Radar's API: `POST /api/BuildRecord` with details about what was built. Radar saves that information in its database.

#### Message Queue (RabbitMQ / AMQP)

**What it is:** A fire-and-forget communication system between services. Instead of calling an API and waiting for a response, you drop a message in a queue and move on. Another service picks up the message whenever it's ready.

```
Radar: "Hey, please create a new Jenkins server for Product X"
    ↓ drops message in RabbitMQ queue
    ↓ (Radar doesn't wait — it moves on to other work)

orbit-provisioner: (picks up message from queue)
    "Got it, creating a GCP VM now..."
    (5 minutes later, VM is ready)
    "Done! Calling Radar back to report success."
```

**Why queues instead of APIs?**
- **Decoupling:** The sender doesn't need to know who processes the message
- **Resilience:** If the processor is down, messages wait in the queue until it comes back
- **Async:** The sender doesn't block waiting for a slow operation (like creating a VM)

**AMQP:** Advanced Message Queuing Protocol — the standard protocol that RabbitMQ implements

---

### Cloud Providers

**What they are:** Companies that rent out computing resources (VMs, storage, networks, databases) over the internet. Instead of buying physical servers, you rent them by the hour.

| Provider | Full Name | Used in Orbit for... |
|----------|-----------|---------------------|
| **GCP** | Google Cloud Platform | Jenkins master VMs, Radar servers, K8s clusters |
| **AWS** | Amazon Web Services | Some build nodes (ARM architecture), secrets storage (AWS Secrets Manager) |
| **vSphere** | VMware vSphere | On-premises VMs (build nodes, legacy infrastructure) |

**On-premises vs Cloud:**
- **On-premises (on-prem):** You own the physical servers in your own data center. Full control, but you're responsible for everything (power, cooling, hardware failures, capacity).
- **Cloud:** You rent servers from a provider. They handle the hardware; you just use it. Pay by the hour/GB. Can scale up/down instantly.
- **Hybrid:** Some things in the cloud, some on-prem. That's where Orbit is right now — migrating from vSphere (on-prem) to GCP (cloud).

---

### Artifact Repository (Artifactory)

**What it is:** A warehouse for built software. After code is compiled, tested, signed, and scanned, the final artifacts (`.exe`, `.rpm`, `.deb`, `.msi`, `.tar.gz` files) are uploaded to Artifactory.

Think of it like Amazon's warehouse — products (artifacts) are stored with metadata (version, build date, checksums), and consumers (deployment systems, customers) pull from it.

**Why not just store files on a regular file server?**
- Version management (multiple versions of the same artifact)
- Checksum verification (ensure files aren't corrupted)
- Access control (who can publish, who can download)
- Metadata (build info, dependencies, provenance)

---

### Code Signing

**What it is:** Digitally signing software to prove:
1. **Who built it** (authenticity — this came from Trellix, not a hacker)
2. **It hasn't been modified** (integrity — nobody tampered with the file after signing)

**How it works (simplified):**
1. Trellix has a private signing key (kept secret, often in a Hardware Security Module — a tamper-resistant physical device)
2. When software is built, the signing tool creates a digital signature using the private key
3. The signature is embedded in the software file
4. When a customer installs the software, their OS checks the signature using Trellix's public key
5. If the signature is valid, the OS trusts the software. If not, it shows a "Publisher: Unknown" warning

**Why it matters for Orbit:** Trellix builds security software. If a bad actor could distribute unsigned malware pretending to be Trellix antivirus, the consequences would be catastrophic. Every Orbit build MUST be signed before delivery.

**Platform differences:**
- **Windows:** Uses Authenticode signing (SHA-1 and SHA-2)
- **macOS:** Uses Apple codesigning + notarization (Apple must verify the software too)
- **Linux:** Uses GPG signing for packages, and kernel module signing for drivers

---

### Secrets Management

**What it is:** Securely storing passwords, API keys, certificates, and other sensitive data that software needs at runtime.

**The problem:** Your Jenkins pipeline needs a GitHub token to pull code, an Artifactory password to upload artifacts, and a signing key to sign binaries. You can't put these in the Jenkinsfile — that's in Git, and anyone with repo access would see them.

**The solution:** A dedicated secrets store:
1. Secrets are stored in an encrypted vault
2. At build time, the pipeline requests the secrets it needs
3. The vault checks permissions (does this product team own this secret?)
4. If authorized, the vault returns the secret — it's available only during the build
5. After the build, the secret is wiped from the agent's environment

**AWS Secrets Manager:** The specific secrets store service (from Amazon) that Orbit uses to store actual secret values.

---

## Layer 3 — How These Map to Orbit

Now that you know the building blocks, here's how each one appears in Orbit:

| Concept | Orbit Component | What It Does |
|---------|----------------|--------------|
| CI/CD Platform | **Orbit** (the whole thing) | Multi-tenant CI/CD for 100+ Trellix products |
| Automation Server | **Jenkins** (path-multiplexed instances) | One Jenkins master per product team, all behind one URL |
| Shared Library | **pipeline-common** (54 Groovy steps) | Every Jenkinsfile reuses the same build/sign/deliver logic |
| System of Record | **Radar** (ASP.NET Core + React) | Tracks every product, build, credential, and server |
| VM Provisioning (servers) | **orbit-provisioner** (C# + AMQP) | Creates per-product Jenkins master VMs in GCP |
| VM/Container Provisioning (builds) | **NPS** (Groovy/Java, 437 classes) | Creates ephemeral build nodes for each build |
| Docker Images | **orbit-docker** (49 Dockerfiles) | Pre-built Linux container images for build agents |
| VM Golden Images | **PDS-templates** (Packer + Ansible) | Pre-configured VM templates for build nodes |
| Golden Image for Jenkins | **orbit-jenkins-master-legacy** (Packer + Ansible) | Pre-configured Jenkins master image with 85 plugins |
| Reverse Proxy | **orbit-reverse-proxy** (OpenResty/nginx + Lua) | Routes browser requests to the correct Jenkins master |
| Message Queue | **RabbitMQ** (AMQP) | Radar → orbit-provisioner communication |
| Artifact Repository | **Artifactory** (`artifactory.trellix.com`) | Stores all compiled, signed, scanned artifacts |
| Code Signing | **fastsigningsvr** (signing service) | Signs Windows/Mac/Linux builds per platform |
| AV Scanning | **AVScan** (via orbit-pypeline) | Scans built artifacts for malware |
| Secrets Store | **Radar Vault** (metadata) + **AWS Secrets Manager** (values) | Per-product credential management |
| K8s Clusters | **orbit-k8s-clusters-terraform** | Hosts pypeline proxy pods and Docker build agents |
| IaC for VMs | **Terraform** (orbit-k8s-clusters-terraform) | Defines K8s cluster infrastructure |
| Server Configuration | **Ansible** (orbit-delivery, orbit-jenkins-master-legacy) | Configures Jenkins masters and deploys Orbit itself |
| Python Build Helper | **orbit-pypeline** (6 CLI subcommands) | Runs on build nodes — AV scan, NPS, signing, Radar |
| Build Tracking | **BuildRecord** (Radar entity) | Every build gets a unique record with steps, BOM, milestones |
| Quality Gates | **Milestones** (0→525 numeric scale) | RTQA → RTS → RTM progression for releases |
| Deployment | **CDA** (Cloud Deployment API) | Consumes Radar build records to deploy artifacts |

### Why Did Orbit Build Its Own Platform?

You might wonder: why not use GitHub Actions, GitLab CI, or AWS CodePipeline?

1. **Scale and multi-tenancy**: 100+ product teams, each with custom build environments (specific OS versions, compilers, security tools). Cloud CI/CD services don't support this level of per-team customization.

2. **Security requirements**: Trellix builds security software. Build infrastructure needs corporate-network isolation, HSM-backed code signing, mandatory AV scanning, and full audit trails. Public cloud CI/CD can't provide this out of the box.

3. **Legacy and investment**: Orbit was built when Jenkins was the dominant CI/CD tool (2015-era). The McAfee → Trellix transition inherited a massive existing Jenkins ecosystem. Migrating 100+ teams to a new platform would take years and provide little incremental value.

4. **Build node diversity**: Builds need Windows, macOS, 10+ Linux flavors, both x86 and ARM architectures, VMs with full kernel access for driver signing, and containers for lightweight builds. No cloud CI/CD service supports this range natively.

5. **Compliance**: Every artifact must have a signed BOM (Bill of Materials), pass AV scanning, and go through promotion gates (RTQA → RTM) before reaching customers. These workflows are deeply integrated into Orbit's pipeline library and Radar tracking.

---

## What's Next

Now that you understand the building blocks, you're ready for **Ticket 1: The Orbit Universe** — where we'll see how all these pieces are assembled into a complete, working platform.

---

*Prerequisites for next ticket: You should now understand what CI/CD, Jenkins, VMs, containers, Docker, K8s, IaC, DNS, reverse proxies, APIs, message queues, cloud providers, artifact repositories, code signing, and secrets management are.*
