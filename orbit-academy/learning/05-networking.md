# Ticket 5: Networking — How Traffic Flows Through Orbit

> **Prerequisites:** [00 — Foundations](00-foundations.md) (DNS, reverse proxy, TLS, ports, APIs), [01 — Orbit Universe](01-orbit-overview.md) (subsystems), [02 — Jenkins Multi-Tenancy](02-jenkins-multi-tenancy.md) (path-multiplexed masters), [04 — Two-Agent Dance](04-two-agent-dance.md) (pypeline pod ↔ build node communication)

---

## Layer 1 — The Foundation (explain it to a 10th grader)

### The Corporate Campus Analogy

Imagine Orbit as a large corporate campus with dozens of buildings (Jenkins masters), each housing a different department (product team).

```
  ┌──────────────────────────────────────────────────────────────────────┐
  │                      ORBIT CORPORATE CAMPUS                         │
  │                                                                      │
  │   🏢 Reception Desk                 📋 Central Records Office       │
  │   (orbit-reverse-proxy)             (Radar)                         │
  │   "Which building do you need?"     "Here's building 47's address"  │
  │                                                                      │
  │   ┌──────────┐ ┌──────────┐ ┌──────────┐ ┌──────────┐              │
  │   │Building 1│ │Building 2│ │Building 3│ │  ...47   │   ...100+    │
  │   │(Team A)  │ │(Team B)  │ │(Team C)  │ │(Team X)  │              │
  │   │Jenkins   │ │Jenkins   │ │Jenkins   │ │Jenkins   │              │
  │   └──────────┘ └──────────┘ └──────────┘ └──────────┘              │
  │                                                                      │
  │   📫 Internal Mail Room              🏗️ Construction Yard           │
  │   (RabbitMQ)                         (Build Nodes)                  │
  │   "Deliver this message to           "Temporary workers come        │
  │    the provisioner"                   and go through the            │
  │                                       back gate"                    │
  └──────────────────────────────────────────────────────────────────────┘
```

When you (a developer) want to access your Jenkins dashboard:

1. You type `jenkins.orbit.corp.entsec.com/product/my_product/` into your browser
2. DNS resolves this to the **reception desk** (the reverse proxy server)
3. The receptionist looks at the URL path, sees "my_product," and checks the address book (Memcached cache)
4. If the address is cached, they direct you to the right building immediately
5. If not, they call the **Central Records Office** (Radar API): "What's the IP for my_product?"
6. Radar responds: "Building 47, IP address 10.x.x.x"
7. The receptionist memorizes this for the next 4 hours (caches it), then sends you there
8. Your browser connects to Building 47's Jenkins instance

### Why is this complex?

