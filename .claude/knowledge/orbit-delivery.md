# Orbit Self-Delivery

How Orbit deploys its own control plane. Repo: `orbit-delivery` (Ansible-based).

## What gets deployed

Orbit's control plane runs as Docker containers on 6 GCP VMs across 3 environments. There is no Kubernetes, no docker-compose — each container is managed by a systemd unit file.

### Host inventory

| Host | IP | Env | Role | Runs |
|------|----|-----|------|------|
| `radar-dev.orbit.corp.entsec.com` | 10.17.182.18 | dev | radar_server | radar-backend, radar-client, orbit-provisioner, RabbitMQ, radar-proxy (nginx) |
| `jenkins-dev.orbit.corp.entsec.com` | 10.17.182.14 | dev | orbit_proxy | orbit-reverse-proxy (OpenResty), memcached |
| `radar-qa.orbit.corp.entsec.com` | 10.17.182.16 | qa | radar_server | (same as dev) |
| `jenkins-qa.orbit.corp.entsec.com` | 10.17.182.15 | qa | orbit_proxy | (same as dev) |
| `radar.orbit.corp.entsec.com` | 10.17.183.16 | prod | radar_server | (same as dev) |
| `jenkins.orbit.corp.entsec.com` | 10.17.183.15 | prod | orbit_proxy | (same as dev) |

GCP projects: dev + qa share `svc-orbit-dev-11`, prod uses `svc-orbit-prod-11`.

## Ansible playbook structure

`playbook.yml` defines 4 plays:

```
Play 1: hosts=all       → roles: system, docker, ssl
Play 2: hosts=radar_servers → roles: agent, provisioner, radar, radar-proxy
Play 3: hosts=orbit_proxies → roles: agent, orbit-proxy
Play 4: hosts=all       → roles: cleanup
```

### Role chain

| # | Role | Target | What it does |
|---|------|--------|-------------|
| 1 | **system** | all | Sets hostname via systemd, copies orbit SSH key to `/home/orbit/.ssh/orbit.key` |
| 2 | **docker** | all | Installs docker-ce + python3-pip + Docker SDK for Python, patches Docker to listen on loopback TCP (`-H tcp://127.0.0.1:2375`), logs into Artifactory Docker registry, creates `orbit_network` bridge network |
| 3 | **ssl** | all | Copies `bundle.crt` and `key.pem` to `/etc/ssl/certs/` |
| 4 | **agent** | radar + proxy | Installs GCP Cloud Ops Agent via `googlecloudplatform.google_cloud_ops_agents` role |
| 5 | **provisioner** | radar | Pulls provisioner + RabbitMQ images, deploys K8s certs (3 per env), copies `ensure-rabbitmq.sh`, starts both services |
| 6 | **radar** | radar | Pulls backend + client images, deploys SAML cert, starts both services, runs DB migration, deploys ops-agent config |
| 7 | **radar-proxy** | radar | Pulls nginx image, deploys nginx.conf + proxy.conf, starts nginx service |
| 8 | **orbit-proxy** | proxy | Pulls orbit-reverse-proxy image, starts it + memcached, deploys ops-agent config |
| 9 | **cleanup** | all | Docker system prune (unused containers + all images including non-dangling) |

## Container architecture

All containers join the `orbit_network` Docker bridge. Service discovery is via Docker DNS — containers reference each other by name (e.g., `rabbitmq.service`, `radar-backend.service`).

### Containers on radar servers

| Container | Image | Ports | Key mounts | Restart policy |
|-----------|-------|-------|------------|----------------|
| **radar-backend** | `orbit-docker-local/orbit/radar-backend:<ver>` | (internal only) | `/etc/saml/certs` (SAML) | always |
| **radar-client** | `orbit-docker-local/orbit/radar-client:<ver>` | (internal only) | none | always |
| **provisioner** | `orbit-docker-local/orbit/orbit-provisioner:<ver>` | (internal only) | SSH key, 3 K8s certs (RO) | always |
| **rabbitmq** | `orbit-dockerhub-remote/rabbitmq:<ver>` | 5672 (AMQP) | none | always |
| **radar-proxy** | `orbit-dockerhub-remote/nginx:<ver>` | 80, 8080, 443 | nginx.conf, conf.d, SSL certs (RO) | always |

