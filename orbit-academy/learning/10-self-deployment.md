# Ticket 10: Self-Deployment — How Orbit Deploys Itself

> **Prerequisites**: [00-foundations](00-foundations.md) (IaC, Ansible, Docker, systemd), [01-orbit-overview](01-orbit-overview.md) (platform components), [05-networking](05-networking.md) (reverse proxy routing)

---

## Layer 1 — The Factory That Maintains Itself

### What Problem Does This Solve?

Orbit is the CI/CD platform that builds and deploys everyone else's software. But Orbit itself is software — it needs to be deployed, updated, and maintained. How does the platform that automates deployments... deploy itself?

### The Analogy: A Fire Station That Also Fights Its Own Fires

A fire station (Orbit) responds to emergencies (builds) across the city. But the fire station itself needs maintenance — the trucks need servicing, the alarms need testing, the building needs repairs. The station uses its own tools (Ansible via a Jenkins pipeline) to maintain itself.

The station has:
- **Two buildings per city** (2 VMs per environment — one for the command center, one for the dispatch desk):
  - **Command center** (radar server) — houses the dispatch system (Radar), the radio (RabbitMQ), the deployment coordinator (orbit-provisioner), and the status board (radar-client)
  - **Dispatch desk** (proxy server) — the front door where people come in (reverse proxy) and the address book cache (memcached)
- **Three cities** (dev, QA, prod) — each with their own buildings, independent from each other
- **No automatic sprinkler system** — if something breaks, a human must manually fix it. There's no self-healing.

### The Key Design Decisions

