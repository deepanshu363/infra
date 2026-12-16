# jenkins-ansible
This section contains playbooks for setting up the Jenkins service on a kubernetes cluster 
and installing the necessary tools on the workers.

### Host file

The playbooks use the hosts file to determine the IPs of the master and worker nodes. 

This repository contains a sample hosts file, which can be modified and used. 
Add the name and IP of the master node under [kubernetes_master_nodes] and list all the worker nodes under [kubernetes_worker_nodes]. 
Example:

```ini
[kubernetes_master_nodes]
dev-k8s-master ansible_host=10.24.12.1

[kubernetes_worker_nodes]
dev-k8s-worker-0 ansible_host=10.24.12.2
dev-k8s-worker-1 ansible_host=10.24.12.3
dev-k8s-worker-2 ansible_host=10.24.12.4

[kubernetes:children]
kubernetes_worker_nodes
kubernetes_master_nodes
```