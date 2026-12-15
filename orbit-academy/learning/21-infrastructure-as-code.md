# Ticket 21: Infrastructure as Code — Delivery, Proxy, Terraform

> **Scope**: `orbit-delivery` (Ansible control-plane deployment), `orbit-reverse-proxy` (OpenResty per-product router), `orbit-k8s-clusters-terraform` (build-node K8s clusters).
>
> This is a **Depth-Standard** ticket (T15/T19/T20/T21/T22): every mechanism is shown at three layers — **Basic** (what it does), **Intermediate** (the actual code, annotated), **Advanced** (why it's built this way, edge cases, failure modes). Companion conceptual coverage lives in [[10-self-deployment]] (control plane), [[05-networking]] (traffic flow), and [[11-kubernetes]] (K8s topology). This file is the code-grounded reference.

---

## Two corrections to the ticket's assumptions

The T21 ticket brief assumed a stack that does not match the source. Both are worth stating up front because they change the mental model:

1. **There is no Docker Compose.** The ticket asked for "Docker Compose service definitions (`services:` YAML)." The control plane has none. Every container is launched by a **systemd unit that shells out to `docker run`** (`.service.j2` templates). systemd *is* the orchestrator — restart policy, dependency ordering (`Requires=`), and boot enablement all come from unit files, not from compose. This is documented fully in Part A/B.

2. **The Terraform is not GKE.** The ticket asked for a `google_container_cluster` (GKE managed) resource with node pools, `workload_identity_config`, and a `backend "gcs"`. The actual `orbit-k8s-clusters-terraform` provisions a **self-managed kubeadm cluster** on **VMware vSphere VMs** (CentOS + RHEL control plane and workers) plus **AWS EC2 ARM instances** (`aws_instance`, t4g), then bootstraps Kubernetes with **kubeadm + Calico** via Ansible. Terraform state is **committed to the git repo** (`terraform.tfstate` in each env folder) — there is no remote GCS backend. This is documented fully in Part E.

Neither the GCE-VM Jenkins-master path (that's [[19-provisioning-deepdive]] / orbit-provisioner) nor GKE is involved here. The build-node clusters are hand-rolled kubeadm on hybrid vSphere/AWS iron.

---

## The three repos at a glance

| Repo | Language | What it deploys | Where it runs | Trigger |
|---|---|---|---|---|
| `orbit-delivery` | Ansible + Jinja2 | Radar backend/client, provisioner, RabbitMQ, both nginx proxies, memcached — as systemd+docker units | 6 control-plane VMs (2 per env) | `orbit-delivery/continuous-delivery` Jenkins job |
| `orbit-reverse-proxy` | OpenResty (nginx+Lua) + Dockerfile | The per-product Jenkins router image | Baked to Artifactory; run on the 3 Jenkins/proxy hosts by orbit-delivery's `orbit-proxy` role | `orbit-reverse-proxy` Jenkins job |
| `orbit-k8s-clusters-terraform` | Terraform (HCL) + Ansible | The K8s build-node clusters (control plane + workers) | vSphere + AWS | **Manual** — `create-cluster.sh` run by an operator |

---

# Part A — The Ansible Deployment Engine (`orbit-delivery`)

## A.1 Basic — what it does

`orbit-delivery` is the Ansible project that installs and upgrades the **Orbit control plane**: the Radar web app, the provisioner, the message bus, and the two reverse proxies. Given a target environment (`dev`/`qa`/`prod`) it SSHes into that env's two VMs, pulls the right Docker image versions, writes systemd unit + env files, and (re)starts the services. It is run from a Jenkins job, not from a laptop.

The inventory is tiny — **6 hosts, 2 per environment** ([inventory.ini](../../repos/orbit-delivery/inventory.ini)):

```ini
[dev]
radar-dev.orbit.corp.entsec.com   ansible_host=10.17.182.18 ansible_user=orbit
jenkins-dev.orbit.corp.entsec.com ansible_host=10.17.182.14 ansible_user=orbit
[qa]
radar-qa.orbit.corp.entsec.com    ansible_host=10.17.182.16 ansible_user=orbit
jenkins-qa.orbit.corp.entsec.com  ansible_host=10.17.182.15 ansible_user=orbit
[prod]
radar.orbit.corp.entsec.com       ansible_host=10.17.183.16 ansible_user=orbit
jenkins.orbit.corp.entsec.com     ansible_host=10.17.183.15 ansible_user=orbit

# Function groups — the "radar" host runs the app; the "jenkins" host runs the router.
[orbit_proxies]
jenkins-dev.orbit.corp.entsec.com
jenkins-qa.orbit.corp.entsec.com
jenkins.orbit.corp.entsec.com
[radar_servers]
radar-dev.orbit.corp.entsec.com
radar-qa.orbit.corp.entsec.com
radar.orbit.corp.entsec.com
```

Each environment thus has exactly **two roles of machine**: a `radar_server` (Radar + provisioner + RabbitMQ + radar-proxy) and an `orbit_proxy` (the OpenResty Jenkins router + memcached). The Jenkins **master** VMs themselves are provisioned separately (orbit-provisioner, [[19-provisioning-deepdive]]) — this repo only touches the two per-env control-plane VMs.

## A.2 Intermediate — the code

### A.2.1 The playbook: four plays, layered by host group

[playbook.yml](../../repos/orbit-delivery/playbook.yml) in full:

```yaml
- hosts: all                       # Play 1 — every control-plane VM
  become: true                     # run as root (orbit user has passwordless sudo)
  roles:
    - system                       # hostname + ssh key
    - docker                       # docker engine + orbit_network bridge
    - ssl                          # TLS cert bundle to /etc/ssl/certs
  environment: "{{ http_proxy_env }}"   # NO_PROXY set, HTTP(S)_PROXY blanked (see A.3)

- hosts: radar_servers             # Play 2 — the Radar app hosts only
  become: true
  roles:
    - agent                        # GCP Ops Agent (logging)
    - provisioner                  # orbit-provisioner + RabbitMQ
    - radar                        # radar-backend + radar-client + DB migration
    - radar-proxy                  # nginx in front of the above
  environment: "{{ http_proxy_env }}"

- hosts: orbit_proxies             # Play 3 — the Jenkins router hosts only
  become: true
  roles:
    - agent
    - orbit-proxy                  # OpenResty router + memcached
  environment: "{{http_proxy_env}}"

- hosts: all                       # Play 4 — housekeeping everywhere
  become: true
  roles:
    - cleanup                      # docker prune
```

| Play | Host group | Why this order |
|---|---|---|
| 1 | `all` | Foundation: the host must have a hostname, a Docker engine with the `orbit_network` bridge, and TLS certs **before** any container can start. |
| 2 | `radar_servers` | The app tier. Order inside the play matters: `provisioner` brings up RabbitMQ, `radar` needs the DB migrated, `radar-proxy` fronts services that must already exist. |
| 3 | `orbit_proxies` | The router tier, deployed independently of the app tier. |
| 4 | `all` | Prune old images last, so a failed deploy still has the previous image around to fall back to (until this runs). |

### A.2.2 The Jenkins driver — how a deploy actually starts

[Jenkinsfile](../../repos/orbit-delivery/Jenkinsfile) — the `Limit` parameter is passed straight to `ansible-playbook --limit`, so an operator can target `dev`, `prod:&radar_servers`, `all`, etc. The two critical steps:

```groovy
stage('Prebuild') {
    steps {
        script {
            def scmVars = checkout scm
            currentBuild.description = "Deploying to ${params.Limit} from ${scmVars.GIT_COMMIT}."
            // The Jenkins credential 'local_admin' password becomes the Ansible Vault password.
            writeFile(file: '.ansible-vault-pass', text: env.LOCAL_CRED_PSW)
        }
        container('build-container') {
            sh 'ansible-galaxy install --force -r requirements.yml'  // community.docker + gcp ops agent role
        }
    }
}
stage('Delivery') {
    steps {
        container('build-container') {
            withCredentials([
                usernamePassword(credentialsId: 'artifactory_trellix_cred',
                    passwordVariable: 'ARTIFACTORY_PASSWORD', usernameVariable: 'ARTIFACTORY_USERNAME'),
                sshUserPrivateKey(credentialsId: 'radar_ssh', keyFileVariable: 'SSH_KEY'),
            ]) {
                sh """
                    export ANSIBLE_HOST_KEY_CHECKING=False;
                    ansible-playbook playbook.yml -i inventory.ini --private-key=\$SSH_KEY \\
                        --limit '$params.Limit' \\
                        --vault-password-file .ansible-vault-pass;
                    rm -f .ansible-vault-pass;
                """
            }
        }
    }
}
```

Three credentials feed the deploy, each with a distinct job (see [[09-credentials-security]]):

| Credential | Role in the deploy |
|---|---|
| `local_admin` (password) | The **Ansible Vault password** — the master key that decrypts every `*_secrets.yml`. Written to `.ansible-vault-pass`, deleted at the end. |
| `artifactory_trellix_cred` | Exposed as `ARTIFACTORY_USERNAME`/`PASSWORD` env vars; the `docker` role's `docker_login` and every `docker_image: source: pull` uses them. |
| `radar_ssh` | The SSH private key Ansible uses to reach the 6 VMs as the `orbit` user. |

### A.2.3 The systemd + `docker run` pattern (this is the "orchestrator")

There is **no compose file**. Every container is a systemd service whose `ExecStart` is a `docker run`. The `radar` role ([roles/radar/tasks/main.yml](../../repos/orbit-delivery/roles/radar/tasks/main.yml)) is the archetype — pull image, template env-file, template unit-file, start:

```yaml
- name: Pull the radar backend image
  docker_image:
    name: "{{ docker_local_repository }}/radar/backend:{{ backend_version }}"
    source: pull
  notify: Restart radar-backend          # handler fires only if the image changed

- name: Copy radar backend environment definition
  template:
    src: files/radar-backend.env.j2
    dest: /etc/systemd/system/radar-backend.env
    mode: 0600                            # secrets inside — root-only
  notify: Restart radar-backend

- name: Copy radar backend service definition
  template:
    src: files/radar-backend.service.j2
    dest: /etc/systemd/system/radar-backend.service
    mode: 0644
  notify: Restart radar-backend

- name: Radar backend service is started
  systemd:
    name: radar-backend
    daemon_reload: yes                    # pick up unit-file changes
    enabled: yes                          # start on boot
    state: started
```

The rendered unit — [radar-backend.service.j2](../../repos/orbit-delivery/roles/radar/files/radar-backend.service.j2) — annotated line by line:

```ini
[Unit]
Description=Radar backend
Requires=docker.service                   # will not start unless dockerd is up

[Service]
Restart=always                            # crash → systemd relaunches, forever
StandardOutput=null                       # container logs go to Docker's json-file driver,
StandardError=null                        #   NOT to the systemd journal (avoids double-logging)
ExecStartPre=-/usr/bin/docker stop %n     # %n = unit name "radar-backend.service".
ExecStartPre=-/usr/bin/docker rm %n       #   Leading '-' = ignore failure (no stale container yet)
ExecStart=/usr/bin/docker run --rm --name %n \
    --network orbit_network \             # join the shared bridge → DNS name "radar-backend.service"
    -v "/etc/saml/certs:/app/Saml" \      # SAML SSO signing cert mounted into the app
    --env-file /etc/systemd/system/radar-backend.env \   # 37 vars, incl. secrets (see A.2.4)
    --label app=radar-backend \           # log-tagging + docker prune filters
    --log-driver json-file \
    --log-opt max-size=100m \             # rotate at 100 MB ...
    --log-opt max-file=3 \                #   ... keep 3 → 300 MB max per container
    --log-opt mode=non-blocking \         # never block the app on a slow log write
    --log-opt max-buffer-size=4m \
    --log-opt labels=app \
    -e "NO_PROXY={{ no_proxy }}" \        # so backend→internal calls skip the corp proxy
    {{ docker_local_repository }}/radar/backend:{{ backend_version }}

[Install]
WantedBy=default.target
```

**What breaks if a field is wrong:** drop `--network orbit_network` and the backend can no longer resolve `rabbitmq.service`/`radar-client.service` by name (every internal call fails). Drop the `NO_PROXY` env and internal calls get routed to the corporate proxy and time out. Set `mode=blocking` on logs and a slow disk can stall request handling.

### A.2.4 The env-file template — the container's entire configuration

[radar-backend.env.j2](../../repos/orbit-delivery/roles/radar/files/radar-backend.env.j2) uses .NET's double-underscore convention (`Section__Key` → `Section:Key` in `IConfiguration`). Every value is a Jinja2 variable resolved from `group_vars` (plaintext) or `*_secrets.yml` (vaulted). Representative slice:

```ini
Authentication__EntityId={{ entity_id }}                       # Okta SAML entity (per-env)
Authentication__OrbitServiceAccountPassword={{ orbit_service_account_password }}  # VAULTED
Aws__AccessKey={{ aws_access_key }}                            # VAULTED — S3 / Secrets Manager
Aws__AvScanJobQueue={{ aws_av_scan_job_queue }}               # AWS Batch ARN for AV scanning
ConnectionStrings__DefaultConnection={{ connection_string }}  # VAULTED — SQL Server (runtime perms)
Integrations__ProvisionerMessageQueueHostname={{ rabbitmq_host }}  # rabbitmq.service
JWT_SECRET={{ jwt_secret }}                                   # VAULTED — signs Radar auth cookies
Radar__RadarClientUrl={{ radar_client_url }}
Smtp__SmtpHost={{ smtp_host }}                                # smtp-relay.gmail.com:587
```

The client is far smaller — it's a static React bundle served by nginx, configured only with `VITE_*` build-time-style vars ([radar-client.env.j2](../../repos/orbit-delivery/roles/radar/files/radar-client.env.j2)):

```ini
VITE_API_SERVER={{ vite_api_server }}         # e.g. https://radar.orbit.corp.entsec.com/api/
VITE_AUTH_SSO_ENABLED={{ vite_auth_sso_enabled }}
VITE_COOKIE_DOMAIN={{ vite_cookie_domain }}
VITE_ENVIRONMENT={{ vite_environment }}       # production | qa | dev
VITE_SELF_URL={{ vite_self_url }}
```

### A.2.5 The provisioner role — RabbitMQ, a readiness gate, and K8s certs

The `provisioner` role ([roles/provisioner/tasks/main.yml](../../repos/orbit-delivery/roles/provisioner/tasks/main.yml)) deploys **two** services (RabbitMQ + orbit-provisioner) and three K8s CA certs. Its unit is the only one with a non-trivial startup dependency:

```ini
# provisioner.service.j2
[Unit]
Requires=docker.service
Requires=rabbitmq.service                 # systemd won't start provisioner without rabbitmq

[Service]
ExecStart=/usr/bin/ensure-rabbitmq.sh \   # a WRAPPER — see below
    /usr/bin/docker run --rm --name %n \
    --user "{{ orbit_id.stdout }}" \      # runs as orbit's uid:gid (captured via `grep orbit /etc/passwd`)
    --network orbit_network \
    --env-file /etc/systemd/system/provisioner.env \
    -v "/home/orbit/.ssh:/home/orbit/.ssh:ro" \        # SSH key to reach freshly-provisioned Jenkins VMs
    -v "/home/orbit/kubernetes.crt:/home/orbit/kubernetes.crt:ro" \      # default cluster CA
    -v "/home/orbit/kubernetes-gke.crt:/home/orbit/kubernetes-gke.crt:ro" \  # x86 cluster CA
    -v "/home/orbit/kubernetes-eks.crt:/home/orbit/kubernetes-eks.crt:ro" \  # ARM cluster CA
    -e "NO_PROXY={{ no_proxy }}" \
    {{ docker_local_repository }}/orbit-provisioner/provisioner:{{ provisioner_version }}
```

`Requires=rabbitmq.service` guarantees *ordering* but not *readiness* — systemd considers RabbitMQ "started" when the container is running, not when the broker is accepting connections. So the unit wraps `docker run` in [ensure-rabbitmq.sh](../../repos/orbit-delivery/roles/provisioner/files/ensure-rabbitmq.sh):

```bash
#!/bin/bash
set -e
echo "Waiting for RabbitMQ..."
while ! docker exec rabbitmq.service rabbitmq-diagnostics check_port_connectivity > /dev/null 2>&1; do
    echo "RabbitMQ is down. Waiting..."
    sleep 2
done
echo "RabbitMQ is up!"
exec "$@"                                  # replace shell with the docker run command
```

This is the only application-level readiness gate in the whole control plane (there is no compose `depends_on: condition: service_healthy`). If the provisioner started before the broker was listening it would crash on AMQP connect and rely on `Restart=always` to retry — the gate just makes the first start clean.

### A.2.6 The database migration — a one-shot container

At the end of the `radar` role, an EF Core migration runs as a **throwaway** container using the backend image with the `migrate` command and an **admin** connection string (distinct from the runtime one):

```yaml
- name: Migrate database
  docker_container:
    name: "migrations-{{ backend_version }}"
    image: "{{ docker_local_repository }}/radar/backend:{{ backend_version }}"
    command: "migrate"
    env:
      "ConnectionStrings__DefaultConnection": "{{ admin_connection_string }}"  # DDL perms
    detach: no                             # block until migration finishes
    state: started
```

`detach: no` makes Ansible wait for exit. The admin string has `CREATE/ALTER TABLE` rights the runtime string deliberately lacks — a compromised backend container can read/write rows but cannot reshape the schema.

## A.3 Advanced — why it's built this way

- **Why systemd + `docker run` instead of Compose or K8s?** The control plane is a fixed set of ~7 long-lived singletons on 2 VMs per env. systemd already gives restart-on-crash, boot-time start, ordering (`Requires=`), and dependency graphs; adding compose or a control-plane K8s would be operational weight for no benefit. The trade-off: no rolling deploys and no readiness probes — a restart is a hard `stop`→`rm`→`run` with a few seconds of downtime, and readiness is bolted on only where it matters (RabbitMQ).

- **The Docker daemon TCP-loopback patch.** The `docker` role rewrites the daemon's `ExecStart` to also listen on `tcp://127.0.0.1:2375` ([roles/docker/tasks/main.yml](../../repos/orbit-delivery/roles/docker/tasks/main.yml)):
  ```yaml
  - name: Ensure Docker configuration is patched to listen on a loopback TCP socket
    ini_file:
      path: /lib/systemd/system/docker.service
      section: Service
      option: ExecStart
      value: /usr/bin/dockerd -H fd:// -H tcp://127.0.0.1:2375 --containerd=/run/containerd/containerd.sock
  ```
  This exposes the Docker API on loopback so **containers on the host can manage other containers** (the provisioner and monitoring paths talk to `127.0.0.1:2375`). It is bound to loopback only — never the host's external interface — so it is not remotely reachable. Getting this wrong (binding `0.0.0.0:2375`) would be a full root-equivalent RCE on the box.

- **`http_proxy_env` inverts the usual pattern.** [group_vars/all/main.yml](../../repos/orbit-delivery/group_vars/all/main.yml) sets `HTTP_PROXY: ""` and `HTTPS_PROXY: ""` but a long `NO_PROXY`. The control-plane VMs live *inside* the corp network and reach Radar/Artifactory/each other directly; the corporate proxy is only needed for genuinely external egress, which these services don't do. Leaving the proxy vars set would send internal traffic through the proxy and break service-to-service calls.

- **`cleanup` deletes the previous image → no cheap rollback.** The final play runs `docker_prune` with `images: true` and `dangling: false`, i.e. it removes *all* unused images, including the prior version. A rollback means re-running the deploy pinned to the old `*_version`, which re-pulls from Artifactory. The upside is disk hygiene on small VMs; the downside is there is no local "flip back" — accepted because Artifactory retains every version.

- **Per-environment canary via version pinning.** Versions are just Jinja2 vars in `group_vars/<env>/radar.yml` etc. DEV runs ahead (e.g. backend `0.0.0.944`) while QA/PROD sit on a released tag (`4.40.0.1`) — see the matrix in [[10-self-deployment]]. Promotion is "edit the version number in the next env's group_vars and re-run." There is no image mutation between envs; the same Artifactory digest flows dev→qa→prod.

- **Handlers make re-runs cheap and safe.** Every template/pull task `notify:`s a `Restart <svc>` handler. On a no-op run (same image, same rendered files) nothing is notified and no container restarts — the deploy is idempotent. Only a changed image tag or a changed secret actually bounces a service.

---

# Part B — The Container Service Graph

## B.1 Basic

On a **radar_server** VM, six containers run on the `orbit_network` bridge; only the radar-proxy publishes ports to the host. On an **orbit_proxy** VM, two containers run; only orbit-reverse-proxy is published. Everything else is reachable **only** by Docker-DNS name from inside the bridge — the backend, client, provisioner, and memcached have no host-published ports at all.

## B.2 Intermediate — every container, annotated from its unit file

| Container (unit `%n`) | Host group | Image source | Published ports | Key mounts / env | Restart |
|---|---|---|---|---|---|
| `radar-backend.service` | radar | `orbit-docker-local/radar/backend` | none | `-v /etc/saml/certs:/app/Saml`; env-file (37 vars) | `always` |
| `radar-client.service` | radar | `orbit-docker-local/radar/client` | none | env-file (`VITE_*`) | `always` |
| `provisioner.service` | radar | `orbit-docker-local/orbit-provisioner/provisioner` | none | `.ssh` + 3 K8s CAs (ro); runs as orbit uid; env-file (30 vars) | `always` |
| `rabbitmq.service` | radar | `orbit-dockerhub-remote/library/rabbitmq:4.1.3-management` | **5672** (AMQP) | env-file (user/pass/vhost) | `always` |
| `radar-proxy.service` | radar | `orbit-dockerhub-remote/library/nginx` | **80, 443, 8080** | `nginx.conf`, `conf.d`, `/etc/ssl/certs` (all ro) | `on-failure`, 5 s |
| `orbit-proxy.service` | proxy | `orbit-docker-local/orbit-reverse-proxy` | **80, 443, 9999** | `/etc/ssl/certs` (ro); env-file (`RADAR_URL`, tokens) | `on-failure`, 5 s |
| `memcached.service` | proxy | `orbit-dockerhub-remote/memcached` | none | — | `on-failure`, 5 s |

Two image registries appear throughout ([group_vars/all/main.yml](../../repos/orbit-delivery/group_vars/all/main.yml)):
- `docker_local_repository = artifactory.trellix.com/orbit-docker-local` — Orbit's own images (radar, provisioner, orbit-reverse-proxy).
- `docker_remote_repository = artifactory.trellix.com/orbit-dockerhub-remote` — a caching mirror of Docker Hub (nginx, rabbitmq, memcached), so bakes/deploys don't reach out to public Docker Hub.

## B.3 Advanced

- **Two different restart philosophies.** App/data containers use `Restart=always` (crash → immediate relaunch, forever). The three proxy/cache containers use `Restart=on-failure` + `RestartSec=5s` + `StartLimitIntervalSec=60s`, i.e. bounded retries — because a proxy that can't bind its port (config error) should *fail loudly and stop* rather than thrash, surfacing the bad config instead of hiding it behind an infinite loop.
- **`radar-proxy` declares its whole dependency set.** Its unit carries `Requires=radar-backend.service`, `radar-client.service`, `provisioner.service` — the proxy is the last thing to come up and the first to go down, so a restart never leaves it pointing at dead upstreams during the window.
- **`--label app=<name>` is load-bearing twice.** It tags container logs (the GCP Ops Agent parses by label) *and* it's the filter the `cleanup` prune uses to distinguish managed containers. Renaming a label silently orphans logs and prune scope.

---

# Part C — Secrets Flow, End to End

## C.1 Basic

Every secret lives **encrypted in git** as an Ansible Vault file and is decrypted only in memory, at deploy time, using one master password that comes from a Jenkins credential. Plaintext secrets never touch the repo and only ever land on the target VM inside a `0600` env-file readable by root.

## C.2 Intermediate — the chain, with a worked example

`group_vars/<env>/` splits every concern into a plaintext file and a vaulted `*_secrets.yml`. The vaulted files are opaque AES-256 blobs — [group_vars/prod/radar_secrets.yml](../../repos/orbit-delivery/group_vars/prod/radar_secrets.yml) begins:

```
$ANSIBLE_VAULT;1.1;AES256
65336261333761393663663165316264626666393961386562373935366263...
```

Trace one variable — `jwt_secret` (signs Radar's auth cookies) — from repo to running container:

```
1. group_vars/prod/radar_secrets.yml     jwt_secret: <plaintext>   ← encrypted at rest (AES-256)
        │  (git holds only the ciphertext blob above)
        ▼
2. Jenkins job: writeFile('.ansible-vault-pass', LOCAL_CRED_PSW)    ← 'local_admin' credential
        │
        ▼
3. ansible-playbook ... --vault-password-file .ansible-vault-pass   ← decrypts in memory only
        │
        ▼
4. roles/radar/files/radar-backend.env.j2:  JWT_SECRET={{ jwt_secret }}
        │  template → /etc/systemd/system/radar-backend.env   (mode 0600, owner root)
        ▼
5. radar-backend.service:  --env-file /etc/systemd/system/radar-backend.env
        │
        ▼
6. Container process env:  JWT_SECRET=<plaintext>   → .NET IConfiguration → cookie signer
        │
        ▼
7. Jenkins step: rm -f .ansible-vault-pass          ← master password wiped
```

Who decrypts, and when: **only** step 3, in the Ansible process's memory, using the password from step 2. The decrypted value exists on disk exactly once — in the `0600` env-file at step 4 — and never in the repo, the journal (`StandardOutput=null`), or container logs.

## C.3 Advanced

- **One master password unlocks everything.** `local_admin` → `.ansible-vault-pass` is the single key for all `*_secrets.yml` across all envs. Rotating it means re-vaulting every secrets file. The blast radius is bounded by the fact that the password only exists (a) in Jenkins' credential store and (b) transiently in the workspace file that is `rm`'d at the end of the run.
- **This is the "deploy-time" secret tier, distinct from the "runtime" tier.** Ansible Vault covers secrets *needed to stand up the control plane*. Product build secrets are a different system entirely — AWS Secrets Manager fronted by Vault, fetched by pypeline at build time ([[09-credentials-security]], [[15-orbit-pypeline-deepdive]]). Don't conflate them: rotating a build cert does not touch these files, and rotating `jwt_secret` here does not touch a build.
- **`GithubInstance.Token` is the documented exception.** Most credentials follow this separation, but Radar stores GitHub instance tokens directly in its DB rather than in a vault ([[16-radar-data-model]]) — worth remembering when auditing where secrets actually live.
- **A vaulted-file mistake fails closed.** If a secrets file is left un-vaulted (plaintext committed), it's a leak; if a plaintext file is accidentally vaulted, the template renders the ciphertext literally and the service fails to authenticate — noisy, not silent. The `.yaml` vs `.yml` extension drift (`group_vars/qa/provisioner_secrets.yaml`) is a real footgun: Ansible loads both, but a typo'd extension means a secrets file is silently *not* loaded and the var falls back to undefined.

---

# Part D — The Two Proxies as Code

Conceptual routing and the port map are in [[05-networking]]. Here we focus on the **build/packaging** of the OpenResty router and the two `envsubst`-templating mechanisms, which [[05-networking]] describes but doesn't show at the Dockerfile level.

## D.1 Basic

- **radar-proxy** = stock nginx with a static `proxy.conf` mounted in (path-based routing to the four Radar-server containers). Deployed by orbit-delivery's `radar-proxy` role from a Docker Hub nginx image — no custom image.
- **orbit-reverse-proxy** = a *custom* OpenResty image (nginx + LuaJIT + memcached client) that routes `/product/<name>/` to the right Jenkins master by asking Radar for the master's IP and caching it. Built in its own repo, run by orbit-delivery's `orbit-proxy` role.

## D.2 Intermediate — building the OpenResty router image

[orbit-reverse-proxy/Dockerfile](../../repos/orbit-reverse-proxy/Dockerfile) — a two-stage build: a self-signed cert generator, then the OpenResty runtime:

```dockerfile
FROM alpine:latest AS cert-generator
RUN apk add --no-cache openssl
# 100-year self-signed cert — the REAL cert is bind-mounted at runtime by orbit-delivery
# (-v /etc/ssl/certs). This is only a fallback so nginx can boot if the mount is missing.
RUN openssl req -x509 -nodes -days 36500 -newkey rsa:2048 \
    -keyout /etc/ssl/certs/key.pem -out /etc/ssl/certs/bundle.crt \
    -subj "/C=US/ST=Dev/L=Dev/O=Dev/CN=localhost"

FROM artifactory.trellix.com/orbit-dockerhub-remote/openresty/openresty:alpine
COPY src /app                                    # nginx.conf, conf.d, lua/, html/
RUN rm /etc/nginx/conf.d/default.conf && \
    cp /app/nginx.conf /usr/local/openresty/nginx/conf/nginx.conf
RUN apk add gettext-envsubst                      # provides `envsubst` for entrypoint templating
COPY --from=cert-generator /etc/ssl/certs/key.pem /etc/ssl/certs/key.pem
COPY --from=cert-generator /etc/ssl/certs/bundle.crt /etc/ssl/certs/bundle.crt
ENTRYPOINT ["/app/entrypoint.sh"]                 # substitutes env vars into config, then...
CMD ["openresty", "-g", "daemon off;"]            # ...exec's nginx in the foreground
```

The image ships config with `${PLACEHOLDER}` tokens; the environment injects real values at container start via [entrypoint.sh](../../repos/orbit-reverse-proxy/src/entrypoint.sh):

```sh
#!/bin/sh
set -e
# 1. Fail fast if any required var is unset (better than a confusing nginx error later)
REQUIRED_VARS="DNS_RESOLVER RADAR_URL RADAR_TOKEN FLUSH_TOKEN"
for VAR in $REQUIRED_VARS; do
    printenv "$VAR" > /dev/null || { echo >&2 "Error: env var '$VAR' is not set."; MISSING=1; }
done
[ "$MISSING" = 1 ] && exit 1

# 2. Substitute ONLY the named vars into each file (unnamed $x tokens survive — nginx needs its own $vars)
envsubst '${DNS_RESOLVER} ${RADAR_TOKEN}' < /app/conf.d/proxy.conf > /etc/nginx/conf.d/proxy.conf
for FILE in /app/lua/*.lua; do
  envsubst '${RADAR_URL} ${FLUSH_TOKEN}' < "$FILE" > "/usr/local/openresty/nginx/lua/$(basename "$FILE")"
done
exec "$@"                                          # hand off to CMD (openresty)
```

The `orbit-proxy` role injects those four vars from [orbit-proxy.env.j2](../../repos/orbit-delivery/roles/orbit-proxy/files/orbit-proxy.env.j2):

```ini
DNS_RESOLVER={{ dns_resolver }}   # 10.37.114.15 10.37.114.16 — corp DNS, used by nginx `resolver`
RADAR_URL={{ radar_url }}         # base for the Lua radar lookup
RADAR_TOKEN={{ radar_token }}     # sent as Authorization header on the /radar subrequest
FLUSH_TOKEN={{ flush_token }}     # required to call the :9999 cache-flush API
```

The routing logic itself (`proxy.lua` cache-then-Radar lookup, `radar.lua` URL build, the `:9999` flush API, the underscore↔space product-name canonicalization from PDSBUIL-413) is annotated step-by-step in [[05-networking]] §"orbit-reverse-proxy — The Routing Engine." The one detail worth repeating: **memcached caches product→IP for 14400 s (4 h)**; a Jenkins master that moves IP is stale for up to 4 h unless the `:9999 /product/<name>` flush endpoint is called.

## D.3 Advanced

- **Why OpenResty here but plain nginx for radar-proxy?** radar-proxy routes to a *fixed* set of same-host containers — static `location` blocks suffice. orbit-reverse-proxy routes to a *dynamic, unbounded* set of Jenkins masters keyed by product name, whose IPs are only known to Radar — that needs a real programming language (Lua) plus a cache (memcached) in the request path. Different problems, different tools.
- **`envsubst` with an explicit var list is deliberate.** Both nginx config and Lua use `$var` for their own runtime variables. Passing `envsubst` the *specific* names to substitute (`'${DNS_RESOLVER} ${RADAR_TOKEN}'`) means every other `$something` is left untouched. A bare `envsubst` would clobber `$host`, `$request_uri`, `ngx.var.*`, etc. — this is the classic OpenResty-templating footgun, avoided.
- **The self-signed fallback cert is a boot-safety net, not the served cert.** In production the real bundle is bind-mounted over `/etc/ssl/certs` by the systemd unit. The baked-in cert only matters if that mount is missing — nginx still boots (serving a bad cert) instead of failing to start, which keeps the container in a diagnosable state.

---

# Part E — Terraform: the K8s Build-Node Clusters

> **This is not GKE.** It is kubeadm on vSphere VMs + AWS EC2 ARM, with state committed to git. See the correction at the top of this file.

## E.1 Basic

Each environment (`DEV`, `QA`, `PROD`) is a folder holding an identical `main.tf`/`variables.tf` and an env-specific `terraform.tfvars`. `terraform apply` clones VMs from vSphere templates (one CentOS control-plane master + N CentOS/RHEL workers) and launches AWS EC2 ARM instances (RHEL-ARM + Amazon-Linux-ARM workers), then writes Ansible inventory files. A shell script (`create-cluster.sh`) then runs a chain of Ansible playbooks that `kubeadm init` the master, install Calico, join the workers, install build tools + the `orbit` binary, create the Jenkins service account, and label nodes by OS type. The result is the cluster where pypeline **build pods** run (the K8s lane of [[11-kubernetes]] / [[03-build-node-provisioning]]).

The topology (PROD, from [terraform.tfvars](../../repos/orbit-k8s-clusters-terraform/PROD/terraform.tfvars)):

| Node | Provider | Count | Spec |
|---|---|---|---|
| master | vSphere (CentOS 9) | 1 | 12 vCPU / 32 GB / template disk |
| worker-centos | vSphere (CentOS 9) | 7 | 12 vCPU / 32 GB / 500 GB |
| worker-rhel | vSphere (RHEL 8) | 2 | 12 vCPU / 32 GB / 500 GB |
| worker-rhel-aws | AWS EC2 (`t4g.xlarge`, ARM) | 1 | RHEL ARM / 50 GB gp3 |
| worker-al-aws | AWS EC2 (`t4g.xlarge`, ARM) | 1 | Amazon Linux ARM / 50 GB gp3 |

## E.2 Intermediate — the code

### E.2.1 Providers — vSphere + AWS, no GCP

[PROD/main.tf](../../repos/orbit-k8s-clusters-terraform/PROD/main.tf):

```hcl
terraform {
  required_providers {
    vsphere = { source = "hashicorp/vsphere", version = "1.14.0" }  # pinned — API stability
  }
}
provider "vsphere" {
  vsphere_server       = var.vsphere_vcenter      # interop-vc01.beaeng.mfeeng.org
  user                 = var.vsphere_user
  password             = var.vsphere_password
  allow_unverified_ssl = var.vsphere_unverified_ssl   # "true" — vCenter uses a self-signed cert
}
provider "aws" { region = "us-west-2" }           # AWS creds come from env (AWS_ACCESS_KEY_ID etc.)
```

There is **no `backend "gcs"` and no backend block at all** — state is the local `terraform.tfstate`, which the README instructs operators to **commit to GitHub** after every run. (This is why `PROD/terraform.tfstate` and `.backup` are in the repo.)

### E.2.2 The vSphere master VM

```hcl
resource "vsphere_virtual_machine" "master" {
  firmware         = data.vsphere_virtual_machine.template_centos.firmware  # match template (BIOS/EFI)
  name             = var.vm_name_master                 # "prod-k8s-master"
  folder           = var.vm_folder                      # "Orbit-k8s-clusters/PROD"
  resource_pool_id = data.vsphere_compute_cluster.cluster_centos.resource_pool_id
  datastore_id     = data.vsphere_datastore.datastore.id
  sync_time_with_host = true                            # NTP-less clock sync — etcd hates clock skew
  num_cpus = var.vm_cpu                                 # 12
  memory   = var.vm_ram                                 # 32768 MB
  guest_id = "centos8_64Guest"
  network_interface {
    network_id   = data.vsphere_network.network.id      # VLAN3700
    adapter_type = data.vsphere_virtual_machine.template_centos.network_interface_types[0]
  }
  disk {
    label            = "${var.vm_name_master}.vmdk"
    size             = data.vsphere_virtual_machine.template_centos.disks.0.size  # inherit template
    thin_provisioned = data.vsphere_virtual_machine.template_centos.disks.0.thin_provisioned
  }
  clone {
    template_uuid = data.vsphere_virtual_machine.template_centos.id  # PDSTemplates/centos/CENTOS-9-1.2.0.19
    linked_clone  = var.vm_linked_clone                 # "false" — full clone (independent disk)
  }
}
```

Workers are the same resource with `count = var.centos7_worker_count` / `rhel8_worker_count` and `name = "${...}-${count.index}"`. Each worker adds `provisioner "local-exec"` hooks that maintain Ansible inventory as VMs come and go:

```hcl
provisioner "local-exec" {                    # on CREATE: append to the add-node inventory
  when    = create
  command = "echo '${self.name} ansible_host=${self.default_ip_address}' >> hosts-nodes-added"
}
provisioner "local-exec" {                    # on DESTROY: register the node for cordon/drain
  when    = destroy
  command = "sed -i.bak 's/remove_nodes:/&\\n- ${self.name}/' ansible/cluster/env_variables"
}
```

RHEL workers get an extra destroy-time hook that runs `unsubscribe-rhel.yml` to release the Red Hat subscription (subscriptions are finite — leaking them exhausts the pool).

### E.2.3 The AWS ARM workers

```hcl
resource "aws_instance" "al_arm_instance" {
  ami           = var.ami_id_al          # ami-0d12... Amazon Linux ARM
  instance_type = var.instance_type      # t4g.xlarge (Graviton/ARM)
  key_name      = var.key_name           # OrbitEc2ProdPEM
  vpc_security_group_ids = var.security_group_ids
  subnet_id     = var.subnet_id
  count         = var.alarm_worker_count # 1
  root_block_device { volume_size = var.ec2_volume  # 50 GB
                      volume_type = "gp3", delete_on_termination = true }
  tags = { Name = "${var.ec2_name_worker_al}-${count.index}"
           PDS_Service = "orbit-k8s", PDS_Environment = var.cluster_env
           PDS_User_CostCenter = "53188" /* + PDS_* billing tags */ }
  provisioner "local-exec" {             # wait until AWS reports the box healthy before Ansible runs
    when = create
    command = "aws ec2 wait instance-status-ok --instance-ids ${self.id}"
  }
  # create/destroy local-exec hooks append to hosts-nodes-added-aws / remove_nodes (as above)
}
```

### E.2.4 Inventory generation — Terraform feeds Ansible

Terraform renders the Ansible inventory + var files from templates using the just-created IPs ([main.tf](../../repos/orbit-k8s-clusters-terraform/PROD/main.tf) `local_file` resources + [templates/gen_hosts.tpl](../../repos/orbit-k8s-clusters-terraform/templates/gen_hosts.tpl)):

```hcl
resource "local_file" "ansible_hosts" {
  content = templatefile("../templates/gen_hosts.tpl", {
    master_ip         = vsphere_virtual_machine.master.default_ip_address
    worker_centos_ips = vsphere_virtual_machine.worker_centos.*.default_ip_address
    worker_rhel_ips   = vsphere_virtual_machine.worker_rhel.*.default_ip_address
    env               = var.cluster_env
  })
  filename = "config/hosts"
}
```

which produces the kubeadm inventory Ansible consumes:

```ini
[kubernetes_master_nodes]
prod-k8s-master ansible_host=<master_ip>
[kubernetes_worker_nodes]
prod-k8s-worker-centos-0 ansible_host=<ip>
...
[kubernetes:children]
kubernetes_worker_nodes
kubernetes_master_nodes
```

A separate `jenkins_ansible_env.tpl` emits the **node→label map** (`nodeType=centos|rhel|arm-rh|arm-al`) that `label-nodes.yml` later applies — this is the key that ties a Radar build image's `NodeKey` to a physical node via K8s `nodeSelector`.

### E.2.5 The kubeadm bootstrap — `create-cluster.sh` → Ansible chain

[create-cluster.sh](../../repos/orbit-k8s-clusters-terraform/create-cluster.sh) is the whole cluster lifecycle in one script:

```bash
terraform init && terraform apply -auto-approve         # 1. make the VMs/EC2 + inventory files
cd ansible/cluster
# inject RHEL subscription creds into env_variables
ansible-playbook -i ../../config/hosts ... prerequisites.yml      # 2. firewall, ip_forward, containerd
ansible-playbook -i ../../config/hosts ... update_hosts.yml       # 3. /etc/hosts entries
ansible-playbook -i ../../config/hosts ... extend-disk.yml        # 4. grow LVM root to 500 GB
ansible-playbook -i ../../config/hosts ... setup-master-node.yml  # 5. kubeadm init + Calico
ansible-playbook -i ../../config/hosts ... setup-worker-node.yml  # 6. kubeadm join (vSphere workers)
ansible-playbook -i ../../config/hosts_aws -u ec2-user --key-file=$pem ... setup-worker-node-aws.yml  # 7. join AWS
cd ../jenkins
ansible-playbook ... install-worker-tools.yml           # 8. gradle, cls, orbit-pypeline wrapper
ansible-playbook ... create-jenkins-service.yml         # 9. Jenkins K8s ServiceAccount + RBAC + registry secret
ansible-playbook ... label-nodes.yml                    # 10. kubectl label nodes nodeType=<os>
```

The master init — [setup-master-node.yml](../../repos/orbit-k8s-clusters-terraform/ansible/cluster/setup-master-node.yml), annotated:

```yaml
- name: Pulling images required for setting up a Kubernetes cluster
  shell: kubeadm config images pull
  environment: { http_proxy: http://proxy.ess.gslb.entsec.com:9090, https_proxy: ... }  # need proxy for registry.k8s.io

- name: Resetting kubeadm
  shell: kubeadm reset -f                       # idempotency: wipe any half-built state first

- name: Initializing Kubernetes cluster
  shell: kubeadm init --apiserver-advertise-address={{ad_addr}} --pod-network-cidr={{cidr_v}}
  environment: "{{ proxy_env }}"                # ad_addr=master IP, cidr_v=10.244.0.0/16 (Calico)

- name: Storing Logs and Generated token for future purpose.
  local_action: copy content={{ output.stdout }} dest={{ token_file }}   # save the `kubeadm join` cmd
  become: False                                 # write on the CONTROLLER, not the master

- name: Copying required files                  # make kubectl work for the operator
  shell: |
    mkdir -p $HOME/.kube
    sudo cp -f /etc/kubernetes/admin.conf $HOME/.kube/config
    sudo chown $(id -u):$(id -g) $HOME/.kube/config

- name: Install Network Add-on                  # WITHOUT a CNI, nodes stay NotReady
  command: kubectl apply -f https://raw.githubusercontent.com/projectcalico/calico/v3.25.0/manifests/calico.yaml
  environment: "{{ proxy_env }}"

- name: create the daemonset for arm            # ARM kube-proxy workaround (see Advanced)
  shell: kubectl create -f /root/daemonset-arm.yaml
```

Workers just replay the saved join command — [setup-worker-node.yml](../../repos/orbit-k8s-clusters-terraform/ansible/cluster/setup-worker-node.yml):

```yaml
- name: Register with activationkey ...         # RHEL only — attach a subscription so dnf works
  community.general.redhat_subscription:
    activationkey: "{{ redhat_activation_key }}", org_id: "{{ redhat_org_id }}"
  when: ansible_distribution == "RedHat"
- name: Copying token to worker nodes
  copy: src={{ token_file }} dest=join_token    # the file saved from the master's kubeadm init
- name: Joining worker nodes with kubernetes master
  shell: |
    kubeadm reset -f
    cat join_token | tail -2 > out.sh           # last 2 lines = the `kubeadm join ... --token ...` command
    sh out.sh
  environment: "{{ proxy_env }}"
```

The firewall + kernel prep that must precede all of it — [prerequisites.yml](../../repos/orbit-k8s-clusters-terraform/ansible/cluster/prerequisites.yml):

```yaml
- name: Allow Network Ports in Firewalld
  firewalld: { port: "{{ item }}", state: enabled, permanent: yes, immediate: yes }
  with_items: "{{ master_ports if ('kubernetes_master_nodes' in group_names) else worker_ports }}"
  # master_ports: 6443 (API), 2379-2380 (etcd), 10250-10252 (kubelet/sched/ctrl), 8285+8472/udp (overlay)
  # worker_ports: 10250, 8285+8472/udp, 30000-32767 (NodePort)
- name: Enabling ip_forward
  shell: echo '1' > /proc/sys/net/ipv4/ip_forward           # pods can't route without this
- name: Enabling Bridge Firewall Rule
  shell: |
    modprobe br_netfilter
    echo '1' > /proc/sys/net/bridge/bridge-nf-call-iptables  # iptables sees bridged pod traffic
- name: Set containerd as default runtime endpoint for crictl
  shell: crictl config runtime-endpoint unix:///run/containerd/containerd.sock  # containerd, not dockershim
```

### E.2.6 The Jenkins ServiceAccount + RBAC

[jenkins-service-account.yaml](../../repos/orbit-k8s-clusters-terraform/ansible/jenkins/files/jenkins-service-account.yaml) — this is the identity the Jenkins **kubernetes-plugin** uses to create/exec/delete build pods. Minimal, pods-only RBAC:

```yaml
kind: Role
rules:
- apiGroups: [""]
  resources: ["pods"]        # create/delete build-agent pods
  verbs: ["create","delete","get","list","patch","update","watch"]
- apiGroups: [""]
  resources: ["pods/exec"]   # `kubectl exec` build commands into the running pod (the "SSH-in" of K8s)
  verbs: ["create","delete","get","list","patch","update","watch"]
- apiGroups: [""]
  resources: ["pods/log"]    # stream build logs back to Jenkins
  verbs: ["get","list","watch"]
- apiGroups: [""]
  resources: ["secrets"]     # read the SA token secret
  verbs: ["get"]
```

`create-jenkins-service.yml` also creates the `artifactorycred` image-pull secret so pods can pull build images from Artifactory, and `orbit-wrapper.yml` copies the `orbit` pypeline binary (via the git submodule `orbit_pypeline`) to `/opt/apps/orbit-pypeline/orbit` on every worker.

## E.3 Advanced

- **State in git, applies by hand.** No remote backend, no locking, no CI. The README literally says: run `create-cluster.sh`, then "Add the join_token.gpg and *tfstate* files to GitHub." This works because clusters change rarely and there's a single operator — but it means concurrent applies would corrupt state, and the committed `tfstate` can contain sensitive attributes (mitigated by gpg-encrypting the join token separately). Contrast with the fully-automated control-plane deploy in Part A.
- **The join token is a secret with a short life.** kubeadm bootstrap tokens expire (24 h by default). `add-node.sh` therefore runs `refresh-join-token.yml` before joining new workers — a stale token silently fails the join. The token file is committed **gpg-encrypted** (`join_token.gpg`), never plaintext.
- **Calico + `pod-network-cidr=10.244.0.0/16` must agree.** The CIDR passed to `kubeadm init` has to match what the Calico manifest expects, or pods get IPs the CNI won't route. This is the classic kubeadm gotcha — here it's hard-coded in `env_variables` (`cidr_v`) and the stock Calico v3.25 manifest.
- **The ARM kube-proxy DaemonSet is a real workaround.** [daemonset-arm.yaml](../../repos/orbit-k8s-clusters-terraform/ansible/cluster/daemonset-arm.yaml) is a hand-edited copy of the stock `kube-proxy` DaemonSet with `nodeSelector: kubernetes.io/arch: arm` and proxy env vars baked in. The AWS Graviton (ARM) workers need a kube-proxy that (a) targets the arm arch and (b) knows the corporate HTTP proxy to pull its image — the default DaemonSet does neither in this air-gapped-ish network. Without it, ARM workers join but their Services don't work.
- **Proxy env is threaded through *everything*.** Every playbook sets `http_proxy`/`https_proxy` to `proxy.ess.gslb.entsec.com:9090` and `no_proxy` to the master IP. The cluster VMs can't reach `registry.k8s.io` or the Calico manifest on GitHub without the proxy, but intra-cluster traffic (to the API server / etcd) must bypass it — hence `no_proxy=<master_ip>`. A missing `no_proxy` entry sends kubelet→API traffic through the corp proxy and the cluster never converges.
- **`linked_clone = false` on purpose.** Full clones cost more disk than linked clones but give each node an independent disk — a template-snapshot change can't retroactively break running nodes, and there's no snapshot-chain dependency. For long-lived build nodes that churn, independence beats disk savings.
- **Node labels are the OS↔pod contract.** `label-nodes.yml` stamps `nodeType=centos|rhel|arm-rh|arm-al`. A Radar build image declares a `NodeKey`; `jcasc.py` renders that into a pod template `nodeSelector: nodeType: <key>` (see [[11-kubernetes]] / [[20-jenkins-infrastructure]]). So "which physical node runs this build" is decided by: Radar NodeKey → JCasC nodeSelector → this label. Mislabel a node and its pods go `Pending` forever.

---

## How Part E connects to the rest of Orbit

The clusters built here are the **K8s lane** of build-node provisioning. When a Jenkins build requests a K8s agent:

1. The kubernetes-plugin on the Jenkins master (configured by `jcasc.py`, [[20-jenkins-infrastructure]]) picks a pod template whose `nodeSelector.nodeType` matches the requested image's OS.
2. It authenticates to the cluster API server using the **Jenkins ServiceAccount token** created in E.2.6, against the **cluster CA cert** that orbit-delivery mounted into the provisioner (Part A.2.5: `kubernetes.crt` / `-gke.crt` / `-eks.crt`).
3. The scheduler places the pod on a node with the right label (E.3).
4. An **init container** copies `orbit` into the pod; the build-container sleeps and Jenkins `exec`s build steps in ([[11-kubernetes]]).

So T21 spans the two ends of the K8s story: **orbit-delivery** wires the provisioner to the clusters (certs + tokens), and **orbit-k8s-clusters-terraform** builds the clusters those certs/tokens authenticate against.

---

## Cross-References

- [[10-self-deployment]] — conceptual control-plane deployment (roles, versions, observability); this file is its code-grounded companion.
- [[05-networking]] — traffic flow, the full nginx location blocks, the OpenResty routing algorithm, TLS, the orbit_network bridge diagram.
- [[11-kubernetes]] — cluster topology, pod-template generation, the init-container pattern, decision gate.
- [[19-provisioning-deepdive]] — the *other* provisioning path (orbit-provisioner GCE Jenkins masters + PDS-NPS build nodes); do not confuse with these K8s clusters.
- [[20-jenkins-infrastructure]] — how `jcasc.py` turns Radar NodeKeys into pod-template nodeSelectors that target the labels set in Part E.
- [[09-credentials-security]] — the two secret tiers (Ansible Vault deploy-time vs AWS Secrets Manager build-time).
- [[16-radar-data-model]] — where Radar stores the Docker image catalog / NodeKeys that drive pod placement.
