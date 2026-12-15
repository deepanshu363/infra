# Orbit Kubernetes Clusters

IaC-managed hybrid K8s clusters that run containerized Jenkins build agents. Repo: `orbit-k8s-clusters-terraform`.

## Cluster topology

Each environment (DEV / QA / PROD) has one independent K8s cluster:

```
                  ┌─────────────────────┐
                  │   K8s Master        │
                  │   (CentOS 9 VM)     │
                  │   vSphere on-prem   │
                  │   kubeadm + Calico  │
                  └────────┬────────────┘
          ┌────────────────┼────────────────────┐
          │                │                    │
  ┌───────┴───────┐ ┌─────┴───────┐   ┌───────┴────────┐
  │ CentOS Workers│ │ RHEL Workers│   │ AWS ARM Workers │
  │ (vSphere VMs) │ │(vSphere VMs)│   │ (EC2 t4g.xlarge)│
  └───────────────┘ └─────────────┘   └────────────────┘
```

### Per-environment worker counts

| Environment | CentOS (vSphere) | RHEL (vSphere) | RHEL ARM (AWS) | AL ARM (AWS) | Total |
|-------------|------------------|----------------|----------------|--------------|-------|
| PROD | 7 | 2 | 1 | 1 | **11** |
| QA | 3 | 2 | 1 | 1 | **7** |
| DEV | 3 | 1 | 1 | 1 | **6** |

### VM specs (all workers and master, identical across environments)

- **vCPU:** 12
- **RAM:** 32 GB
- **Disk:** 500 GB (LVM-extended at provisioning time)
- **vSphere templates:** `PDSTemplates/centos/CENTOS-9-1.2.0.19`, `PDSTemplates/redhat/REDHAT-RHEL8-1.2.1.34`
- **AWS instance type:** `t4g.xlarge` (ARM), 50 GB gp3 EBS

### K8s configuration

- **K8s version:** 1.28.7 (from kube-proxy DaemonSet manifest)
- **Pod CIDR:** `10.244.0.0/16` (all environments)
- **CNI:** Calico v3.25.0
- **Container runtime:** containerd (configured via prerequisites playbook)
- **Init system:** kubeadm

### Node labels (applied by `label-nodes.yml`)

| OS | Label |
|----|-------|
| CentOS | `nodeType=centos` |
| RHEL | `nodeType=rhel` |
| RHEL ARM | `nodeType=arm-rh` |
| Amazon Linux ARM | `nodeType=arm-al` |

These labels are consumed by Jenkins kubernetes-plugin pod templates to schedule builds on the correct OS/arch.

## Infrastructure providers

### vSphere (on-prem)

- **vCenter:** `interop-vc01.beaeng.mfeeng.org`
- **Datacenter:** `INTEROP`
- **CentOS cluster:** `DNV-K8-Cluster-Prod` (PROD), `DNV-K8-Cluster-Test` (QA/DEV)
- **RHEL cluster:** `DNV-RedHat` (all envs)
- **Network:** `VLAN3700`
- **Datastores:** `LVSTintri10` (PROD), `LVSTintri13` (QA/DEV)
- **Terraform provider:** `hashicorp/vsphere` v1.14.0

### AWS (us-west-2)

- **Region:** `us-west-2` (all environments)
- **SSH keys:** `OrbitEc2ProdPEM` (PROD), `OrbitEc2DevPEM` (QA/DEV)
- **Security groups:** PROD has its own; QA and DEV share
- **AMIs:** Shared across all environments (RHEL ARM: `ami-01e1d14750fb9f5e3`, AL: `ami-0d1230ece36a5235a`)

## Terraform structure

Per-environment folders (`DEV/`, `QA/`, `PROD/`), each with:
- `main.tf` — identical across environments except for AWS resource tags (`PDS_ResourcePrefix`)
- `variables.tf` — identical across environments (no defaults — all values from tfvars)
- `terraform.tfvars` — **the only file that differs** (worker counts, names, network config)

Resources defined in `main.tf`:
- `vsphere_virtual_machine.master` (count 1)
- `vsphere_virtual_machine.worker_centos` (count from var)
- `vsphere_virtual_machine.worker_rhel` (count from var)
- `aws_instance.rhel_arm_instance` (count from var)
- `aws_instance.al_arm_instance` (count from var)
- `local_file` resources generating Ansible inventories from templates

### Terraform lifecycle hooks