In a simple setup, you'd have one server with one IP address. But Orbit has:
- **100+ Jenkins masters** — each a separate VM with its own IP
- **One shared hostname** — `jenkins.orbit.corp.entsec.com` (users don't need to remember individual IPs)
- **Dynamic infrastructure** — Jenkins masters can be reprovisioned (new IP), so the routing must be dynamic
- **Multiple services** — Jenkins, Radar, RabbitMQ, the provisioner — all need to talk to each other
- **Build nodes** — temporary VMs that appear and disappear hundreds of times per day

The networking layer is the glue that makes all these pieces discoverable and connected.

### Three types of traffic

All Orbit traffic falls into three categories:

1. **User → Jenkins** (external): Developer opens their Jenkins dashboard in a browser. Goes through the reverse proxy.
2. **Service ↔ Service** (internal): Jenkins talks to Radar, Radar talks to RabbitMQ, the provisioner talks to GCP. These happen over the corporate network.
3. **Jenkins ↔ Build Nodes** (build-time): The pypeline pod connects to build nodes via SSH or HTTP. These are temporary connections that last only for one build.

---

## Layer 2 — How It Works (architecture and flows)

### The Complete Network Map

```
                                    INTERNET / CORPORATE NETWORK
  ┌──────────────────────────────────────────────────────────────────────┐
  │                                                                      │
  │  Developer's Browser                                                 │
  │  https://jenkins.orbit.corp.entsec.com/product/acme/                │
  │                                                                      │
  └──────────────────────────┬───────────────────────────────────────────┘
                             │ DNS resolves to proxy host
                             ▼
  ┌──────────────────────────────────────────────────────────────────────┐
  │  PROXY SERVER (jenkins.orbit.corp.entsec.com / 10.17.183.15)        │
  │  ┌─────────────────────────────────────────────────────────────┐    │
  │  │  orbit-reverse-proxy (OpenResty = nginx + Lua)              │    │
  │  │  Ports: 80 (→HTTPS redirect), 443 (main), 9999 (admin)     │    │
  │  │                                                             │    │
  │  │  /product/<name>/ → Lua extracts name                       │    │
  │  │    → Memcached lookup (cache hit? use IP)                   │    │
  │  │    → Cache miss? → Radar API → get IP → cache 4 hours      │    │
  │  │    → proxy_pass http://<jenkins_ip>:8080                    │    │
  │  └───────────────┬─────────────────────────────────────────────┘    │
  │  ┌───────────────▼──────┐                                          │
  │  │  memcached            │  product_name → Jenkins IP (TTL 4h)     │
  │  │  :11211 (internal)    │                                          │
  │  └──────────────────────┘                                          │
  └─────────────────────────────┬────────────────────────────────────────┘
          Radar API call        │        proxy_pass
          (cache miss)          │         (cached IP)
                                │              │
                                ▼              ▼
  ┌──────────────────────────────┐  ┌──────────────────────────────────┐
  │  RADAR SERVER                │  │  JENKINS MASTER VMs              │
  │  (radar.orbit.corp.entsec.  │  │  (one per product team)          │
  │   com / 10.17.183.16)       │  │                                  │
  │                              │  │  Each listens on :8080 (HTTP)   │
  │  ┌────────────────────────┐ │  │  Each has pipeline-common        │
  │  │ radar-proxy (nginx)    │ │  │  mounted via FSSCM               │
  │  │ :80, :443, :8080       │ │  │                                  │
  │  │                        │ │  │  ┌─────────────────────────────┐ │
  │  │ /     → radar-client   │ │  │  │ Jenkins Master A (10.x.x.1)│ │
  │  │ /api/ → radar-backend  │ │  │  │ Jenkins Master B (10.x.x.2)│ │
  │  │ /provisioner/ → orbit- │ │  │  │ Jenkins Master C (10.x.x.3)│ │
  │  │   provisioner           │ │  │  │         ...100+ more       │ │
  │  │ /rabbitmq/ → mgmt UI  │ │  │  └─────────────────────────────┘ │
  │  └────────────────────────┘ │  └──────────────────────────────────┘
  │                              │
  │  ┌────────────────────────┐ │     ┌──────────────────────────────┐
  │  │ radar-backend :8080    │ │     │  BUILD NODES (ephemeral)      │
  │  │ radar-client :80       │ │     │                                │
  │  │ orbit-provisioner :8080│ │     │  Connected via:                │
  │  │ RabbitMQ :5672 (AMQP)  │ │     │  • SSH :22 (Linux/Mac)        │
  │  │   :15672 (mgmt, int.)  │ │     │  • HTTP :9092 (Windows boot)  │
  │  └────────────────────────┘ │     │  • JNLP :50000 (Windows run)  │
  └──────────────────────────────┘     └──────────────────────────────┘
```

### Traffic Pattern 1: User → Jenkins (the reverse proxy)

This is the most visible traffic path — a developer accessing their Jenkins instance.

**Technology:** OpenResty (nginx + LuaJIT) with Memcached cache.

**Flow:**
1. User navigates to `https://jenkins.orbit.corp.entsec.com/product/acme/job/my-build/`
2. DNS resolves to the proxy server IP (e.g., `10.17.183.15` for PROD)
3. Port 80 (HTTP) → 301 redirect to HTTPS
4. Port 443 (HTTPS) → OpenResty receives the request
5. Lua script `proxy.lua` extracts `acme` from the URL path
6. Normalizes the name (lowercase, underscores replace spaces)
7. Checks Memcached: "Do I have an IP for `acme`?"
8. Cache miss → Subrequest to Radar: `GET /api/product/getProductByShortName?shortName=acme`
9. Radar responds with Jenkins master IP
10. Lua caches the IP for 4 hours (14,400 seconds)
11. `proxy_pass http://<ip>:8080` forwards the request to that Jenkins master
12. Jenkins master responds, proxy relays back to user

**Key design choice:** Path-based routing, not subdomain-based. All teams share one hostname. The product name is in the URL path (`/product/<name>/`), not a subdomain (`<name>.jenkins.orbit...`). This avoids wildcard DNS records and wildcard TLS certificates.

### Traffic Pattern 2: Service ↔ Service (internal communication)

Orbit's services talk to each other using a mix of REST APIs and one message queue:

| From | To | Protocol | Port | Purpose |
|---|---|---|---|---|
| Jenkins master | Radar backend | HTTPS (REST) | 443/8080 | Build lifecycle: create BuildRecord, post steps, advance milestones |
| Radar backend | RabbitMQ | AMQP | 5672 | Publish messages to provision/destroy Jenkins servers |
| orbit-provisioner | RabbitMQ | AMQP | 5672 | Consume provisioning messages |
| orbit-provisioner | GCP | gRPC | 443 | Create/destroy Compute Engine VMs |
| orbit-provisioner | New Jenkins VMs | SSH | 22 | Upload config and run setup scripts |
| Radar client (UI) | Radar backend | HTTPS (REST) | 443 | All user interactions in the Radar dashboard |
| orbit-reverse-proxy | Radar backend | HTTPS (REST) | 443 | Product name → Jenkins IP lookups (cache miss path) |

**RabbitMQ is the only asynchronous hop.** Every other communication in Orbit is synchronous request-response. When Radar needs a new Jenkins server provisioned, it publishes an AMQP message to RabbitMQ. The orbit-provisioner subscribes to that queue and processes it. This is the only place where "fire and forget" messaging exists.

### Traffic Pattern 3: Jenkins ↔ Build Nodes (build-time)

During a build, the pypeline pod and build node communicate using OS-specific protocols:

| Connection | Protocol | Port | Direction | Duration |
|---|---|---|---|---|
| SSH to Linux/Mac node | SSH | 22 | Jenkins → Node | Entire build |
| Bootstrap command to Windows node | HTTP | 9092 | Pypeline pod → Node | One-shot at start |
| Windows agent JNLP | TCP | 50000 | Node → Jenkins | Entire build |
| K8s sidecar communication | exec | N/A | Same pod | Entire build |

Build nodes also make outbound connections during builds:

| From Build Node | To | Protocol | Port | Purpose |
|---|---|---|---|---|
| orbit-pypeline | Radar API | HTTPS | 443 | Post build steps, milestones |
| orbit-pypeline | Signing service | HTTPS | 443 | Sign build artifacts |
| orbit-pypeline | AV scanner | HTTPS | 443 | Antivirus scanning |
| git | GitHub Enterprise | HTTPS | 443 | Clone source code |
| gradle/npm/pip | Artifactory | HTTPS | 443 | Download dependencies |
| Build tools | Corporate proxy | HTTP | 9090 | All internet-bound traffic |

All outbound traffic from build nodes goes through the corporate HTTP proxy (`proxy.ess.gslb.entsec.com:9090`).

### The Two Proxy Servers

Orbit has **two separate nginx proxies** serving different roles:

| Aspect | orbit-reverse-proxy | radar-proxy |
|---|---|---|
| **Runs on** | Proxy server (jenkins.orbit...) | Radar server (radar.orbit...) |
| **Technology** | OpenResty (nginx + Lua + Memcached) | Plain nginx |
| **Routes to** | Jenkins master VMs (100+ backends) | 4 containers on the same host |
| **Logic** | Dynamic routing via Lua + Radar API lookup | Static location-based routing |
| **Published ports** | 80, 443, 9999 | 80, 443, 8080 |

```
  orbit-reverse-proxy                        radar-proxy
  (dynamic, product-based)                   (static, path-based)

  /product/acme/     → Jenkins A (10.x.x.1) / (root)       → radar-client :80
  /product/phoenix/  → Jenkins B (10.x.x.2) /api/          → radar-backend :8080
  /product/proteto/  → Jenkins C (10.x.x.3) /provisioner/  → orbit-provisioner :8080
                                             /rabbitmq/     → RabbitMQ mgmt :15672
```

### Docker Networking

On each Orbit server (proxy and radar), all containers join a shared Docker bridge network called `orbit_network`. Containers find each other using Docker's embedded DNS resolver (`127.0.0.11`):

```
  ┌── orbit_network (Docker bridge) ──────────────────────────┐
  │                                                            │
  │  On Radar server:                                          │
  │  ┌────────────────┐  ┌────────────────┐  ┌─────────────┐ │
  │  │ radar-proxy     │  │ radar-backend  │  │ radar-client│ │
  │  │ .service        │  │ .service       │  │ .service    │ │
  │  │ :80,:443,:8080  │  │ :8080 internal │  │ :80 internal│ │
  │  └────────────────┘  └────────────────┘  └─────────────┘ │
  │  ┌────────────────┐  ┌────────────────┐                   │
  │  │ provisioner    │  │ rabbitmq       │                   │
  │  │ .service       │  │ .service       │                   │
  │  │ :8080 internal │  │ :5672,:15672   │                   │
  │  └────────────────┘  └────────────────┘                   │
  │                                                            │
  │  On Proxy server:                                          │
  │  ┌────────────────┐  ┌────────────────┐                   │
  │  │ orbit-reverse- │  │ memcached      │                   │
  │  │ proxy.service  │  │ .service       │                   │
  │  │ :80,:443,:9999 │  │ :11211 internal│                   │
  │  └────────────────┘  └────────────────┘                   │
  └────────────────────────────────────────────────────────────┘
```

Only radar-proxy and orbit-reverse-proxy publish ports to the host OS. All other containers (radar-backend, radar-client, provisioner, memcached) are reachable only within the `orbit_network`. This is a security measure — the backend services are never directly exposed.

### Host Inventory

| Environment | Proxy Host (Jenkins) | IP | Radar Host | IP | Subnet |
|---|---|---|---|---|---|
| **DEV** | `jenkins-dev.orbit.corp.entsec.com` | `10.17.182.14` | `radar-dev.orbit.corp.entsec.com` | `10.17.182.18` | `10.17.182.0/24` |
| **QA** | `jenkins-qa.orbit.corp.entsec.com` | `10.17.182.15` | `radar-qa.orbit.corp.entsec.com` | `10.17.182.16` | `10.17.182.0/24` |
| **PROD** | `jenkins.orbit.corp.entsec.com` | `10.17.183.15` | `radar.orbit.corp.entsec.com` | `10.17.183.16` | `10.17.183.0/24` |

DEV and QA share a GCP project (`svc-orbit-dev-11`) and subnet. PROD has its own project (`svc-orbit-prod-11`) and subnet — complete network isolation between PROD and non-PROD.

### Kubernetes Cluster Networking

The K8s clusters (where pypeline pods run) have their own networking layer:

- **K8s version:** 1.28.7
- **CNI (Container Network Interface):** Calico v3.25.0 — handles pod-to-pod and pod-to-external networking
- **Pod CIDR:** `10.244.0.0/16` — the IP range assigned to pods
- **Hybrid topology:** Control plane on vSphere VMs (on-prem), some workers on AWS (us-west-2)

| Environment | vSphere Workers | AWS Workers | Total |
|---|---|---|---|
| PROD | 9 (CentOS + RHEL) | 2 (ARM) | 11 |
| QA | 5 | 2 | 7 |
| DEV | 4 | 2 | 6 |

K8s firewall ports:

| Port | Protocol | Where | Purpose |
|---|---|---|---|
| 6443 | TCP | Master | K8s API server |
| 2379-2380 | TCP | Master | etcd (cluster state) |
| 10250-10252 | TCP | Master + Workers | kubelet, kube-scheduler, kube-controller |
| 8285, 8472 | UDP | Master + Workers | Calico VXLAN overlay network |
| 30000-32767 | TCP | Workers | NodePort services |
| 50000 | TCP | Jenkins masters | JNLP agent connections |

---

## Layer 3 — Under the Hood (expert implementation details)

### orbit-reverse-proxy — The Routing Engine

**Technology:** OpenResty (nginx + LuaJIT) running on Alpine Linux. Published as a Docker image to `artifactory.trellix.com/orbit-docker-local/orbit-reverse-proxy:<version>`.

**Runtime configuration:** Four required environment variables, injected via `entrypoint.sh` using `envsubst`:
- `DNS_RESOLVER` — Corporate DNS servers (`10.37.114.15 10.37.114.16`)
- `RADAR_URL` — Base URL for Radar API (e.g., `https://radar.orbit.corp.entsec.com`)
- `RADAR_TOKEN` — Bearer token for authenticating with Radar
- `FLUSH_TOKEN` — Auth token for the cache management API

#### proxy.lua — Step-by-Step Routing Logic

File: `repos/orbit-reverse-proxy/src/lua/proxy.lua` (~89 lines)

This Lua script runs on every request to `/product/<name>/...`. Here's what happens:

**Step 1 — Extract product name from URL:**
```lua
local uri = ngx.var.request_uri
local product = uri:sub(10):match("([^/]+)")  -- strips "/product/" (9 chars + 1)
```
From `/product/acme/job/build`, extracts `acme`.

**Step 2 — Canonicalize the name (302 redirect if needed):**
```lua
if product ~= product:lower() or product:find("%%20") then
    -- Redirect to canonical form: lowercase, %20 → underscore
    local canonical = product:lower():gsub("%%20", "_")
    return ngx.redirect("/product/" .. canonical .. rest_of_path, 302)
end
```
This ensures cache keys are always normalized. `/product/Oh La%20La/` redirects to `/product/oh_la_la/`.

**Step 3 — Check Memcached cache:**
```lua
local memcached = require "resty.memcached"
local memc = memcached:new()
memc:set_timeout(1000)  -- 1 second
memc:connect("memcached.service", 11211)
local ip, flags, err = memc:get(product)
```

**Step 4 — Cache miss → Query Radar:**
```lua
if not ip then
    local res = ngx.location.capture("/radar")  -- internal subrequest
    if res.status == 200 then
        local json = cjson.decode(res.body)
        if json.Ip == cjson.null then
            return oops("no_server", 404)  -- product exists but no Jenkins server
        end
        ip = json.Ip
        memc:set(product, ip, 14400)  -- cache for 4 hours
    elseif res.status == 404 then
        return oops("no_product", 404)  -- product not found in Radar
    else
        return oops("radar_error", 500)  -- Radar returned unexpected status
    end
end
```

**Step 5 — Set proxy target:**
```lua
ngx.var.target_ip = ip
-- nginx proxy.conf does: proxy_pass http://$target_ip:8080
```

The `oops()` helper renders an error page:
```lua
local function oops(page, status)
    ngx.log(ngx.ERR, "Error: " .. page)
    ngx.header["Content-Type"] = "text/html"
    ngx.status = status
    local res = ngx.location.capture("/" .. page)  -- internal location
    ngx.print(res.body)
    return ngx.exit(status)
end
```

#### radar.lua — Building the Radar API URL

File: `repos/orbit-reverse-proxy/src/lua/radar.lua` (~19 lines)

```lua
local product = uri:sub(10):match("([^/]+)")
product = product:gsub("_", "%%20")  -- underscores → spaces for Radar API
ngx.var.product = "${RADAR_URL}/api/product/getProductByShortName?shortName=" .. product
```

Important detail: Radar's `getProductByShortName` API expects space-separated names, but URLs use underscores. This script converts back before querying. This was a bug fix (PDSBUIL-413).

#### Cache Management API (Port 9999)

A separate HTTPS server provides cache administration. All endpoints require `Authorization: <FLUSH_TOKEN>`.

| Endpoint | Method | Effect | When Used |
|---|---|---|---|
| `GET /` | — | Health check (returns `{}`) | Monitoring |
| `GET /all` | `flush_all.lua` | Flush entire Memcached cache | Emergency / mass reprovisioning |
| `GET /product/<name>` | `flush_one.lua` | Evict one product entry | Jenkins master reprovisioned (new IP) |

When orbit-provisioner creates or destroys a Jenkins master, it should call the flush endpoint so the proxy picks up the new IP on the next request. (Whether this is automated or manual is an open question — see "Known Gaps" below.)

#### Custom Error Pages

Four branded HTML error pages, all marked as `internal` nginx locations (not directly accessible by users):

| Error | HTTP Code | Trigger | User Sees |
|---|---|---|---|
| `no_product` | 404 | Radar says product doesn't exist | "Product not found" + link to Radar |
| `no_server` | 404 | Product exists but has no Jenkins IP | "Product does not have a Jenkins server" |
| `radar_error` | 500 | Radar API returned unexpected status | "An error has occurred while querying Radar" |
| `memcached_error` | 500 | Memcached connection failed | "An error has occurred while querying Memcached" |

### radar-proxy — Static Path-Based Routing

File: `repos/orbit-delivery/roles/radar-proxy/files/proxy.conf`

Unlike orbit-reverse-proxy (dynamic Lua routing), the radar-proxy is a straightforward nginx reverse proxy with static location blocks.

**Three server blocks:**

**Port 80** — HTTP redirect:
```nginx
server {
    listen 80;
    return 301 https://$host$request_uri;
}
```

**Port 443** — Main entry:
```nginx
location = / {
    # Special: POST to root goes to SSO callback
    set $target http://radar-client.service:80;
    if ($request_method = POST) {
        set $target http://radar-backend.service:8080;
        rewrite ^ /api/membership/ssocallback/ break;
    }
    proxy_pass $target;
    resolver 127.0.0.11 valid=30s;  # Docker DNS
}

location / {
    proxy_pass http://radar-client.service:80/;  # React UI
}

location /api/ {
    proxy_pass http://radar-backend.service:8080;  # ASP.NET Core backend
}

location /provisioner/ {
    proxy_pass http://provisioner.service:8080/;  # orbit-provisioner API
}

location /rabbitmq/ {
    proxy_pass http://rabbitmq.service:15672/;  # RabbitMQ management UI
}
```

**Port 8080** — Legacy API endpoint:
```nginx
server {
    listen 8080 ssl;
    location /v1/api/ {
        rewrite ^/v1/api/(.*)$ /api/$1 break;
        proxy_pass http://radar-backend.service:8080/;
    }
}
```

This port 8080 listener exists because legacy clients (orbit-provisioner, Jenkins controllers) call Radar at the `/v1/api/` path. The rewrite strips `/v1/` and forwards to the backend. All `radar_api_url` variables across environments point to port 8080 (e.g., `https://radar-qa.orbit.corp.entsec.com:8080/v1/`).

**Proxy timeouts:** All set to 300 seconds (5 minutes) — `proxy_connect_timeout`, `proxy_send_timeout`, `proxy_read_timeout`, `send_timeout`. This is generous because some Radar API calls (like bulk operations) can be slow.

### Container Port Exposure

Understanding which ports are published to the host vs. internal-only:

| Container | Internal Port | Published to Host? | Notes |
|---|---|---|---|
| **radar-proxy** | 80, 443, 8080 | Yes (`-p 80:80 -p 443:443 -p 8080:8080`) | Only externally-reachable container on Radar server |
| **orbit-reverse-proxy** | 80, 443, 9999 | Yes (`-p 80:80 -p 443:443 -p 9999:9999`) | Only externally-reachable container on Proxy server |
| **radar-backend** | 8080 | No | Internal only via `orbit_network` |
| **radar-client** | 80 | No | Internal only via `orbit_network` |
| **orbit-provisioner** | 8080 | No | Internal only via `orbit_network` |
| **RabbitMQ** | 5672, 15672 | 5672 only | AMQP published; management UI internal only (via `/rabbitmq/`) |
| **memcached** | 11211 | No | Internal only via `orbit_network` |

This means the attack surface is minimized: only the two nginx proxies are reachable from the network. Every backend service is shielded behind them.

### TLS Configuration

**Certificate deployment:**
- A single TLS certificate (Sectigo-signed, CN: `jenkins.orbit.corp.entsec.com`, SAN covers all 6 hosts) is deployed by the `ssl` Ansible role to `/etc/ssl/certs/` on all hosts
- The same cert/key pair is shared across DEV, QA, and PROD (the SAN covers all hostnames)
- Mounted read-only into nginx containers (`-v "/etc/ssl/certs/:/etc/ssl/certs/:ro"`)

**TLS termination:**
- TLS terminates at the nginx proxy layer (radar-proxy on Radar server, orbit-reverse-proxy on Proxy server)
- All upstream communication (proxy → Jenkins master, proxy → backend containers) is plain HTTP
- This is a common pattern: encrypt in transit on the external network, use HTTP on the trusted internal network/Docker bridge

**No explicit cipher configuration.** nginx defaults are used (TLS 1.0-1.3 with default cipher suite). `server_tokens off` hides the nginx version.

The Dockerfile also generates a self-signed certificate as a fallback for dev/test:
```dockerfile
RUN openssl req -x509 -newkey rsa:2048 -nodes \
    -keyout /etc/ssl/certs/key.pem \
    -out /etc/ssl/certs/bundle.crt \
    -days 36500 \
    -subj "/C=US/ST=Dev/L=Dev/O=Dev/CN=localhost"
```
In production, the real certificate files are volume-mounted over these placeholders.

### K8s Cluster Network Details

The Kubernetes clusters use a hybrid architecture that spans two networks:

**Control plane (vSphere on-prem):**
- vSphere VMs on VLAN3700
- vCenter: `interop-vc01.beaeng.mfeeng.org`, Datacenter: `INTEROP`
- Each master node runs: `kube-apiserver`, `kube-scheduler`, `kube-controller-manager`, `etcd`, `Calico`

**Worker nodes (mix of vSphere + AWS):**
- vSphere workers: same VLAN as masters, CentOS 9 or RHEL 8
- AWS workers: `t4g.xlarge` (ARM) instances in `us-west-2`, 50 GB gp3 EBS
- Workers are labeled by OS type: `nodeType=centos`, `nodeType=rhel`, `nodeType=arm-rh`, `nodeType=arm-al`

**Cross-cloud networking:** The vSphere and AWS nodes communicate via the Calico VXLAN overlay. Calico encapsulates pod-to-pod traffic in UDP packets on ports 8285/8472, creating a virtual flat network across both clouds. The pod CIDR (`10.244.0.0/16`) is the same across all environments.

**Jenkins integration:** Jenkins masters connect to the K8s API server on port 6443 to schedule pypeline pods. The `kubernetes-plugin` on each Jenkins master holds the kubeconfig for its environment's cluster.

### Corporate Proxy and DNS

All build nodes route internet-bound traffic through the corporate HTTP proxy:

```
HTTP_PROXY=http://proxy.ess.gslb.entsec.com:9090
NO_PROXY=.corp.entsec.com,.trellix.com,.beaeng.mfeeng.org,localhost,127.0.0.1
```

Internal services (`.corp.entsec.com`) bypass the proxy. External traffic (npm registry, Docker Hub, Python PyPI, etc.) goes through it.

DNS resolvers: `10.37.114.15` and `10.37.114.16` (corporate DNS). Configured in:
- orbit-reverse-proxy's nginx `resolver` directive (via `DNS_RESOLVER` env var)
- radar-proxy's `resolver 127.0.0.11` (Docker embedded DNS — resolves container names, falls back to host DNS for external names)

### Observability

Both proxy hosts run the GCP Cloud Ops Agent with two logging pipelines:

1. **docker_stdout** — Parses JSON-formatted access logs from nginx containers. Maps nginx fields to GCP `httpRequest` structured logging (method, status, latency, user-agent). Severity: 5xx → WARNING, everything else → INFO.
2. **docker_stderr** — Parses Lua/nginx error logs. Maps nginx error levels to GCP severity (emerg/alert/crit/error/warn/notice/info/debug).

Host-level metrics (CPU, memory, disk, network) are collected at 60-second intervals.

**Notable gap:** There are no dashboards, alerts, or SLIs defined on top of these logs. The data is collected but not actively monitored. If the proxy goes down or starts returning 5xx errors, nobody gets paged — they'd only notice by checking GCP Cloud Logging manually.

### Design Decisions and Trade-offs

**Why path-based routing instead of subdomain routing?**

Alternative: `acme.jenkins.orbit.corp.entsec.com` → Jenkins for team Acme.

Orbit chose path-based (`jenkins.orbit.corp.entsec.com/product/acme/`) because:
- One DNS record covers all products (no wildcard DNS needed)
- One TLS certificate works for everything (no wildcard cert needed)
- Simpler corporate DNS management (one A record, not hundreds)

Trade-off: URL paths are longer, and Jenkins needs to be configured for the path prefix.

**Why Memcached instead of in-memory caching (nginx variables)?**

Alternative: Use nginx's `proxy_cache` or Lua shared memory (`lua_shared_dict`).

Orbit chose Memcached because:
- Survives nginx worker restarts (external process)
- Can be flushed selectively by product name (via the management API)
- Could theoretically be shared across multiple proxy instances (though currently only one proxy per env)

Trade-off: External dependency. If Memcached dies, every request falls through to Radar (works, but slower and adds load to Radar).

**Why two separate proxies (orbit-reverse-proxy + radar-proxy)?**

Alternative: One proxy handling both Jenkins routing and Radar routing.

They're separate because:
- They run on different VMs (Proxy server vs Radar server)
- They have fundamentally different routing logic (dynamic Lua vs static nginx)
- They serve different audiences (Jenkins users vs Radar API consumers)

Trade-off: Two proxies to maintain, two TLS configurations, two sets of error pages.

**Why plain HTTP between proxy and Jenkins masters?**

Alternative: End-to-end TLS (proxy → Jenkins over HTTPS).

Plain HTTP is used because:
- Both the proxy and Jenkins masters are on the same private GCP network
- Adds complexity: every Jenkins master would need its own certificate
- Performance: TLS handshake overhead for every proxied request

Trade-off: Traffic between proxy and Jenkins masters is unencrypted on the internal network. An attacker with access to the GCP VPC could intercept this traffic.

### Source Annotation (T21) — the `orbit_network` bridge and DNS

The `orbit_network` bridge described above is created by a single Ansible task in the `docker` role ([roles/docker/tasks/main.yml](../../repos/orbit-delivery/roles/docker/tasks/main.yml)), run in Play 1 on **every** control-plane VM *before* any container starts:

```yaml
- name: Create the orbit docker network
  docker_network:
    name: orbit_network
    state: present
- name: Gather facts about the specific orbit docker network
  docker_network_info:
    name: orbit_network
  register: orbit_network_info
```

Every container then joins it via `--network orbit_network` in its systemd unit's `docker run`. Because it's a **user-defined bridge** (not the default `bridge`), Docker runs an embedded DNS resolver at `127.0.0.11` that resolves **container names** to their bridge IPs. This is why every config references services by name:

- radar-backend's env-file: `Integrations__ProvisionerMessageQueueHostname=rabbitmq.service`
- provisioner's env-file: `AppSettings__AmqpUrl=amqp://...@rabbitmq.service:5672`
- radar-proxy's `proxy.conf`: `proxy_pass http://radar-backend.service:8080;` with `resolver 127.0.0.11 valid=30s;`

The `.service` suffix is just part of the container's `--name` (`%n` = `radar-backend.service`), not a TLD — the systemd unit name and the Docker DNS name are deliberately the same string, so `systemctl status radar-backend` and the `radar-backend.service` DNS entry line up.

**What breaks without the bridge / DNS:** drop `--network orbit_network` from a unit and that container lands on the default bridge, where name resolution doesn't work — every `rabbitmq.service` / `radar-backend.service` lookup `NXDOMAIN`s and the service can't reach its dependencies. The `resolver 127.0.0.11` line in nginx is equally load-bearing: nginx caches upstream IPs at startup unless told to re-resolve, so without it a restarted backend container (new bridge IP) would be unreachable until the proxy restarts too.

Full three-layer treatment of the Docker/systemd service graph and both proxy images is in [21-infrastructure-as-code](21-infrastructure-as-code.md) (Parts B and D).

### Known Gaps

1. **No cache invalidation automation.** When a Jenkins master is reprovisioned (new IP), someone must manually call the flush API or wait up to 4 hours for the cache TTL to expire. During that window, the proxy routes to the old (dead) IP.

2. **No high availability.** Each environment has exactly one proxy server and one Radar server. If either VM goes down, the entire environment is unreachable.

3. **No rate limiting.** The proxies have no request throttling. A misbehaving script could flood Jenkins or Radar.

4. **No monitoring alerts.** Logs are collected to GCP Cloud Logging but no dashboards, alerts, or SLIs are configured. Outages are discovered by users, not monitoring.

5. **No firewall rules in Ansible.** Host-level firewall management is absent — all security relies on GCP VPC firewall rules, which are managed outside of orbit-delivery.

6. **No circuit breaker on Radar.** If the Radar API goes down, every Memcached cache miss results in a failed proxy request. There's no fallback or stale-cache serving.

7. **Port 9092 on Windows build nodes has no authentication.** Any host on the internal network can send commands to a running Windows build VM. Acceptable because VMs are ephemeral and on a private network, but still a risk.

---

## Quick Reference

### Port Cheat Sheet

| Port | Service | Protocol | Who Connects |
|---|---|---|---|
| **80** | Both proxies | HTTP → HTTPS redirect | Everyone |
| **443** | Both proxies | HTTPS (TLS) | Browsers, API clients |
| **8080** | Jenkins masters + radar-proxy legacy | HTTP / HTTPS | Reverse proxy → Jenkins; legacy clients → Radar |
| **9999** | orbit-reverse-proxy admin | HTTPS + token | Cache flush operations |
| **5672** | RabbitMQ | AMQP | radar-backend, orbit-provisioner |
| **11211** | Memcached | Memcached protocol | orbit-reverse-proxy (internal only) |
| **6443** | K8s API server | HTTPS | Jenkins masters (kubectl), Terraform |
| **50000** | Jenkins masters | TCP (JNLP) | Build node agents connecting back |
| **22** | Build nodes (Linux/Mac) | SSH | Jenkins SSH launcher |
| **9092** | Build nodes (Windows) | HTTP | Pypeline pod bootstrap command |

### DNS Names

| Hostname | Purpose | PROD IP |
|---|---|---|
| `jenkins.orbit.corp.entsec.com` | User-facing Jenkins (via proxy) | `10.17.183.15` |
| `radar.orbit.corp.entsec.com` | Radar UI + API | `10.17.183.16` |
| `proxy.ess.gslb.entsec.com` | Corporate HTTP proxy | N/A |

### Key Files

| File | Purpose |
|---|---|
| `repos/orbit-reverse-proxy/src/lua/proxy.lua` | Core Jenkins routing logic (Lua + Memcached + Radar) |
| `repos/orbit-reverse-proxy/src/lua/radar.lua` | Radar API URL builder for product lookups |
| `repos/orbit-reverse-proxy/src/conf.d/proxy.conf` | nginx server blocks (ports 80, 443, 9999) |
| `repos/orbit-reverse-proxy/src/lua/flush_one.lua` | Cache eviction for single product |
| `repos/orbit-reverse-proxy/src/entrypoint.sh` | Environment variable injection at container start |
| `repos/orbit-delivery/roles/radar-proxy/files/proxy.conf` | Radar proxy routing rules (/, /api/, /provisioner/, /rabbitmq/) |
| `repos/orbit-delivery/roles/docker/tasks/main.yml` | Docker daemon config + orbit_network bridge creation |
| `repos/orbit-delivery/inventory.ini` | All host IPs and group assignments |
| `repos/orbit-delivery/roles/ssl/tasks/main.yml` | TLS certificate deployment |

### Glossary (terms introduced in this ticket)

| Term | Meaning |
|---|---|
| **orbit-reverse-proxy** | OpenResty-based proxy that routes user requests to the correct Jenkins master by product name |
| **radar-proxy** | Plain nginx proxy that splits Radar traffic between frontend (React), backend (API), and management UIs |
| **orbit_network** | Docker bridge network connecting all containers on each Orbit server |
| **Memcached** | In-memory cache storing product-name-to-Jenkins-IP mappings (4-hour TTL) |
| **Path-based routing** | Routing by URL path (`/product/<name>/`) instead of subdomain (`<name>.jenkins...`) |
| **Cache flush API** | Port 9999 endpoints for evicting stale entries from Memcached (token-protected) |
| **Calico** | K8s CNI plugin providing pod networking via VXLAN overlay |
| **Pod CIDR** | The IP range (`10.244.0.0/16`) assigned to K8s pods |
| **VXLAN** | Virtual Extensible LAN — encapsulates L2 frames in UDP to create overlay networks across clouds |
| **envsubst** | GNU tool used at container startup to inject environment variables into config files |

---

*Next: [06 — Radar Backend](06-radar-backend.md) — How Radar tracks every product, build, credential, and server in the Orbit platform.*