### Containers on proxy servers

| Container | Image | Ports | Key mounts | Restart policy |
|-----------|-------|-------|------------|----------------|
| **orbit-reverse-proxy** | `orbit-docker-local/orbit/orbit-reverse-proxy:<ver>` | 80, 443, 9999 | SSL certs (RO) | on-failure (5s delay) |
| **memcached** | `orbit-dockerhub-remote/memcached:<ver>` | (internal only) | none | on-failure |

### Docker logging

All containers use `json-file` driver with `max-size=100m`, `max-file=3`, `mode=non-blocking`.

## radar-proxy routing (nginx)

The nginx reverse proxy on radar servers routes all external traffic:

```
:80  → 301 redirect to HTTPS
:443 →
  POST /           → radar-backend:8080 (SSO callback)
  GET  /           → radar-client:80
  /                → radar-client:80
  /api/            → radar-backend:8080
  /provisioner/    → provisioner.service:8080
  /rabbitmq/       → rabbitmq.service:15672 (management UI)
:8080 (SSL) →
  /v1/api/         → radar-backend:8080 (legacy path rewrite)
```

Worker config: `worker_processes auto`, JSON access logging, 300s proxy timeouts.

## Service dependencies

```
radar-proxy → radar-backend, radar-client, provisioner, rabbitmq
provisioner → rabbitmq (ensure-rabbitmq.sh polls readiness before start)
radar-backend → MSSQL (external, via connection string)
```

`ensure-rabbitmq.sh` polls `docker exec rabbitmq.service rabbitmq-diagnostics check_port_connectivity` in a loop until RabbitMQ is ready, then `exec "$@"` to hand off to the provisioner start command.

## Per-environment version matrix

| Component | Dev | QA | Prod |
|-----------|-----|-----|------|
| radar-backend | 0.0.0.944 | 4.40.0.1 | 4.40.0.1 |
| radar-client | 4.41.0.3 | 4.40.0.3 | 4.40.0.3 |
| orbit-provisioner | 2.1.0.3 | 2.1.0.3 | 2.1.0.3 |
| rabbitmq | 4.1.3-management | 4.1.3-management | 4.1.3-management |
| nginx | stable-alpine3.21 | stable-alpine3.21 | stable-alpine3.21 |
| orbit-reverse-proxy | 1.0.0.65 | 1.0.0.65 | 1.0.0.65 |
| memcached | 1.6.40-alpine | 1.6.40-alpine | 1.6.40-alpine |

Dev runs newer backend/client builds (0.0.0.944 / 4.41.0.3). QA and Prod are version-locked (4.40.0.x).

## Secrets management

Two layers:

1. **Ansible Vault**: Per-env encrypted files at `group_vars/{dev,qa,prod}/secrets.yml`. Decrypted at deploy time using `.ansible-vault-pass`.
2. **Vault password source**: The Jenkins pipeline writes `.ansible-vault-pass` from the `local_admin` credential's password field.

Secrets flow: Jenkins credential → `.ansible-vault-pass` → Ansible Vault decryption → `.env.j2` templates → container environment variables.

## Environment configuration

### radar-backend.env (37 vars)

| Category | Key vars |
|----------|----------|
| Authentication | LDAP bind DN, Okta SSO (entity ID, SSO URL, cookie domain per env) |
| AWS | AV scan batch job ARNs, Secrets Manager config |
| Database | `ConnectionStrings__DefaultConnection` (SQL Server) |
| ECM | API URL for enterprise content management |
| Integrations | CDA endpoint, Jenkins proxy auth, provisioner API URL, RabbitMQ connection |
| Security | `JWT_SECRET`, SAML cert path |
| SMTP | `smtp-relay.gmail.com:587` |

