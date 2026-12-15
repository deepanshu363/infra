# orbit-k8s-clusters-terraform

Terraform definitions for Orbit's managed Kubernetes clusters on GKE (GCP) and EKS (AWS).

> **PROD note.** `PROD/` is still the legacy vSphere kubeadm setup managed via Ansible. The instructions in this README apply to **DEV** and **QA only**. For PROD, see the `master` branch.
>
> **TODO — PROD is currently broken on this branch.** `PROD/main.tf` references `../templates/*.tpl` and `ansible/cluster/*` / `ansible/jenkins/*` paths that were deleted as part of the DEV/QA cleanup. Before this branch can become `master`, PROD must be migrated to a managed-Kubernetes flow analogous to `DEV/GCP` / `DEV/AWS` (or, if vSphere is being retained for PROD, the templates and Ansible playbooks must be relocated under `PROD/` and the relative paths in `PROD/main.tf` updated).

---

## Repository layout

```
.
├── modules/
│   ├── gke/                 # Shared GKE module (cluster + node pool)
│   └── eks/                 # Shared EKS module (cluster + node group + IAM + OIDC)
├── DEV/
│   ├── GCP/                 # GKE cluster for the DEV environment (module caller)
│   └── AWS/                 # EKS cluster for the DEV environment (module caller)
├── QA/
│   ├── GCP/                 # GKE cluster for the QA environment (module caller)
│   └── AWS/                 # EKS cluster for the QA environment (module caller)
├── k8s/
│   └── jenkins-service-account.yaml   # Jenkins SA + RBAC + token Secret, applied post-cluster
├── PROD/                    # Legacy vSphere setup — out of scope for this branch
└── README.md
```

Each `<env>/<cloud>/` folder is an independent Terraform stack with its own state.

---

## One-time workstation setup

Install:

