# Orbit VM Templates

How golden VM images are baked for vSphere and GCP. Two repos: `PDS-templates` (Packer configs) and `orbit-ansible-template-configuration` (runtime config role).

## VM template pipeline

```
Packer (vsphere-iso builder)
  → Boot from ISO with kickstart
  → Ansible provisioner runs roles
    → OS-level setup (kickstart already handled most)
    → orbit-ansible-template-configuration role
      → Deploys Python config scripts to /home/orbit/scripts/
  → Convert to vSphere template
  → Template stored in PDSTemplates/ folder on vCenter
```

## PDS-templates repo

### Supported OS variants

| Path | OS | ISO Source |
|------|----|-----------|
| `centos/7/` | CentOS 7 | `[LVSTintri13] ISOs/CentOS-7-x86_64-Minimal-2009.iso` |
| `centos/9/` | CentOS Stream 9 | `[LVSTintri13] ISOs/CentOS-Stream-9-latest-x86_64-dvd1.iso` |
| `redhat/rhel8/` | RHEL 8 | `[LVSTintri13] ISOs/rhel-8.4-x86_64-dvd.iso` |

### Packer configuration (centos/9 example)

- **Builder:** `vsphere-iso`
- **VM specs:** 4 vCPU, 8 GB RAM, 80 GB thin-provisioned disk
- **Controller:** pvscsi (paravirtual SCSI)
- **Firmware:** EFI
- **NIC:** vmxnet3
- **Boot command:** injects kickstart URL via `inst.ks=https://files.orbit.corp.entsec.com/packer/centos9/ks.cfg`
- **SSH wait timeout:** 60 minutes
- **Provisioner:** Ansible playbook (from `pds-k8s-setup-ansible` repo)
- **Post-build:** converts VM to template

### Kickstart configuration

Minimal OS install with:
- Firewall enabled (SSH only)
- DHCP on `ens192`
- LVM autopart
- `@core` packages only
- Post-install: admin user with sudo NOPASSWD, corporate proxy in yum.conf and `/etc/profile.d/proxy.sh`
- Placeholders (`%ADMIN_USER%`, `%ADMIN_PASS%`, `%HTTP_PROXY%`, `%NO_PROXY%`) substituted at build time

### RHEL differences

- No EFI/pvscsi (uses defaults)
- Ansible provisioner passes RHEL activation key and org ID as extra vars for subscription registration

### Build pipeline (Jenkinsfile)

Runs on a K8s pod (`ubuntu_with_packer` template). Steps:
1. Checkout both `PDS-templates` and `pds-k8s-setup-ansible` repos
2. `ansible-galaxy install` requirements
3. Substitute kickstart placeholders via `sed`
4. `packer validate` → `packer build`

Credentials used: `local_admin` (VM admin), `interop_vsphere` (vCenter), `pds_redhat_activation_key`, `pds_redhat_org_id`.

### Docker builder image

`PDS-templates/docker/` builds a container image based on `orbit-slave/ubuntu2204` with Packer 1.9.2 + vSphere and Ansible Packer plugins installed. This container runs inside K8s to execute the Packer builds.

## orbit-ansible-template-configuration role

An Ansible role that deploys Python configuration scripts to `/home/orbit/scripts/` on VM templates. These scripts run at Jenkins master boot time to self-configure.

### Module inventory