### provisioner.env (30 vars)

| Category | Key vars |
|----------|----------|
| AMQP | `AppSettings__AmqpUrl` = `amqp://...@rabbitmq.service:5672/` |
| Cloud | GCP project/region/zone, service account email |
| Credentials | BMPM, CDA, FastSign, LDAP bind, signing service secret |
| K8s | 3 tokens (default, GKE, EKS) |
| Orbit | Environment name, pypeline Artifactory creds, Radar token + URL |
| SSH | Key path (`/home/orbit/.ssh/orbit.key`), timeout (360s) |

### Per-env SSO

Each environment has a separate Okta integration with unique entity IDs and SSO URLs. SAML certificates are deployed per environment.

## K8s certificates

The provisioner needs 3 K8s cluster certificates per environment:
- `kubernetes.crt` — default cluster
- `kubernetes-gke.crt` — GKE cluster
- `kubernetes-eks.crt` — EKS cluster

These are mounted read-only into the provisioner container.

## DB migration

After deploying radar-backend, Ansible runs a one-off Docker container using the same backend image with the `migrate` command:

```
docker run --rm --network orbit_network
  -e ConnectionStrings__DefaultConnection=<admin_connection_string>
  <backend_image> migrate
```

Uses an admin-level connection string (different from the runtime one) for schema changes.

## Deployment pipeline (Jenkinsfile)

Runs on `ubuntu_with_packer` K8s pod template. Single `ansible-playbook` invocation:

```bash
ansible-playbook playbook.yml \
  -i inventory.ini \
  --private-key=$SSH_KEY \
  --limit '$params.Limit' \
  --vault-password-file .ansible-vault-pass
```

### Parameters

- **Limit**: Target scope — `dev`, `qa`, `prod`, `all`, or combined with server function (e.g., `qa:&radar_servers` to deploy only radar components to QA)

### Credentials used

| Credential | Purpose |
|------------|---------|
| `local_admin` | Ansible Vault password (from credential's password field) |
| `artifactory_trellix_cred` | Docker image pulls during deployment |
| `radar_ssh` | SSH private key for Ansible to connect to hosts |

### Shared vars

- DNS resolvers: `10.37.114.15`, `10.37.114.16`
- Docker registries: `artifactory.trellix.com/orbit-docker-local` (primary), `orbit-dockerhub-remote` (upstream mirror)
- HTTP proxy: disabled for Ansible runs (empty proxy values in `http_proxy_env`)

## No rollback mechanism

There is no built-in rollback. Deploying a previous version requires:
1. Changing version numbers in `group_vars/<env>/*.yml`
2. Re-running the pipeline

The cleanup role prunes all unused images, so the previous version's image is removed after each deploy.

## Key relationships

- **orbit-provisioner** — deployed as a container on radar servers; manages Jenkins master VM lifecycle
- **radar-backend / radar-client** — the Radar web application; deployed as containers on radar servers
- **orbit-reverse-proxy** — deployed on proxy servers; routes Jenkins traffic (separate from radar-proxy)
- **radar-proxy (nginx)** — deployed on radar servers; routes API/UI traffic to backend services
- **RabbitMQ** — message broker for provisioner AMQP communication
- **orbit-jenkins-master-legacy** — NOT deployed by orbit-delivery; masters are separate GCE images
- **orbit-k8s-clusters-terraform** — NOT managed by orbit-delivery; K8s clusters are Terraform-managed

<!-- UNKNOWN: Is there a staging/canary deployment pattern, or is it always full deploy to the env? -->
<!-- UNKNOWN: Who has permission to trigger the orbit-delivery Jenkins job? -->
<!-- UNKNOWN: Are there pre-deploy health checks or smoke tests? -->
