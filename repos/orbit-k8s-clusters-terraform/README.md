# orbit-k8s-clusters-terraform
This repository contains Orbit's Kubernetes Infrastructure as Code.
It consists of a folder per environment. The name of the environment can be anything and contains the terraform scripts.
Once a cluster is provisioned the environment folder also contains the encrypted join_token file and the terraform state files.

## Workstation setup

Before altering the clusters the following environment variables need to be set:

```sh
export TF_VAR_vm_user=<THE_VM_USERNAME>
export TF_VAR_vm_password=<THE_VM_PASSWORD>
export TF_VAR_vsphere_user=<THE_VSPHERE_USERNAME>
export TF_VAR_vsphere_password=<THE_VSPHERE_PASSWORD>
export AWS_ACCESS_KEY_ID =
export AWS_SECRET_ACCESS_KEY = 
export AWS_SESSION_TOKEN =

```

## How to add a new environment

Create a new folder with the name of the environment. Add the terraform files. 
Ensure that the terraform files generate the hosts and env_variables files using the templates provided.
See the existing environments as examples.

When the terraform scripts are ready run create-cluster.sh. 
When prompted provide the environment name and the VM password.
Add the join_token.gpg and *tfstate* files to GitHub.

## How to add a new worker node

Modify the terraform files for the environment adding a new worker to the cluster.
Once that's done run add-node.sh. 
When prompted provide the environment name and the VM password.
Add the *tfstate* files to GitHub.

## How to remove a worker node
Modify the terraform files for the environment removing aworker from the cluster.
Once that's done run remove-node.sh. 
When prompted provide the environment name and the VM password.
Add the *tfstate* files to GitHub.