- **On worker create:** appends hostname to `hosts-nodes-added` inventory file (for add-node flow)
- **On RHEL worker destroy:** runs `unsubscribe-rhel.yml` to deregister RHEL subscription
- **On any worker destroy:** injects hostname into `ansible/cluster/env_variables` `remove_nodes:` list (for `remove-node.yml`)

## Lifecycle shell scripts

| Script | Purpose |
|--------|---------|
| `create-cluster.sh` | Full cluster creation: `terraform apply` → prerequisites → update_hosts → extend-disk → setup-master → setup-workers → install-tools → create-jenkins-service → label-nodes |
| `add-node.sh` | Scale up: `terraform apply -var 'action=add_worker'` → refresh join token → setup new workers only → install tools → re-label |
| `remove-node.sh` | Scale down: `terraform apply -var 'action=remove_worker'` → drain & delete nodes |
| `destroy-cluster.sh` | Full teardown: `terraform destroy` (interactive) → clean state files |
| `setup.sh` | Sets corporate proxy env vars (source this before running other scripts) |

All scripts prompt interactively for the environment name and use `ROOT_PASSWORD`, `REDHAT_ACTIVATION_KEY`, `REDHAT_ORG_ID` env vars.

## Ansible playbook chain (cluster setup)

Run in order by `create-cluster.sh`:

1. **prerequisites.yml** — hostname, firewall ports (6443, 2379-2380, 10250-10252, 8285/udp, 8472/udp for master; 10250, 8285/udp, 8472/udp, 30000-32767 for workers), kernel modules (ip_forward, br_netfilter), containerd config
2. **update_hosts.yml** — populate `/etc/hosts` on all nodes
3. **extend-disk.yml** — LVM partition extension on `/dev/sda` (handles both CentOS `cs` and RHEL `rhel` VG names)
4. **setup-master-node.yml** — `kubeadm init` with pod CIDR, Calico CNI install, ARM kube-proxy DaemonSet, save join token
5. **setup-worker-node.yml** — RHEL subscription (conditional), `kubeadm join` with token
6. **setup-worker-node-aws.yml** — same for AWS workers (different host group, no RHEL subscription)

## Ansible playbook chain (Jenkins tooling)

7. **install-worker-tools.yml** — Gradle 4.5.1, CLS/uvscan 7.0.2 (AV scanner), orbit-pypeline wrapper
8. **install-worker-tools-aws.yml** — same for AWS workers (uses `ec2-user` ownership)
9. **create-jenkins-service.yml** — K8s ServiceAccount + RBAC (pods CRUD, exec, logs, secrets get) + Artifactory docker-registry secret
10. **label-nodes.yml** — applies `nodeType` labels

## Jenkins integration

The K8s service account created by `create-jenkins-service.yml` is used by the Jenkins kubernetes-plugin on each Jenkins master to schedule pod-based builds. Pod templates in Jenkins reference `nodeType` labels to target specific OS/arch combinations. The pods run Docker images from `orbit-docker` (see `orbit-docker-images.md`).

## Key relationships

- **orbit-docker** provides the container images that run as Jenkins build agent pods on these clusters
- **PDS-templates** bakes the vSphere VM templates that Terraform clones for master and worker nodes
- **orbit-pypeline** wrapper is installed on all workers (git submodule in `ansible/jenkins/tools/files/`)
- **Jenkins masters** connect to these clusters via kubernetes-plugin using the K8s service account token
- **orbit-delivery** does NOT deploy these clusters — they are managed independently via the shell scripts

## Required credentials / env vars

| Variable | Purpose |
|----------|---------|
| `TF_VAR_vm_user` / `TF_VAR_vm_password` | vSphere VM credentials |
| `TF_VAR_vsphere_user` / `TF_VAR_vsphere_password` | vCenter API credentials |
| `AWS_ACCESS_KEY_ID` / `AWS_SECRET_ACCESS_KEY` / `AWS_SESSION_TOKEN` | AWS EC2 access |
| `ROOT_PASSWORD` | SSH root password for Ansible |
| `REDHAT_ACTIVATION_KEY` / `REDHAT_ORG_ID` | RHEL subscription |
| `DOCKER_LOGIN_USERNAME_<ENV>` / `DOCKER_LOGIN_PASSWORD_<ENV>` | Artifactory Docker registry auth |

<!-- UNKNOWN: How is the kubeconfig distributed to Jenkins masters after cluster creation? Manual copy or automated? -->
<!-- UNKNOWN: Is there a monitoring/alerting system for cluster health? -->
<!-- UNKNOWN: What is the upgrade/patching process for K8s version bumps? -->