- [Terraform](https://developer.hashicorp.com/terraform/install) ≥ 1.5
- [`gcloud`](https://cloud.google.com/sdk/docs/install) (only needed if you'll touch GKE)
- [`aws`](https://docs.aws.amazon.com/cli/latest/userguide/getting-started-install.html) CLI v2 (only needed if you'll touch EKS)
- [`kubectl`](https://kubernetes.io/docs/tasks/tools/)

### Authenticate to GCP

Either log in interactively (preferred for human operators):

```sh
gcloud auth application-default login
```

…or point at a service-account key file:

```sh
export GOOGLE_APPLICATION_CREDENTIALS=/absolute/path/to/svc-orbit-dev-k8-key.json
```

Do **not** put the key path into `terraform.tfvars` — the provider picks `GOOGLE_APPLICATION_CREDENTIALS` up automatically and there is no per-environment override needed.

### Authenticate to AWS

```sh
export AWS_ACCESS_KEY_ID=...
export AWS_SECRET_ACCESS_KEY=...
export AWS_SESSION_TOKEN=...   # only if you're using temporary credentials
```

---

## Create a cluster

Pick the env/cloud folder (`DEV/GCP`, `DEV/AWS`, `QA/GCP`, `QA/AWS`) and run:

```sh
cd DEV/GCP                                    # or DEV/AWS, QA/GCP, QA/AWS
terraform init
terraform plan
terraform apply                               # provisions the cluster + node pool

# Wire kubectl to the new cluster — the exact command is one of the Terraform outputs.
eval "$(terraform output -raw kubeconfig_command)"

# Install the Jenkins ServiceAccount, RBAC, and token Secret (replaces the old
# ansible/jenkins/create-jenkins-service.yml playbook).
kubectl apply -f ../../k8s/jenkins-service-account.yaml

# Create the Artifactory image-pull secret (replaces the kubectl create secret
# step that the old playbook ran).
kubectl create secret docker-registry artifactorycred \
  --docker-server=artifactory.trellix.com \
  --docker-username="$ARTIFACTORY_USER" \
  --docker-password="$ARTIFACTORY_PASS" \
  --docker-email="$ARTIFACTORY_USER"
```

That's the entire bring-up. There is no master to bootstrap, no kubeadm token, no worker join — GKE and EKS handle all of that. Node labels (replacing `label-nodes.yml`) are set on the node pool / node group via the `node_labels` map in each stack's `main.tf`.

---

## Add or remove worker nodes

Both `add-node.sh` and `remove-node.sh` are gone — scaling is now a Terraform-only operation.

Edit the relevant `terraform.tfvars`:

- **GCP**: change `min_nodes` / `max_nodes` (the GKE node pool autoscales between these). To force the current size, set both equal.
- **AWS**: change `aws_node_desired_capacity`, `aws_node_min_size`, `aws_node_max_size`.

Then apply:

```sh
cd DEV/GCP                                    # the env you're scaling
terraform apply
```

For one-off draining of an existing node, do it via kubectl after the fact (`kubectl cordon` / `kubectl drain`), then reduce the node-group size with Terraform.

---

## Destroy a cluster

`destroy-cluster.sh` is gone — use Terraform directly:

```sh
cd DEV/GCP
terraform destroy
```

---

## Add a new environment

1. Copy an existing `<env>/<cloud>/` folder (e.g. `cp -r DEV/GCP STAGING/GCP`).
2. Edit the new `terraform.tfvars` — change `gcp_cluster_name` / `aws_cluster_name` and any other env-specific values.
3. Run the **Create a cluster** steps from the new folder.

---

## Caveats and follow-ups

- **GKE nodes are private.** The cluster has `enable_private_nodes = true`, so nodes have no public IPs. The VPC (`svc-orbit-dev-11-purple-localvpc1`) must have Cloud NAT configured for the node subnet, otherwise pods can't pull from Artifactory / Docker Hub.
- **EKS uses ARM64 nodes** (`t4g.medium`, `AL2023_ARM_64_STANDARD`). All Jenkins agent images must be `linux/arm64` or multi-arch. If you need amd64 nodes instead, change `node_instance_type` and set `ami_type = "AL2023_x86_64_STANDARD"` in `modules/eks/main.tf` (or expose `ami_type` as a per-env variable).
- **EKS Kubernetes version.** `kubernetes_version` in `tfvars` must be an EKS-supported minor (see the [EKS version matrix](https://docs.aws.amazon.com/eks/latest/userguide/kubernetes-versions.html)). The repo currently pins `"1.32"` — bump it as EKS releases new versions and old ones drop out of support.
- **Terraform state is local.** Every stack writes `terraform.tfstate` into its own folder, which is now `.gitignore`'d. For team use you should migrate each stack to a remote backend (GCS for the GCP stacks, S3 + DynamoDB for the AWS stacks). Not done in this branch — track as a follow-up.
- **EKS cluster access.** Only the IAM principal that ran `terraform apply` can `kubectl` against a fresh EKS cluster. To grant others access, add EKS Access Entries (or an `aws-auth` ConfigMap) — not configured here yet; follow-up.
- **Jenkins agent tooling.** The old `ansible/jenkins/tools/` playbooks installed gradle / cls / orbit-wrapper onto worker VMs via SSH. On GKE/EKS you can't `apt install` on managed node images — bake those tools into the Jenkins agent container image instead. Out of scope for this cleanup; tracked separately.
- **Service-account key rotation.** The previous `svc-orbit-dev-k8-key.json` was committed to this branch. The file has been removed from the working tree, but **it is still in git history** — rotate that key in GCP IAM and consider rewriting history before sharing the repo externally.
- **Workload identity / IRSA.** The modules enable Workload Identity (GKE) and provision an OIDC provider (EKS) so Jenkins SAs can later swap their static tokens for short-lived federated credentials. Wiring that up is a separate task — for now the `jenkins-service-account.yaml` still uses a long-lived token Secret.