**Why no Kubernetes?** Orbit runs Kubernetes clusters for builds, but its own control plane uses plain Docker containers managed by systemd. This is intentional — it keeps the control plane simple and avoids a dependency loop (you can't use K8s to manage the thing that manages K8s).

**Why no rollback?** There's no automated rollback mechanism. Deploying a previous version requires changing version numbers and re-running the pipeline. The cleanup step prunes old Docker images, so the previous version isn't even cached locally.

**Why forward-only?** The Orbit team deploys infrequently and tests in dev/QA first. If a bad version reaches prod, the fix is "deploy the next fixed version," not "roll back."

---

## Layer 2 — Architecture and Flows

### The Infrastructure Map

```
                    DEV                         QA                         PROD
            ┌────────────────┐         ┌────────────────┐         ┌────────────────┐
            │ GCP Project:   │         │ GCP Project:   │         │ GCP Project:   │
            │ svc-orbit-dev  │         │ svc-orbit-dev  │         │ svc-orbit-prod │
            │                │         │                │         │                │
            │ ┌────────────┐ │         │ ┌────────────┐ │         │ ┌────────────┐ │
            │ │radar-dev   │ │         │ │radar-qa    │ │         │ │radar       │ │
            │ │.orbit.corp │ │         │ │.orbit.corp │ │         │ │.orbit.corp │ │
            │ │10.17.182.18│ │         │ │10.17.182.16│ │         │ │10.17.183.16│ │
            │ │            │ │         │ │            │ │         │ │            │ │
            │ │ radar-     │ │         │ │ (same      │ │         │ │ (same      │ │
            │ │  backend   │ │         │ │  stack)    │ │         │ │  stack)    │ │
            │ │ radar-     │ │         │ │            │ │         │ │            │ │
            │ │  client    │ │         │ │            │ │         │ │            │ │
            │ │ provisioner│ │         │ │            │ │         │ │            │ │
            │ │ rabbitmq   │ │         │ │            │ │         │ │            │ │
            │ │ radar-proxy│ │         │ │            │ │         │ │            │ │
            │ └────────────┘ │         │ └────────────┘ │         │ └────────────┘ │
            │                │         │                │         │                │
            │ ┌────────────┐ │         │ ┌────────────┐ │         │ ┌────────────┐ │
            │ │jenkins-dev │ │         │ │jenkins-qa  │ │         │ │jenkins     │ │
            │ │.orbit.corp │ │         │ │.orbit.corp │ │         │ │.orbit.corp │ │
            │ │10.17.182.14│ │         │ │10.17.182.15│ │         │ │10.17.183.15│ │
            │ │            │ │         │ │            │ │         │ │            │ │
            │ │ reverse-   │ │         │ │ (same      │ │         │ │ (same      │ │
            │ │  proxy     │ │         │ │  stack)    │ │         │ │  stack)    │ │
            │ │ memcached  │ │         │ │            │ │         │ │            │ │
            │ └────────────┘ │         │ └────────────┘ │         │ └────────────┘ │
            └────────────────┘         └────────────────┘         └────────────────┘
```

### What Runs Where

**Radar servers** (3 VMs — one per environment):

| Container | Image Source | Purpose |
|---|---|---|
| **radar-backend** | `orbit-docker-local/orbit/radar-backend` | ASP.NET Core API (C#) — the brain |
| **radar-client** | `orbit-docker-local/orbit/radar-client` | React UI — the dashboard |
| **orbit-provisioner** | `orbit-docker-local/orbit/orbit-provisioner` | Jenkins VM lifecycle manager |
| **rabbitmq** | `orbit-dockerhub-remote/rabbitmq` | AMQP message broker |
| **radar-proxy** | `orbit-dockerhub-remote/nginx` | Reverse proxy routing API/UI traffic |

**Proxy servers** (3 VMs — one per environment):

| Container | Image Source | Purpose |
|---|---|---|
| **orbit-reverse-proxy** | `orbit-docker-local/orbit/orbit-reverse-proxy` | OpenResty — routes traffic to correct Jenkins master |
| **memcached** | `orbit-dockerhub-remote/memcached` | Caches product-to-Jenkins routing |

### The Deployment Pipeline

Orbit deploys itself using... Orbit. A Jenkins pipeline runs Ansible:

```mermaid
sequenceDiagram
    participant Dev as Developer
    participant JK as Jenkins (Orbit's own)
    participant AJ as Ansible (on K8s pod)
    participant VM as Target VM (GCP)
    participant DR as Docker Registry
    
    Dev->>JK: Trigger orbit-delivery pipeline
    Note over Dev,JK: Parameters: Limit=qa, or prod, or all
    
    JK->>JK: Write .ansible-vault-pass from credential
    JK->>AJ: ansible-playbook playbook.yml --limit $Limit
    
    Note over AJ: Play 1: ALL hosts
    AJ->>VM: system role: set hostname
    AJ->>VM: docker role: install Docker, create orbit_network
    AJ->>VM: ssl role: copy TLS certificates
    
    Note over AJ: Play 2: RADAR servers only
    AJ->>VM: agent role: install GCP Ops Agent
    AJ->>DR: Pull new container images
    AJ->>VM: provisioner role: deploy provisioner + RabbitMQ
    AJ->>VM: radar role: deploy backend + client
    AJ->>VM: Run DB migration container
    AJ->>VM: radar-proxy role: deploy nginx
    
    Note over AJ: Play 3: PROXY servers only
    AJ->>VM: agent role: install GCP Ops Agent
    AJ->>DR: Pull new container images
    AJ->>VM: orbit-proxy role: deploy reverse-proxy + memcached
    
    Note over AJ: Play 4: ALL hosts
    AJ->>VM: cleanup role: docker system prune
```

### How Traffic Routes After Deployment

```
User browser
    │
    ▼
radar.orbit.corp.entsec.com:443
    │
    ▼
radar-proxy (nginx on radar server)
    │
    ├── POST /         → radar-backend:8080  (SSO callback)
    ├── GET /          → radar-client:80     (React UI)
    ├── /api/          → radar-backend:8080  (REST API)
    ├── /provisioner/  → provisioner:8080    (provisioner API)
    └── /rabbitmq/     → rabbitmq:15672      (management UI)
```

---

## Layer 3 — Deep Implementation Details

### Ansible Playbook Structure

`playbook.yml` defines 4 plays in sequence:

```
Play 1: hosts=all           → roles: system, docker, ssl
Play 2: hosts=radar_servers → roles: agent, provisioner, radar, radar-proxy
Play 3: hosts=orbit_proxies → roles: agent, orbit-proxy
Play 4: hosts=all           → roles: cleanup
```

### The 9 Ansible Roles in Detail

#### Role 1: `system` (all hosts)
- Sets hostname via systemd (`hostnamectl`)
- Copies Orbit SSH key to `/home/orbit/.ssh/orbit.key`

#### Role 2: `docker` (all hosts)
- Installs `docker-ce` + `python3-pip` + Docker SDK for Python
- Patches Docker daemon to listen on loopback TCP: `-H tcp://127.0.0.1:2375`
- Logs into Artifactory Docker registry (pulls require auth)
- Creates `orbit_network` bridge network (container-to-container communication)

#### Role 3: `ssl` (all hosts)
- Copies `bundle.crt` and `key.pem` to `/etc/ssl/certs/`
- Used by nginx containers for HTTPS termination

#### Role 4: `agent` (radar + proxy servers)
- Installs GCP Cloud Ops Agent via the `googlecloudplatform.google_cloud_ops_agents` Ansible Galaxy role
- Configures log parsing pipelines (see Observability section below)

#### Role 5: `provisioner` (radar servers only)
- Pulls orbit-provisioner + RabbitMQ images from Artifactory Docker registry
- Deploys 3 K8s certificates per environment (default, GKE, EKS) — mounted read-only into the provisioner container
- Copies `ensure-rabbitmq.sh` — a startup script that polls RabbitMQ readiness before launching the provisioner
- Starts both containers with `restart: always` policy

#### Role 6: `radar` (radar servers only)
- Pulls radar-backend + radar-client images
- Deploys SAML certificate for SSO authentication
- Starts both containers
- **Runs DB migration**: a one-off Docker container using the backend image with the `migrate` command and an admin-level connection string
- Deploys Ops Agent pipeline configuration for structured log parsing

#### Role 7: `radar-proxy` (radar servers only)
- Pulls nginx image
- Deploys `nginx.conf` + `proxy.conf` with routing rules (see traffic routing above)
- Starts nginx container

#### Role 8: `orbit-proxy` (proxy servers only)
- Pulls orbit-reverse-proxy image (OpenResty = nginx + Lua)
- Starts reverse-proxy (port 80, 443, 9999) + memcached containers
- Deploys Ops Agent configuration

#### Role 9: `cleanup` (all hosts)
- `docker system prune` — removes unused containers AND all images (including non-dangling)
- This means **the previous version's image is deleted** — no easy rollback

### Container Details

All containers join the `orbit_network` Docker bridge. Service discovery uses Docker DNS — containers reference each other by name (e.g., `rabbitmq.service`, `radar-backend.service`).

**Container logging:** All containers use the `json-file` driver with `max-size=100m`, `max-file=3`, `mode=non-blocking`.

**Restart policies:**
| Container | Restart Policy |
|---|---|
| radar-backend, radar-client, provisioner, rabbitmq, radar-proxy | `always` |
| orbit-reverse-proxy | `on-failure` (5s delay) |
| memcached | `on-failure` |

### Service Dependencies and Startup Order

```
ensure-rabbitmq.sh
    │
    ├── Polls: docker exec rabbitmq.service rabbitmq-diagnostics check_port_connectivity
    ├── Loop until ready
    └── exec "$@" → starts orbit-provisioner

radar-proxy
    ├── Depends on: radar-backend, radar-client, provisioner, rabbitmq
    └── Routes traffic to all upstream services

radar-backend
    └── Depends on: MSSQL (external, via connection string in env)
```

**There is no orchestration tool** (no docker-compose, no K8s). Each container is managed by a systemd unit file. The only dependency management is `ensure-rabbitmq.sh`, which blocks the provisioner until RabbitMQ is ready.

### Database Migration

After deploying radar-backend, Ansible runs a one-off EF Core migration:

```bash
docker run --rm --network orbit_network \
  -e ConnectionStrings__DefaultConnection=<admin_connection_string> \
  <backend_image> migrate
```

**Why a separate admin connection string?** Schema changes (CREATE TABLE, ALTER COLUMN) require elevated DB permissions that the runtime connection string intentionally lacks. The migration container uses the admin connection, applies changes, and is immediately removed (`--rm`).

### Secrets Management — Two Layers

**Layer 1: Ansible Vault**
Per-environment encrypted files at `group_vars/{dev,qa,prod}/secrets.yml`. Decrypted at deploy time using `.ansible-vault-pass`.

**Layer 2: Jenkins credential → Ansible Vault password**
The Jenkins pipeline writes `.ansible-vault-pass` from the `local_admin` credential's password field. This is the master secret that unlocks all other secrets.

**Complete secrets flow:**
```
Jenkins credential (local_admin)
    → .ansible-vault-pass file
    → Ansible Vault decryption
    → .env.j2 Jinja2 templates
    → Container environment variables
```

**Credentials used by the deployment pipeline:**

| Credential | Purpose |
|---|---|
| `local_admin` | Ansible Vault decryption password |
| `artifactory_trellix_cred` | Docker image pulls during deployment |
| `radar_ssh` | SSH private key for Ansible to connect to target VMs |

### Per-Environment Version Matrix

| Component | Dev | QA | Prod |
|---|---|---|---|
| radar-backend | 0.0.0.944 | 4.40.0.1 | 4.40.0.1 |
| radar-client | 4.41.0.3 | 4.40.0.3 | 4.40.0.3 |
| orbit-provisioner | 2.1.0.3 | 2.1.0.3 | 2.1.0.3 |
| rabbitmq | 4.1.3-management | 4.1.3-management | 4.1.3-management |
| nginx | stable-alpine3.21 | stable-alpine3.21 | stable-alpine3.21 |
| orbit-reverse-proxy | 1.0.0.65 | 1.0.0.65 | 1.0.0.65 |
| memcached | 1.6.40-alpine | 1.6.40-alpine | 1.6.40-alpine |

**Notice:** Dev runs a newer backend (0.0.0.944) and client (4.41.0.3) than QA/Prod (4.40.0.x). This is the canary — new versions land in Dev first, then promote to QA/Prod after validation.

### Environment-Specific Configuration

#### radar-backend.env (37 environment variables)

| Category | Key Variables |
|---|---|
| Authentication | LDAP bind DN, Okta SSO (entity ID, SSO URL, cookie domain — different per env) |
| AWS | AV scan batch job ARNs, Secrets Manager config |
| Database | `ConnectionStrings__DefaultConnection` (SQL Server) |
| ECM | API URL for enterprise content management |
| Integrations | CDA endpoint, Jenkins proxy auth, provisioner API URL, RabbitMQ connection |
| Security | `JWT_SECRET`, SAML cert path |
| SMTP | `smtp-relay.gmail.com:587` |

#### provisioner.env (30 environment variables)

| Category | Key Variables |
|---|---|
| AMQP | `AppSettings__AmqpUrl` = `amqp://...@rabbitmq.service:5672/` |
| Cloud | GCP project/region/zone, service account email |
| Credentials | BMPM, CDA, FastSign, LDAP bind, signing service secret |
| K8s | 3 tokens (default, GKE, EKS) |
| Orbit | Environment name, pypeline Artifactory creds, Radar token + URL |
| SSH | Key path (`/home/orbit/.ssh/orbit.key`), timeout (360s) |

Each environment has a separate Okta integration with unique entity IDs and SSO URLs. SAML certificates are deployed per environment.

### Observability — An Honest Assessment

Orbit's monitoring is **thin**. Here's what exists and what doesn't:

#### What's Working

| Layer | Tool | Coverage |
|---|---|---|
| **Structured logging** | Serilog (radar-backend) | Good — JSON structured logs with severity mapping |
| **Log collection** | GCP Cloud Ops Agent | All 6 VMs — 9 log pipelines (6 radar, 2 proxy, 1 Jenkins) |
| **Host metrics** | GCP Ops Agent | CPU, memory, disk, network at 60s intervals |
| **NPS telemetry** | Splunk | NPS job execution tracking (separate from control plane) |
| **Build notifications** | GChat + email | Build pass/fail (not infrastructure monitoring) |
| **APM (partial)** | AppDynamics | Windows build nodes + Jenkins masters (managed externally) |

#### What's Missing

| Gap | Impact | Risk |
|---|---|---|
| **No dashboards** | No one can see system health at a glance | Problems discovered by user complaints, not monitoring |
| **No alerting** | No PagerDuty, no OpsGenie, no GCP alerting policies | Outages go undetected until users report them |
| **No distributed tracing** | Can't trace a request across Radar → provisioner → NPS → build node | Debugging cross-service failures is manual log correlation |
| **Jenkins plugins installed but unconfigured** | 5 monitoring plugins (Prometheus, InfluxDB, Graphite, Logstash, monitoring) installed but none connected to backends | Wasted potential — the data endpoints exist but nothing scrapes them |
| **No health checks (continuous)** | Only `ensure-rabbitmq.sh` at startup | No liveness/readiness probes after initial startup |
| **No uptime monitoring** | No synthetic checks from external probes | Can't distinguish "Radar is down" from "my network is down" |
| **No SLOs** | No defined targets for Radar API availability or Jenkins master uptime | No way to measure if the platform is meeting expectations |

#### The Jenkins Prometheus Endpoint — Wasted Opportunity

Every Jenkins master has the Prometheus plugin installed, which exposes a `/prometheus` endpoint with JVM metrics, build metrics, and queue metrics. But **no Prometheus server is configured to scrape it**. This is the lowest-hanging observability fruit — connecting a scraper would immediately provide per-instance monitoring.

### What's NOT Managed by orbit-delivery

| System | Managed By | Notes |
|---|---|---|
| Jenkins master VMs | orbit-provisioner + Packer golden images | Separate lifecycle — see [02-jenkins-multi-tenancy](02-jenkins-multi-tenancy.md) |
| K8s clusters | Terraform (orbit-k8s-clusters-terraform) | See [11-kubernetes](11-kubernetes.md) |
| Build node VMs/containers | NPS at runtime | Ephemeral — created and destroyed per build |
| MSSQL database | External (Azure SQL or managed instance) | Connection string injected via env vars |
| GCP projects themselves | Platform team / Terraform (elsewhere) | orbit-delivery assumes the projects exist |

### Design Trade-Offs

| Decision | Benefit | Cost |
|---|---|---|
| systemd + Docker (not K8s) | Simple, no dependency loop | No auto-restart on OOM, no rolling updates, no health checks |
| Forward-only deployment | Simple pipeline, no version matrix complexity | Bad version → manual intervention |
| Image prune after deploy | Clean disk, no stale images | Can't quickly roll back to previous version |
| Per-env separate VMs | Full isolation, independent version pinning | 6 VMs to manage instead of 2 |
| Ansible (not Terraform) | Idempotent config management, good for "configure existing VMs" | Slower than container orchestration, no drift detection |
| MSSQL external | No DB management burden | Network dependency, connection string rotation is manual |

---

## Layer 4 — Source Code Annotations (T21)

Layer 3 describes the deployment mechanics; this layer shows the **actual code** behind the three most-referenced-but-never-shown pieces: the systemd-as-orchestrator unit, the docker-daemon patch, and the RabbitMQ readiness gate. Full three-layer treatment of every role, the secrets chain, and the two proxies lives in [21-infrastructure-as-code](21-infrastructure-as-code.md); this is the pointer + the essentials.

### The systemd unit *is* the orchestration (there is no compose)

Every container is a systemd service whose `ExecStart` is a `docker run`. `radar-backend.service.j2` in full ([roles/radar/files/radar-backend.service.j2](../../repos/orbit-delivery/roles/radar/files/radar-backend.service.j2)):

```ini
[Unit]
Description=Radar backend
Requires=docker.service                 # ordering guarantee (not readiness)
[Service]
Restart=always                          # app tier: relaunch on crash, forever
StandardOutput=null                     # logs → Docker json-file driver, not the journal
StandardError=null
ExecStartPre=-/usr/bin/docker stop %n   # %n = "radar-backend.service"; '-' ignores "no such container"
ExecStartPre=-/usr/bin/docker rm %n
ExecStart=/usr/bin/docker run --rm --name %n \
    --network orbit_network \           # DNS name resolution for rabbitmq.service etc.
    -v "/etc/saml/certs:/app/Saml" \    # SAML SSO cert
    --env-file /etc/systemd/system/radar-backend.env \   # 37 vars incl. vaulted secrets
    --log-driver json-file --log-opt max-size=100m --log-opt max-file=3 \  # 300 MB cap/container
    --log-opt mode=non-blocking \
    -e "NO_PROXY={{ no_proxy }}" \
    {{ docker_local_repository }}/radar/backend:{{ backend_version }}
[Install]
WantedBy=default.target
```

**App vs proxy restart policy differs on purpose:** app/data units (`radar-*`, `provisioner`, `rabbitmq`) use `Restart=always`; the nginx/openresty/memcached units use `Restart=on-failure` + `RestartSec=5s` + `StartLimitIntervalSec=60s` so a proxy that can't bind its port fails loudly instead of thrashing.

### The docker-daemon loopback-TCP patch (why containers can manage containers)

The `docker` role rewrites dockerd's `ExecStart` to add a loopback TCP socket ([roles/docker/tasks/main.yml](../../repos/orbit-delivery/roles/docker/tasks/main.yml)):

```yaml
- name: Ensure Docker configuration is patched to listen on a loopback TCP socket
  ini_file:
    path: /lib/systemd/system/docker.service
    section: Service
    option: ExecStart
    value: /usr/bin/dockerd -H fd:// -H tcp://127.0.0.1:2375 --containerd=/run/containerd/containerd.sock
```

Bound to `127.0.0.1` only — lets on-host containers drive the Docker API without exposing it to the network. Binding `0.0.0.0:2375` here would be a root-equivalent RCE.

### The only application-level readiness gate: `ensure-rabbitmq.sh`

`Requires=rabbitmq.service` gives ordering but systemd calls RabbitMQ "started" the instant the container runs — not when the broker accepts connections. The provisioner unit therefore wraps `docker run` in a poll loop ([roles/provisioner/files/ensure-rabbitmq.sh](../../repos/orbit-delivery/roles/provisioner/files/ensure-rabbitmq.sh)):

```bash
while ! docker exec rabbitmq.service rabbitmq-diagnostics check_port_connectivity > /dev/null 2>&1; do
    echo "RabbitMQ is down. Waiting..." ; sleep 2
done
exec "$@"                                # only now start the provisioner container
```

This is the control plane's substitute for a compose `depends_on: condition: service_healthy`.

### Secrets are AES-256 blobs in git, decrypted only in memory

`group_vars/<env>/*_secrets.yml` are Ansible Vault files — [group_vars/prod/radar_secrets.yml](../../repos/orbit-delivery/group_vars/prod/radar_secrets.yml) is literally `$ANSIBLE_VAULT;1.1;AES256` + ciphertext. The full plaintext→container trace for one variable (`jwt_secret`) is in [21-infrastructure-as-code](21-infrastructure-as-code.md) Part C. The master key is the Jenkins `local_admin` credential, written to `.ansible-vault-pass` and `rm`'d at the end of the run. **Footgun:** `group_vars/qa/provisioner_secrets.yaml` uses `.yaml` while its siblings use `.yml` — a mismatched extension is a real way to silently *not* load a secrets file.

---

## Cross-References

- **Full annotated code (all roles, secrets chain, both proxies, Terraform)**: [21-infrastructure-as-code](21-infrastructure-as-code.md)
- **What radar-backend does**: [06-radar-backend](06-radar-backend.md)
- **How the reverse proxy routes traffic**: [05-networking](05-networking.md)
- **How orbit-provisioner works**: [03-build-node-provisioning](03-build-node-provisioning.md)
- **Where deployment credentials come from**: [09-credentials-security](09-credentials-security.md)
- **How Jenkins masters are provisioned (not by orbit-delivery)**: [02-jenkins-multi-tenancy](02-jenkins-multi-tenancy.md)
- **The K8s clusters that orbit-delivery doesn't manage**: [11-kubernetes](11-kubernetes.md) (next)
