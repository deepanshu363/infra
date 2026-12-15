# Orbit Docker Images

Docker image factory for Jenkins build agent containers. Repo: `orbit-docker`.

## Purpose

Produces SSH-accessible Docker containers pre-loaded with build tooling, one per OS/architecture combination. These images are consumed by K8s clusters (as Jenkins agent pods) and by NPS for container-based builds.

## Image naming

- **Registry:** `artifactory.trellix.com/orbit-docker-local`
- **Path pattern:** `orbit/orbit-base-slave/<distribution>:<tag>`
- **Example:** `artifactory.trellix.com/orbit-docker-local/orbit/orbit-base-slave/rhel9:v1.2.0`
- Built via the shared `orbitDocker()` pipeline step (from `pipeline-common`)

## OS matrix (49 variants)

### Linux x86_64
| Family | Versions |
|--------|----------|
| CentOS | 6 (incl. 32-bit variants), 7, 9 (via `centos9/`) |
| RHEL | 7.2, 7.6, 7.9, 8.0, 8.1, 9, 10 |
| Ubuntu | 14.04 (incl. 32-bit), 16.04, 18.04, 18.04-protex, 20.04, 22.04, 24.04 |
| Debian | 9, 10, 11, 12 |
| SLES | 12, 12-2, 15, 15-2 |
| SLOS | 1 |
| MLOS | 2, 3 |
| Rocky Linux | 1 variant |
| Alma Linux | base, 9.2 |
| Amazon Linux | 2, 2023 |
| Oracle Linux | 6, 7 |
| Fedora | 36 |
| Minideb | 1 variant |

### Linux ARM (aarch64)
| Family | Versions |
|--------|----------|
| RHEL | 8, 9 |
| Ubuntu | 20.04, 22.04 |
| Amazon Linux | 2, 2023 |

### Special
| Name | Purpose |
|------|---------|
| `k8-init-tools` | K8s init container tools (x86_64) |
| `k8-init-tools-arm` | K8s init container tools (ARM) |

## Dockerfile anatomy (typical pattern)

```dockerfile
FROM artifactory.trellix.com/orbit-docker-local/base/<os>:latest
# OR for non-Orbit base: artifactory.trellix.com/orbit-dockerhub-remote/<image>

# Corporate proxy config (copied from __common__/)
ENV HTTP_PROXY=http://proxy.ess.gslb.entsec.com:9090 ...

# Create orbit user (UID/GID 1000)
RUN useradd -m -u 1000 orbit && echo "orbit ALL=(ALL) NOPASSWD:ALL" >> /etc/sudoers

# Install build tools: git, gcc, cmake, maven, ant, groovy, java, python, p7zip, etc.
# Install git-lfs, Bullseye (coverage tool)
# Create /usr/local/orbit/python/bin/python symlink

# SSH access
EXPOSE 22
CMD ["/usr/sbin/sshd", "-D"]
```

### Common base config (`__common__/Dockerfile`)

Sets proxy environment variables used by all images:
- `HTTP_PROXY` / `HTTPS_PROXY` → `http://proxy.ess.gslb.entsec.com:9090`
- `NO_PROXY` → long list of internal domains (`.corp.entsec.com`, `.trellix.com`, `.beaeng.mfeeng.org`, etc.)

This file is copied into each distribution's build context as `config/` during the build pipeline.

## Standard build tooling installed

| Tool | Version (typical) | Purpose |
|------|-------------------|---------|
| Git + git-lfs | 2.4.0 (LFS) | Source control |
| OpenJDK / MS JDK | 11 | Java builds |
| Maven | 3.3.9 | Java dependency management |
| Ant | 1.9.4 | Legacy Java builds |
| Groovy | varies | Pipeline scripting |
| Python 3 + pip | system | Python builds, orbit-pypeline |
| GCC / G++ | system | Native compilation |
| CMake | system | Native build system |
| p7zip | system | Archive handling |
| OpenSSH server | system | Agent connectivity |
| Bullseye | varies | Code coverage |

## Build pipeline

The `Jenkinsfile` in `orbit-docker` orchestrates:

1. **prebuild** — checkout repo, copy `__common__/` as `config/` into distribution folder, copy `version.txt`
2. **compile** — `orbitDocker()` with `DOCKER_BUILDKIT=1` builds, tests, and publishes the image
3. **delivery** — image pushed to `orbit-docker-local`

Parameters: `distribution` (OS variant), `image_tag`, `project` (default `orbit-slave`), `projNodeLabel` (builder node).

### Promotion

`ArtifactoryPromotion.groovy` re-tags a versioned image as `latest` in Artifactory. Used after a build is validated.

## How images are consumed

1. **K8s pods:** Jenkins kubernetes-plugin pod templates reference these images. Pod definitions specify the image path and `nodeType` label selector (from `orbit-k8s-clusters.md`).
2. **NPS container builds:** NPS can provision Docker-based build environments using these images instead of full VMs.
3. **DXL and other custom builds:** Products that build their own Docker images (like DXL) sometimes use Orbit base images as a starting point.

## Key relationships

- **orbit-k8s-clusters-terraform** — K8s workers run these images as pods
- **pipeline-common `orbitDocker()`** — the shared build step that builds/tests/publishes images
- **PDS-templates** — the Packer build for the Docker builder tool container itself uses an orbit-slave image as base
- **orbit-ansible-template-configuration** — JCASC `compileDockerConfiguration()` fetches the image list from Radar to configure pod templates

<!-- UNKNOWN: What triggers image rebuilds? Scheduled? On-demand? On base image update? -->
<!-- UNKNOWN: Is there a matrix build that builds all 49 variants, or are they built individually? -->
