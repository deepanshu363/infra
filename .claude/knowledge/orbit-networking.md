# Orbit Networking & Traffic Routing

How users reach Jenkins masters through the Orbit reverse proxy layer.

## Traffic flow

```
User browser
  → https://jenkins.orbit.corp.entsec.com/product/<name>/...
  → DNS resolves to proxy host (see Host Inventory below)
  → OpenResty (nginx + Lua) on port 443
  → Lua extracts product name from URL path
  → Checks Memcached cache (key = product name, TTL = 4 hours)
  → On miss: Lua calls Radar API (getProductByShortName)
  → Gets Jenkins master IP from Radar response (.Ip field)
  → proxy_pass to http://<master-ip>:8080
  → Jenkins master serves the request
```

## Reverse proxy architecture

**Tech stack:** OpenResty (nginx + Lua), containerized on Alpine. Repo: `orbit-reverse-proxy`.

**Container image:** `artifactory.trellix.com/orbit-docker-local/orbit-reverse-proxy:<version>` (currently `1.0.0.65` across all envs).

### Ports

| Port | Protocol | Purpose |
|------|----------|---------|
| 80   | HTTP     | Redirects all traffic to HTTPS (301) |
| 443  | HTTPS    | Main proxy — routes `/product/<name>/` to Jenkins masters |
| 9999 | HTTPS    | Management API — cache flush endpoints |

### URL routing logic (`proxy.lua`)

1. Extract product name: strip `/product/` prefix, take everything before the next `/`
2. Normalize: if product name contains uppercase or `%20` (spaces), redirect to lowercase with underscores (`/product/Oh La%20La/` → `/product/oh_la_la/`)
3. Cache lookup: query Memcached at `memcached.service:11211` for key = product name
4. On cache miss: internal subrequest to `/radar` location → Lua (`radar.lua`) builds Radar API URL:
   `${RADAR_URL}/api/product/getProductByShortName?shortName=<product>` (underscores replaced with `%20` per PDSBUIL-413)
5. Cache the IP for 14400 seconds (4 hours) in Memcached
6. Set `$target_ip` nginx variable → `proxy_pass http://$target_ip:8080`

### Error pages

Custom HTML error pages for each failure mode:
- **no_product** (404) — product not found in Radar
- **no_server** (404) — product exists but has no Jenkins IP (`Ip` is null)
- **radar_error** (500) — Radar returned non-200/404
- **memcached_error** (500) — Memcached connection/query failure

### Cache management API (port 9999)

Both endpoints require `Authorization: <FLUSH_TOKEN>` header.

| Endpoint | Method | Effect |
|----------|--------|--------|
| `/all` | GET | `memc:flush_all()` — clears entire cache |
| `/product/<name>` | GET | `memc:delete(<name>)` — evicts one product |

### TLS

- **Proxy-level:** Real Sectigo certificate (CN: `jenkins.orbit.corp.entsec.com`, SAN covers all 6 hosts). Deployed via `orbit-delivery` Ansible `ssl` role to `/etc/ssl/certs/`. Volume-mounted into the container.
- **Dockerfile fallback:** Generates a self-signed cert at build time (used in test/dev when real cert isn't mounted).
- **Upstream:** Proxy connects to Jenkins masters over plain HTTP (port 8080) — no TLS between proxy and master.

### Required environment variables

Set at container startup via `/etc/systemd/system/orbit-proxy.env`:

| Variable | Purpose | Source |
|----------|---------|--------|
| `DNS_RESOLVER` | nginx resolver for Radar subrequests | `group_vars/all/main.yml` (`10.37.114.15 10.37.114.16`) |
| `RADAR_URL` | Base URL for Radar API | Per-env `orbit_proxy.yml` |
| `RADAR_TOKEN` | Bearer token for Radar auth | Vault-encrypted per-env secrets |
| `FLUSH_TOKEN` | Auth token for cache-flush API | Vault-encrypted per-env secrets |

### Proxy headers forwarded to Jenkins

```
Host: $host:$server_port
X-Real-IP: $remote_addr
X-Forwarded-For: $proxy_add_x_forwarded_for
X-Forwarded-Proto: $scheme
```

Also sets `proxy_http_version 1.1` and `proxy_request_buffering off`.

## Host inventory (from `orbit-delivery/inventory.ini`)

| Environment | Proxy Host | IP | Radar Host | IP |
|-------------|------------|------|------------|------|
| DEV | `jenkins-dev.orbit.corp.entsec.com` | `10.17.182.14` | `radar-dev.orbit.corp.entsec.com` | `10.17.182.18` |
| QA | `jenkins-qa.orbit.corp.entsec.com` | `10.17.182.15` | `radar-qa.orbit.corp.entsec.com` | `10.17.182.16` |
| PROD | `jenkins.orbit.corp.entsec.com` | `10.17.183.15` | `radar.orbit.corp.entsec.com` | `10.17.183.16` |

All hosts run as user `orbit`. DEV and QA share the `10.17.182.x` subnet; PROD is on `10.17.183.x`.

## Deployment via orbit-delivery

The proxy is deployed as a systemd service on the `orbit_proxies` hosts. Ansible roles applied (in order):

1. **system** — sets hostname, deploys SSH key
2. **docker** — installs Docker engine
3. **ssl** — copies real Sectigo cert bundle + vault-encrypted private key to `/etc/ssl/certs/`
4. **agent** — <!-- UNKNOWN: what does the 'agent' role do? Not the Jenkins agent — this runs on proxy hosts too -->
5. **orbit-proxy** — pulls the container image, writes systemd unit files for both `orbit-proxy.service` and `memcached.service`, starts them on the `orbit_network` Docker network

### Systemd services on proxy hosts

**`orbit-proxy.service`:** Runs the OpenResty container with ports 80/443/9999 mapped, SSL certs volume-mounted, env file loaded, on `orbit_network`. JSON file logging with 100MB rotation.

**`memcached.service`:** Runs `memcached:1.6.40-alpine` on `orbit_network`. The proxy container resolves `memcached.service` via Docker DNS (`127.0.0.11`).

### Observability

The proxy host runs **Google Cloud Ops Agent** (`ops-agent.yaml` deployed by the orbit-proxy role). Two logging pipelines:

- **docker_stdout:** Parses JSON access logs → maps to GCP httpRequest fields, sets severity based on HTTP status (5xx = WARNING)
- **docker_stderr:** Parses Lua errors, nginx errors, dropped connections, keepalives → maps nginx severity to GCP severity levels

Host metrics collected at 60-second intervals.

## Proxy build pipeline

The `orbit-reverse-proxy/Jenkinsfile` builds on `orbit-image-builder` nodes:
1. `prebuild` → checkout
2. `compile` → `docker build`
3. `testing` → `test.sh` (Docker Compose-like setup: proxy + memcached + Python test container running `unittest`-based tests with mock Radar/Jenkins servers)
4. `delivery` → `docker push` to `orbit-docker-local/orbit-reverse-proxy:<version>`

## Key relationships

- **Radar** is the source of truth for product → Jenkins IP mapping. The proxy is a caching layer on top of Radar's `getProductByShortName` endpoint.
- **orbit-delivery** deploys both the proxy AND Radar (they share the same Ansible playbook).
- **orbit-provisioner** creates Jenkins master VMs in GCP; when a new master comes online, its IP is registered in Radar, and the proxy discovers it on next cache miss.
- Cache flush (port 9999) is likely called when a Jenkins master migrates or is reprovisioned — <!-- UNKNOWN: what triggers cache flush in practice? Manual or automated? -->