| Module | Purpose |
|--------|---------|
| **constants.py** | Paths: `SECRETS_FOLDER`, `SOURCE_CONFIG_FOLDER`, `TARGET_CONFIG_FOLDER`, `JENKINS_URL`, `JENKINS_SYSCONFIG`, `RADAR_PORT` |
| **env.py** | Parses boot-time env vars: `RECONFIGURE`, `JCASC_RELOAD_TOKEN`, `ORBIT_ENVIRONMENT`, `VM_SIZE`, `PRODUCT_NAME`, `IP_ADDRESS`, `SKIP_JOBS`, `EXTEND_DISK`, `ADMIN_PASS`, `RADAR_TOKEN` |
| **radar.py** | Radar API client — fetches product config, docker images, users, Jenkins configuration, Artifactory instance details |
| **auth.py** | Writes `authorization.yaml` for Jenkins JCASC from Radar user/group data |
| **credentials.py** | Generates API tokens and service account credentials (FastSign, CDA) via token-based or NTLM auth |
| **secrets.py** | GPG-decrypts `.json.gpg` secret files, replaces placeholder tokens in JCASC/job configs, orchestrates full secret flow |
| **disk.py** | Runs `extend-disk.sh` to grow `/dev/sda` partition |
| **jcasc.py** | Renders Jenkins Configuration-as-Code templates: Docker pod template config (from Radar image list via Jinja2), Artifactory config |
| **jenkins.py** | Patches JAVA_OPTIONS (CSRF, hostname, JCASC reload token, AppDynamics), restarts Jenkins (hot-reload or systemctl), waits for Jenkins ready, configures URL/prefix |
| **jobs.py** | Calls Radar API to register jobs for a product |
| **limits.py** | Sets Docker container limits and JVM heap based on VM size: small (20 containers, 2g heap), medium (40, 3g), large (60, 6g) |
| **proxies.py** | Returns proxy/no-proxy dicts for `requests` library |
| **util.py** | Token parsing, placeholder substitution (literal + regex), file copy, permission locking (0440, jenkins:jenkins) |

### Boot-time configuration flow

When a Jenkins master VM starts (provisioned by `orbit-provisioner`), `configure.py` (from `orbit-jenkins-master-legacy`) orchestrates these modules:

1. Parse environment variables (`env.py`)
2. Extend disk if needed (`disk.py`)
3. Decrypt secrets (`secrets.py`)
4. Configure auth matrix from Radar users (`auth.py`)
5. Render JCASC templates — Docker images, Artifactory (`jcasc.py`)
6. Set JVM options and resource limits (`jenkins.py`, `limits.py`)
7. Register jobs in Radar (`jobs.py`)
8. Restart Jenkins or hot-reload JCASC (`jenkins.py`)
9. Lock permissions and cleanup (`jenkins.py`)

## Where templates are stored

- **vSphere:** `PDSTemplates/centos/CENTOS-9-1.2.0.19`, `PDSTemplates/redhat/REDHAT-RHEL8-1.2.1.34` (on INTEROP datacenter)
- **Consumed by:** `orbit-k8s-clusters-terraform` (K8s worker VMs). **Correction (2026-12-14):** NPS does NOT clone Orbit build nodes from PDSTemplates. It clones from vSphere **Reference-cda-gold**, or on GCP uses the newest image labelled `prod-ready`/`stage-ready`. See `orbit-platform-deep-dive.md` §8.

## Key relationships

- **Corrected 2026-12-14.** Jenkins controllers are a separate chain:
  - **orbit-jenkins-master-legacy** uses Packer `googlecompute` on Rocky 9 plus Ansible to produce a GCE image and a region instance template.
  - **radar-backend's in-process GcpProvisioner** creates the VM from that template. orbit-provisioner is retired (PDSBUIL-3653).
  - orbit-ansible-template-configuration only copies first-boot scripts.
- **orbit-k8s-clusters-terraform** clones these PDSTemplates for K8s worker nodes.
- **NPS (PDS-NPS)** clones build nodes from `Reference-cda-gold` (vSphere) or prod-ready GCP images, not from PDSTemplates.
- **Radar** is the runtime data source for JCASC configuration, user auth, Docker image lists

<!-- UNKNOWN: How often are templates rebuilt? Is there a scheduled pipeline? -->
<!-- UNKNOWN: What is `pds-k8s-setup-ansible` repo — is it separate from orbit-ansible-template-configuration? -->
